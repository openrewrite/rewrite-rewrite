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
import org.openrewrite.Cursor;
import org.openrewrite.ExecutionContext;
import org.openrewrite.FindSourceFiles;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Flag;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaSourceFile;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import static java.util.Collections.emptyList;

public class PrintTrimmedWithCursor extends Recipe {

    private static final MethodMatcher PRINT_TRIMMED = new MethodMatcher("org.openrewrite.java.tree.J printTrimmed()", true);
    private static final String JAVA_VISITOR = "org.openrewrite.java.JavaVisitor";
    private static final String INSTANCE_HELPERS = "INSTANCE_HELPERS";

    @Getter
    final String displayName = "Pass the visitor's cursor to `printTrimmed()`";

    @Getter
    final String description = "Replace the deprecated `J.printTrimmed()` with `printTrimmed(getCursor())` inside a `JavaVisitor` written in Java, " +
            "so that the tree prints with the printer of its source file's language, such as Kotlin or Groovy, rather than always as Java. " +
            "A `private static` helper method of the visitor becomes an instance method, when only the visitor's own instance methods call it.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        // The Java template that adds `getCursor()` can not be applied to Kotlin or Groovy sources
        return Preconditions.check(
                Preconditions.and(new FindSourceFiles("**/*.java").getVisitor(), new UsesMethod<>(PRINT_TRIMMED)),
                new JavaIsoVisitor<ExecutionContext>() {
                    @Override
                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                        List<JavaType.Method> helpers = helpersToMakeInstanceMethods(classDecl, getCursor().firstEnclosingOrThrow(JavaSourceFile.class));
                        if (helpers.isEmpty()) {
                            return super.visitClassDeclaration(classDecl, ctx);
                        }
                        getCursor().putMessage(INSTANCE_HELPERS, helpers);
                        J.ClassDeclaration cd = classDecl.withBody(classDecl.getBody().withStatements(ListUtils.map(classDecl.getBody().getStatements(),
                                s -> s instanceof J.MethodDeclaration && isAnyOf(((J.MethodDeclaration) s).getMethodType(), helpers) ?
                                        toInstanceMethod((J.MethodDeclaration) s) : s)));
                        return super.visitClassDeclaration(cd, ctx);
                    }

                    @Override
                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                        J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
                        if (isAnyOf(mi.getMethodType(), getCursor().getNearestMessage(INSTANCE_HELPERS, emptyList()))) {
                            JavaType.Method type = withoutStatic(mi.getMethodType());
                            return mi.withMethodType(type).withName(mi.getName().withType(type));
                        }
                        if (!PRINT_TRIMMED.matches(mi) || mi.getSelect() == null || !isJavaVisitorInstanceMethod(enclosingMethod(getCursor()))) {
                            return mi;
                        }
                        return JavaTemplate.builder("#{any(org.openrewrite.java.tree.J)}.printTrimmed(getCursor())")
                                .contextSensitive()
                                .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "rewrite-core", "rewrite-java"))
                                .build()
                                .apply(getCursor(), mi.getCoordinates().replace(), mi.getSelect());
                    }
                });
    }

    private static List<JavaType.Method> helpersToMakeInstanceMethods(J.ClassDeclaration classDecl, JavaSourceFile sourceFile) {
        if (!TypeUtils.isAssignableTo(JAVA_VISITOR, classDecl.getType())) {
            return emptyList();
        }
        List<JavaType.Method> helpers = new ArrayList<>();
        for (J statement : classDecl.getBody().getStatements()) {
            if (statement instanceof J.MethodDeclaration) {
                J.MethodDeclaration md = (J.MethodDeclaration) statement;
                if (md.getMethodType() != null && md.hasModifier(J.Modifier.Type.Private) &&
                    hasUnannotatedStaticModifier(md) && printsTrimmedInOwnBody(md)) {
                    helpers.add(md.getMethodType());
                }
            }
        }
        if (helpers.isEmpty()) {
            return helpers;
        }
        List<JavaType.Method> calledFromElsewhere = new JavaIsoVisitor<List<JavaType.Method>>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, List<JavaType.Method> rejected) {
                if (isAnyOf(method.getMethodType(), helpers)) {
                    J.MethodDeclaration caller = enclosingMethod(getCursor());
                    boolean fromVisitor = caller != null &&
                            (TypeUtils.isOfType(caller.getMethodType(), method.getMethodType()) ||
                             isJavaVisitorInstanceMethod(caller) &&
                             TypeUtils.isOfType(caller.getMethodType().getDeclaringType(), classDecl.getType()));
                    if (method.getSelect() != null || !fromVisitor) {
                        rejected.add(method.getMethodType());
                    }
                }
                return super.visitMethodInvocation(method, rejected);
            }

            @Override
            public J.MemberReference visitMemberReference(J.MemberReference memberRef, List<JavaType.Method> rejected) {
                if (isAnyOf(memberRef.getMethodType(), helpers)) {
                    rejected.add(memberRef.getMethodType());
                }
                return super.visitMemberReference(memberRef, rejected);
            }
        }.reduce(sourceFile, new ArrayList<>());
        helpers.removeIf(helper -> isAnyOf(helper, calledFromElsewhere));
        return helpers;
    }

    private static boolean hasUnannotatedStaticModifier(J.MethodDeclaration md) {
        for (J.Modifier modifier : md.getModifiers()) {
            if (modifier.getType() == J.Modifier.Type.Static) {
                return modifier.getAnnotations().isEmpty();
            }
        }
        return false;
    }

    private static boolean printsTrimmedInOwnBody(J.MethodDeclaration md) {
        return new JavaIsoVisitor<boolean[]>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, boolean[] found) {
                if (PRINT_TRIMMED.matches(method) && method.getSelect() != null && enclosingMethod(getCursor()) == md) {
                    found[0] = true;
                }
                return super.visitMethodInvocation(method, found);
            }
        }.reduce(md, new boolean[1])[0];
    }

    private static J.MethodDeclaration toInstanceMethod(J.MethodDeclaration md) {
        List<J.Modifier> modifiers = md.getModifiers();
        int staticIndex = 0;
        while (modifiers.get(staticIndex).getType() != J.Modifier.Type.Static) {
            staticIndex++;
        }
        int removed = staticIndex;
        JavaType.Method type = withoutStatic(md.getMethodType());
        return md
                .withModifiers(ListUtils.map(modifiers, (i, m) -> i == removed ? null :
                        removed == 0 && i == 1 ? m.withPrefix(modifiers.get(0).getPrefix()) : m))
                .withMethodType(type)
                .withName(md.getName().withType(type));
    }

    private static JavaType.Method withoutStatic(JavaType.Method type) {
        Set<Flag> flags = EnumSet.noneOf(Flag.class);
        flags.addAll(type.getFlags());
        flags.remove(Flag.Static);
        return type.withFlags(flags);
    }

    private static boolean isAnyOf(JavaType.@Nullable Method type, List<JavaType.Method> methods) {
        for (JavaType.Method method : methods) {
            if (TypeUtils.isOfType(type, method)) {
                return true;
            }
        }
        return false;
    }

    // `getCursor()` only resolves to the visitor's own cursor where `this` is the visitor, so not in a
    // static method, nor in a nested or anonymous class that is not itself the visitor
    private static J.@Nullable MethodDeclaration enclosingMethod(Cursor cursor) {
        Cursor scope = cursor.dropParentUntil(p -> p instanceof J.MethodDeclaration ||
                p instanceof J.ClassDeclaration ||
                p instanceof J.NewClass && ((J.NewClass) p).getBody() != null ||
                p == Cursor.ROOT_VALUE);
        return scope.getValue() instanceof J.MethodDeclaration ? scope.getValue() : null;
    }

    private static boolean isJavaVisitorInstanceMethod(J.@Nullable MethodDeclaration md) {
        return md != null && !md.isConstructor() && md.getMethodType() != null && !md.getMethodType().hasFlags(Flag.Static) &&
                TypeUtils.isAssignableTo(JAVA_VISITOR, md.getMethodType().getDeclaringType());
    }
}
