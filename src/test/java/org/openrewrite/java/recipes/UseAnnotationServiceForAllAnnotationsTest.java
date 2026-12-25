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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class UseAnnotationServiceForAllAnnotationsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseAnnotationServiceForAllAnnotations())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void visitedClassDeclaration() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                                        if (classDecl.getAllAnnotations().isEmpty()) {
                                            return classDecl;
                                        }
                                        return super.visitClassDeclaration(classDecl, ctx);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.service.AnnotationService;
                                import org.openrewrite.java.tree.J;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                                        if (service(AnnotationService.class).getAllAnnotations(getCursor()).isEmpty()) {
                                            return classDecl;
                                        }
                                        return super.visitClassDeclaration(classDecl, ctx);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void otherMethodDeclaration() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.Statement;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    int count;

                                    @Override
                                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                                        for (Statement statement : classDecl.getBody().getStatements()) {
                                            if (statement instanceof J.MethodDeclaration) {
                                                count += ((J.MethodDeclaration) statement).getAllAnnotations().size();
                                            }
                                        }
                                        return classDecl;
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.Cursor;
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.service.AnnotationService;
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.Statement;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    int count;

                                    @Override
                                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                                        for (Statement statement : classDecl.getBody().getStatements()) {
                                            if (statement instanceof J.MethodDeclaration) {
                                                count += service(AnnotationService.class).getAllAnnotations(new Cursor(getCursor(), statement)).size();
                                            }
                                        }
                                        return classDecl;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void visitedMethodDeclarationInAnonymousVisitor() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.TreeVisitor;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class Visitors {
                                    TreeVisitor<?, ExecutionContext> getVisitor() {
                                        return new JavaIsoVisitor<ExecutionContext>() {
                                            @Override
                                            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                                                return method.getAllAnnotations().isEmpty() ? method : super.visitMethodDeclaration(method, ctx);
                                            }
                                        };
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.TreeVisitor;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.service.AnnotationService;
                                import org.openrewrite.java.tree.J;

                                class Visitors {
                                    TreeVisitor<?, ExecutionContext> getVisitor() {
                                        return new JavaIsoVisitor<ExecutionContext>() {
                                            @Override
                                            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                                                return service(AnnotationService.class).getAllAnnotations(getCursor()).isEmpty() ? method : super.visitMethodDeclaration(method, ctx);
                                            }
                                        };
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void reassignedParameter() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    int count;

                                    @Override
                                    public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                                        method = super.visitMethodDeclaration(method, ctx);
                                        count += method.getAllAnnotations().size();
                                        return method;
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.Cursor;
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.service.AnnotationService;
                                import org.openrewrite.java.tree.J;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    int count;

                                    @Override
                                    public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                                        method = super.visitMethodDeclaration(method, ctx);
                                        count += service(AnnotationService.class).getAllAnnotations(new Cursor(getCursor().getParentOrThrow(), method)).size();
                                        return method;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void visitedDeclarationInLambda() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                import java.util.function.BooleanSupplier;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                                        BooleanSupplier annotated = () -> !classDecl.getAllAnnotations().isEmpty();
                                        return annotated.getAsBoolean() ? classDecl : super.visitClassDeclaration(classDecl, ctx);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.Cursor;
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.service.AnnotationService;
                                import org.openrewrite.java.tree.J;

                                import java.util.function.BooleanSupplier;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                                        BooleanSupplier annotated = () -> !service(AnnotationService.class).getAllAnnotations(new Cursor(getCursor().getParentOrThrow(), classDecl)).isEmpty();
                                        return annotated.getAsBoolean() ? classDecl : super.visitClassDeclaration(classDecl, ctx);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void privateStaticHelperBecomesInstanceMethod() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                                        return annotated(classDecl) ? classDecl : super.visitClassDeclaration(classDecl, ctx);
                                    }

                                    private static boolean annotated(J.ClassDeclaration classDecl) {
                                        return !classDecl.getAllAnnotations().isEmpty();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.Cursor;
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.service.AnnotationService;
                                import org.openrewrite.java.tree.J;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                                        return annotated(classDecl) ? classDecl : super.visitClassDeclaration(classDecl, ctx);
                                    }

                                    private boolean annotated(J.ClassDeclaration classDecl) {
                                        return !service(AnnotationService.class).getAllAnnotations(new Cursor(getCursor().getParentOrThrow(), classDecl)).isEmpty();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void visitedVariableDeclarations() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.VariableDeclarations visitVariableDeclarations(J.VariableDeclarations multiVariable, ExecutionContext ctx) {
                                        if (multiVariable.getAllAnnotations().isEmpty()) {
                                            return multiVariable;
                                        }
                                        return super.visitVariableDeclarations(multiVariable, ctx);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.service.AnnotationService;
                                import org.openrewrite.java.tree.J;

                                class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.VariableDeclarations visitVariableDeclarations(J.VariableDeclarations multiVariable, ExecutionContext ctx) {
                                        if (service(AnnotationService.class).getAllAnnotations(getCursor()).isEmpty()) {
                                            return multiVariable;
                                        }
                                        return super.visitVariableDeclarations(multiVariable, ctx);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void methodParameter() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class FindNullableParameter extends JavaIsoVisitor<ExecutionContext> {
                                    boolean nullable;

                                    @Override
                                    public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                                        for (J.Annotation annotation : ((J.VariableDeclarations) method.getParameters().get(0)).getAllAnnotations()) {
                                            nullable |= "Nullable".equals(annotation.getSimpleName());
                                        }
                                        return method;
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.Cursor;
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.service.AnnotationService;
                                import org.openrewrite.java.tree.J;

                                class FindNullableParameter extends JavaIsoVisitor<ExecutionContext> {
                                    boolean nullable;

                                    @Override
                                    public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                                        for (J.Annotation annotation : service(AnnotationService.class).getAllAnnotations(new Cursor(getCursor(), method.getParameters().get(0)))) {
                                            nullable |= "Nullable".equals(annotation.getSimpleName());
                                        }
                                        return method;
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void outsideVisitor() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.java.tree.J;

                                    class Annotations {
                                        static boolean any(J.MethodDeclaration method) {
                                            return !method.getAllAnnotations().isEmpty();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void staticHelperCalledFromStaticMethod() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.J;

                                    class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                                        static boolean anyAnnotated(J.ClassDeclaration classDecl) {
                                            return annotated(classDecl);
                                        }

                                        private static boolean annotated(J.ClassDeclaration classDecl) {
                                            return !classDecl.getAllAnnotations().isEmpty();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void anonymousClassInVisitor() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.J;

                                    import java.util.Comparator;

                                    class SortMethods extends JavaIsoVisitor<ExecutionContext> {
                                        Comparator<J.MethodDeclaration> byAnnotationCount = new Comparator<J.MethodDeclaration>() {
                                            @Override
                                            public int compare(J.MethodDeclaration a, J.MethodDeclaration b) {
                                                return a.getAllAnnotations().size() - b.getAllAnnotations().size();
                                            }
                                        };
                                    }
                                    """
                    )
            );
        }
    }
}
