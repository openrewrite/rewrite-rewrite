/*
 * Copyright 2026 the original author or authors.
 * <p>
 * Licensed under the Moderne Source Available License (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 * <p>
 * https://docs.moderne.io/licensing/moderne-source-available-license
 * <p>
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.openrewrite.java.recipes;

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.Statement;
import org.openrewrite.java.tree.TypeUtils;

import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.Collections.singletonList;

public class UseRecipeQualityValidation extends Recipe {

    private static final MethodMatcher AFTER_TYPE_VALIDATION_OPTIONS = new MethodMatcher(
            "org.openrewrite.test.RecipeSpec afterTypeValidationOptions(org.openrewrite.test.TypeValidation)");
    private static final MethodMatcher RECIPE_QUALITY_VALIDATION = new MethodMatcher(
            "org.openrewrite.test.RecipeSpec recipeQualityValidation(..)");
    private static final String REWRITE_TEST = "org.openrewrite.test.RewriteTest";

    @Getter
    final String displayName = "Replace `RecipeSpec.afterTypeValidationOptions(TypeValidation)`";

    @Getter
    final String description = "Replace the deprecated `RecipeSpec.afterTypeValidationOptions(TypeValidation)` with " +
                         "`recipeQualityValidation(RecipeQualityValidation.builder().types(..).build())`. " +
                         "A test method's `recipeQualityValidation` replaces the one its class's `defaults` set, " +
                         "so a call in a test method is left alone when a `defaults` it inherits may set one. " +
                         "Tests in `org.openrewrite.test` exercise the deprecated option itself and are left alone.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                Preconditions.and(new FindSourceFiles("**/*.java").getVisitor(), new UsesMethod<>(AFTER_TYPE_VALIDATION_OPTIONS)),
                new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.CompilationUnit visitCompilationUnit(J.CompilationUnit cu, ExecutionContext ctx) {
                // rewrite-test's own tests exercise the deprecated option on purpose
                if (cu.getPackageDeclaration() != null && "org.openrewrite.test".equals(cu.getPackageDeclaration().getPackageName())) {
                    return cu;
                }
                return super.visitCompilationUnit(cu, ctx);
            }

            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation m = super.visitMethodInvocation(method, ctx);
                JavaType.Method recipeQualityValidation = AFTER_TYPE_VALIDATION_OPTIONS.matches(m) ?
                        recipeQualityValidation(m.getMethodType()) : null;
                if (recipeQualityValidation == null || m.getSelect() == null || !replacesNoOtherQualityValidation()) {
                    return m;
                }
                maybeAddImport("org.openrewrite.test.RecipeQualityValidation");
                Expression typeValidation = m.getArguments().get(0);
                Expression quality = JavaTemplate.builder("RecipeQualityValidation.builder().types(#{any(org.openrewrite.test.TypeValidation)}).build()")
                        .imports("org.openrewrite.test.RecipeQualityValidation")
                        .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "rewrite-test"))
                        .build()
                        .apply(new Cursor(getCursor(), typeValidation), typeValidation.getCoordinates().replace(), typeValidation);
                return m.withName(m.getName().withSimpleName("recipeQualityValidation").withType(recipeQualityValidation))
                        .withMethodType(recipeQualityValidation)
                        .withArguments(singletonList(quality));
            }

            private boolean replacesNoOtherQualityValidation() {
                J.MethodDeclaration enclosingMethod = getCursor().firstEnclosing(J.MethodDeclaration.class);
                if (enclosingMethod != null && callsRecipeQualityValidation(enclosingMethod)) {
                    return false;
                }
                if (enclosingMethod != null && isDefaults(enclosingMethod)) {
                    // A subclass's `defaults` may call `super.defaults(spec)` and then set a `recipeQualityValidation`,
                    // which would replace the types this one sets
                    J.ClassDeclaration enclosingClass = getCursor().firstEnclosing(J.ClassDeclaration.class);
                    return enclosingClass == null || !enclosingClass.hasModifier(J.Modifier.Type.Abstract);
                }
                for (Iterator<Object> it = getCursor().getPath(J.ClassDeclaration.class::isInstance); it.hasNext(); ) {
                    J.ClassDeclaration classDecl = (J.ClassDeclaration) it.next();
                    for (Statement statement : classDecl.getBody().getStatements()) {
                        if (statement instanceof J.MethodDeclaration && isDefaults((J.MethodDeclaration) statement) &&
                            callsRecipeQualityValidation(statement)) {
                            return false;
                        }
                    }
                    if (inheritsDefaults(classDecl.getType())) {
                        return false;
                    }
                }
                return true;
            }
        });
    }

    private static JavaType.@Nullable Method recipeQualityValidation(JavaType.@Nullable Method methodType) {
        if (methodType == null) {
            return null;
        }
        return methodType.getDeclaringType().getMethods().stream()
                .filter(m -> "recipeQualityValidation".equals(m.getName()) && m.getParameterTypes().size() == 1 &&
                             TypeUtils.isOfClassType(m.getParameterTypes().get(0), "org.openrewrite.test.RecipeQualityValidation"))
                .findFirst()
                .orElse(null);
    }

    private static boolean isDefaults(J.MethodDeclaration method) {
        return "defaults".equals(method.getSimpleName()) && method.getParameters().size() == 1 &&
               !method.hasModifier(J.Modifier.Type.Static);
    }

    private static boolean callsRecipeQualityValidation(J tree) {
        AtomicBoolean found = new AtomicBoolean();
        new JavaIsoVisitor<AtomicBoolean>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, AtomicBoolean f) {
                if (RECIPE_QUALITY_VALIDATION.matches(method)) {
                    f.set(true);
                }
                return super.visitMethodInvocation(method, f);
            }
        }.visit(tree, found);
        return found.get();
    }

    // A supertype's `defaults` body is not in this source file, so it may set a `recipeQualityValidation`.
    private static boolean inheritsDefaults(JavaType.@Nullable FullyQualified type) {
        return inheritsDefaults(type, new HashSet<>());
    }

    private static boolean inheritsDefaults(JavaType.@Nullable FullyQualified type, Set<String> seen) {
        if (type == null) {
            return false;
        }
        if (type.getSupertype() != null && declaresDefaults(type.getSupertype(), seen)) {
            return true;
        }
        for (JavaType.FullyQualified anInterface : type.getInterfaces()) {
            if (declaresDefaults(anInterface, seen)) {
                return true;
            }
        }
        return false;
    }

    private static boolean declaresDefaults(JavaType.FullyQualified type, Set<String> seen) {
        if (TypeUtils.isOfClassType(type, REWRITE_TEST) || TypeUtils.isObject(type) ||
            !seen.add(type.getFullyQualifiedName())) {
            return false;
        }
        if (type.getMethods().stream().anyMatch(m -> "defaults".equals(m.getName()))) {
            return true;
        }
        return inheritsDefaults(type, seen);
    }
}
