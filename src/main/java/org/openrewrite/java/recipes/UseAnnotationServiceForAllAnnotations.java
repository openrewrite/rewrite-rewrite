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
import org.openrewrite.java.tree.TypeUtils;

import java.util.concurrent.atomic.AtomicBoolean;

public class UseAnnotationServiceForAllAnnotations extends Recipe {

    private static final MethodMatcher CLASS_GET_ALL_ANNOTATIONS = new MethodMatcher(
            "org.openrewrite.java.tree.J$ClassDeclaration getAllAnnotations()");
    private static final MethodMatcher METHOD_GET_ALL_ANNOTATIONS = new MethodMatcher(
            "org.openrewrite.java.tree.J$MethodDeclaration getAllAnnotations()");
    private static final String ANNOTATION_SERVICE = "org.openrewrite.java.service.AnnotationService";

    @Getter
    final String displayName = "Replace `J.ClassDeclaration` and `J.MethodDeclaration` `getAllAnnotations()`";

    @Getter
    final String description = "Replace the deprecated `getAllAnnotations()` of `J.ClassDeclaration` and `J.MethodDeclaration` " +
                         "with `service(AnnotationService.class).getAllAnnotations(Cursor)` in a `JavaVisitor`. " +
                         "The visitor's own cursor is used when the declaration is the one it is visiting, and a " +
                         "cursor to the declaration otherwise. Calls outside a `JavaVisitor` have no cursor and are left alone.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                // The context-sensitive template that adds `getCursor()` can not be applied to Kotlin or Groovy sources
                Preconditions.and(new FindSourceFiles("**/*.java").getVisitor(),
                        Preconditions.or(new UsesMethod<>(CLASS_GET_ALL_ANNOTATIONS), new UsesMethod<>(METHOD_GET_ALL_ANNOTATIONS))),
                new JavaIsoVisitor<ExecutionContext>() {
                    @Override
                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                        if (TypeUtils.isOfClassType(classDecl.getType(), ANNOTATION_SERVICE)) {
                            return classDecl;
                        }
                        return super.visitClassDeclaration(classDecl, ctx);
                    }

                    @Override
                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                        J.MethodInvocation m = super.visitMethodInvocation(method, ctx);
                        @Nullable String visitMethod = CLASS_GET_ALL_ANNOTATIONS.matches(m) ? "visitClassDeclaration" :
                                METHOD_GET_ALL_ANNOTATIONS.matches(m) ? "visitMethodDeclaration" : null;
                        if (visitMethod == null || m.getSelect() == null || !inJavaVisitorInstanceMethod()) {
                            return m;
                        }
                        maybeAddImport(ANNOTATION_SERVICE);
                        if (isVisitedDeclaration(m.getSelect(), visitMethod)) {
                            return template("service(AnnotationService.class).getAllAnnotations(getCursor())")
                                    .apply(getCursor(), m.getCoordinates().replace());
                        }
                        maybeAddImport("org.openrewrite.Cursor");
                        return template("service(AnnotationService.class).getAllAnnotations(new Cursor(getCursor(), #{any()}))")
                                .apply(getCursor(), m.getCoordinates().replace(), Expression.unwrap(m.getSelect()));
                    }

                    private boolean inJavaVisitorInstanceMethod() {
                        Cursor enclosing = getCursor().dropParentUntil(t -> t instanceof J.MethodDeclaration ||
                                                                            t instanceof J.ClassDeclaration ||
                                                                            t instanceof J.NewClass && ((J.NewClass) t).getBody() != null ||
                                                                            t == Cursor.ROOT_VALUE);
                        if (!(enclosing.getValue() instanceof J.MethodDeclaration) ||
                            ((J.MethodDeclaration) enclosing.getValue()).hasModifier(J.Modifier.Type.Static)) {
                            return false;
                        }
                        Object owner = enclosing.dropParentUntil(t -> t instanceof J.ClassDeclaration ||
                                                                       t instanceof J.NewClass && ((J.NewClass) t).getBody() != null ||
                                                                       t == Cursor.ROOT_VALUE).getValue();
                        JavaType ownerType = owner instanceof J.ClassDeclaration ? ((J.ClassDeclaration) owner).getType() :
                                owner instanceof J.NewClass ? ((J.NewClass) owner).getType() : null;
                        return TypeUtils.isAssignableTo("org.openrewrite.java.JavaVisitor", ownerType);
                    }

                    private boolean isVisitedDeclaration(Expression select, String visitMethod) {
                        if (!(select instanceof J.Identifier)) {
                            return false;
                        }
                        Cursor enclosing = getCursor().dropParentUntil(t -> t instanceof J.MethodDeclaration ||
                                                                            t instanceof J.Lambda ||
                                                                            t instanceof J.ClassDeclaration ||
                                                                            t instanceof J.NewClass && ((J.NewClass) t).getBody() != null ||
                                                                            t == Cursor.ROOT_VALUE);
                        if (!(enclosing.getValue() instanceof J.MethodDeclaration)) {
                            return false;
                        }
                        J.MethodDeclaration visit = enclosing.getValue();
                        if (!visitMethod.equals(visit.getSimpleName()) || visit.getParameters().isEmpty() ||
                            !(visit.getParameters().get(0) instanceof J.VariableDeclarations)) {
                            return false;
                        }
                        String parameter = ((J.VariableDeclarations) visit.getParameters().get(0)).getVariables().get(0).getSimpleName();
                        String name = ((J.Identifier) select).getSimpleName();
                        return parameter.equals(name) && !isAssigned(visit, name);
                    }
                });
    }

    private static JavaTemplate template(String code) {
        return JavaTemplate.builder(code)
                .contextSensitive()
                .imports(ANNOTATION_SERVICE, "org.openrewrite.Cursor")
                .javaParser(JavaParser.fromJavaVersion().classpath("rewrite-core", "rewrite-java"))
                .build();
    }

    private static boolean isAssigned(J.MethodDeclaration method, String name) {
        AtomicBoolean assigned = new AtomicBoolean();
        new JavaIsoVisitor<AtomicBoolean>() {
            @Override
            public J.Assignment visitAssignment(J.Assignment assignment, AtomicBoolean a) {
                if (assignment.getVariable() instanceof J.Identifier &&
                    name.equals(((J.Identifier) assignment.getVariable()).getSimpleName())) {
                    a.set(true);
                }
                return super.visitAssignment(assignment, a);
            }
        }.visit(method.getBody(), assigned);
        return assigned.get();
    }
}
