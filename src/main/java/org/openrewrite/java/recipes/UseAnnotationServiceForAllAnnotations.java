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
import org.openrewrite.*;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.staticanalysis.java.JavaFileChecker;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.openrewrite.java.recipes.HelperToInstanceMethodVisitor.enclosingMethod;
import static org.openrewrite.java.recipes.HelperToInstanceMethodVisitor.isJavaVisitorInstanceMethod;

public class UseAnnotationServiceForAllAnnotations extends Recipe {

    private static final MethodMatcher CLASS_GET_ALL_ANNOTATIONS = new MethodMatcher("org.openrewrite.java.tree.J$ClassDeclaration getAllAnnotations()");
    private static final MethodMatcher METHOD_GET_ALL_ANNOTATIONS = new MethodMatcher("org.openrewrite.java.tree.J$MethodDeclaration getAllAnnotations()");
    private static final MethodMatcher VARIABLES_GET_ALL_ANNOTATIONS = new MethodMatcher("org.openrewrite.java.tree.J$VariableDeclarations getAllAnnotations()");
    private static final MethodMatcher VISIT_CLASS_DECLARATION = new MethodMatcher("org.openrewrite.java.JavaVisitor visitClassDeclaration(org.openrewrite.java.tree.J$ClassDeclaration, *)", true);
    private static final MethodMatcher VISIT_ANY = new MethodMatcher("org.openrewrite.java.JavaVisitor visit*(..)", true);
    private static final MethodMatcher VISIT_METHOD_DECLARATION = new MethodMatcher("org.openrewrite.java.JavaVisitor visitMethodDeclaration(org.openrewrite.java.tree.J$MethodDeclaration, *)", true);
    private static final MethodMatcher VISIT_VARIABLE_DECLARATIONS = new MethodMatcher("org.openrewrite.java.JavaVisitor visitVariableDeclarations(org.openrewrite.java.tree.J$VariableDeclarations, *)", true);
    private static final String ANNOTATION_SERVICE = "org.openrewrite.java.service.AnnotationService";

    @Getter
    final String displayName = "Use `AnnotationService` to get all annotations";

    @Getter
    final String description = "Replace the deprecated `getAllAnnotations()` of `J.ClassDeclaration`, `J.MethodDeclaration` and `J.VariableDeclarations` " +
                         "with `service(AnnotationService.class).getAllAnnotations(Cursor)` in a `JavaVisitor`. " +
                         "The visitor's own cursor is used when the declaration is the one it is visiting, and a " +
                         "cursor to the declaration otherwise. A `private static` helper method of the visitor becomes an instance method, " +
                         "when only the visitor's own instance methods call it. Other calls outside a `JavaVisitor` have no cursor and are left alone.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                // The context-sensitive template that adds `getCursor()` can not be applied to Kotlin or Groovy sources
                Preconditions.and(new JavaFileChecker<>(),
                        Preconditions.or(
                                new UsesMethod<>(CLASS_GET_ALL_ANNOTATIONS),
                                new UsesMethod<>(METHOD_GET_ALL_ANNOTATIONS),
                                new UsesMethod<>(VARIABLES_GET_ALL_ANNOTATIONS))),
                new HelperToInstanceMethodVisitor() {
                    @Override
                    protected boolean needsCursor(J.MethodInvocation method) {
                        return method.getSelect() != null &&
                               (CLASS_GET_ALL_ANNOTATIONS.matches(method) || METHOD_GET_ALL_ANNOTATIONS.matches(method) ||
                                VARIABLES_GET_ALL_ANNOTATIONS.matches(method));
                    }

                    @Override
                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                        // `AnnotationService` itself delegates to the deprecated methods of classes and methods
                        if (TypeUtils.isOfClassType(classDecl.getType(), ANNOTATION_SERVICE)) {
                            return classDecl;
                        }
                        return super.visitClassDeclaration(classDecl, ctx);
                    }

                    @Override
                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                        J.MethodInvocation m = super.visitMethodInvocation(method, ctx);
                        J.MethodDeclaration enclosing = enclosingMethod(getCursor());
                        if (!needsCursor(m) || !isJavaVisitorInstanceMethod(enclosing)) {
                            return m;
                        }
                        maybeAddImport(ANNOTATION_SERVICE);
                        MethodMatcher visitMethod = visitMethodOf(m);
                        if (isVisitedDeclaration(m.getSelect(), enclosing, visitMethod)) {
                            return template("service(AnnotationService.class).getAllAnnotations(getCursor())", ctx)
                                    .apply(getCursor(), m.getCoordinates().replace());
                        }
                        maybeAddImport("org.openrewrite.Cursor");
                        // A cursor can not have a parent on the same tree, and outside of a visit method for another type
                        // of tree, the declaration may well be the visited tree or a changed copy of it
                        String parent = VISIT_ANY.matches(enclosing.getMethodType()) && !visitMethod.matches(enclosing.getMethodType()) ?
                                "getCursor()" : "getCursor().getParentOrThrow()";
                        return template("service(AnnotationService.class).getAllAnnotations(new Cursor(" + parent + ", #{any()}))", ctx)
                                .apply(getCursor(), m.getCoordinates().replace(), withoutCast(m.getSelect()));
                    }

                    private MethodMatcher visitMethodOf(J.MethodInvocation getAllAnnotations) {
                        if (CLASS_GET_ALL_ANNOTATIONS.matches(getAllAnnotations)) {
                            return VISIT_CLASS_DECLARATION;
                        }
                        return METHOD_GET_ALL_ANNOTATIONS.matches(getAllAnnotations) ? VISIT_METHOD_DECLARATION : VISIT_VARIABLE_DECLARATIONS;
                    }

                    // `new Cursor(..)` takes any `Object`, so a cast to the declaration type is redundant there
                    private Expression withoutCast(Expression select) {
                        Expression declaration = Expression.unwrap(select);
                        if (!(declaration instanceof J.TypeCast)) {
                            return declaration;
                        }
                        maybeRemoveImport(TypeUtils.asFullyQualified(declaration.getType()));
                        return Expression.unwrap(((J.TypeCast) declaration).getExpression());
                    }

                    private boolean isVisitedDeclaration(Expression select, J.MethodDeclaration enclosing, MethodMatcher visitMethod) {
                        if (!(select instanceof J.Identifier) || !visitMethod.matches(enclosing.getMethodType()) ||
                            getCursor().dropParentUntil(t -> t instanceof J.Lambda || t == enclosing).getValue() != enclosing) {
                            return false;
                        }
                        String parameter = ((J.VariableDeclarations) enclosing.getParameters().get(0)).getVariables().get(0).getSimpleName();
                        String name = ((J.Identifier) select).getSimpleName();
                        return parameter.equals(name) && !isAssigned(enclosing, name);
                    }
                });
    }

    private static JavaTemplate template(String code, ExecutionContext ctx) {
        return JavaTemplate.builder(code)
                .contextSensitive()
                .imports(ANNOTATION_SERVICE, "org.openrewrite.Cursor")
                .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "rewrite-core", "rewrite-java"))
                .build();
    }

    private static boolean isAssigned(J.MethodDeclaration method, String name) {
        return new JavaIsoVisitor<AtomicBoolean>() {
            @Override
            public J.Assignment visitAssignment(J.Assignment assignment, AtomicBoolean a) {
                if (assignment.getVariable() instanceof J.Identifier &&
                    name.equals(((J.Identifier) assignment.getVariable()).getSimpleName())) {
                    a.set(true);
                }
                return super.visitAssignment(assignment, a);
            }
        }.reduce(method.getBody(), new AtomicBoolean()).get();
    }
}
