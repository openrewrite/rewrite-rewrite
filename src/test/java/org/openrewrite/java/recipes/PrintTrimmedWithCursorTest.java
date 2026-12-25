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
import org.openrewrite.kotlin.KotlinParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.kotlin.Assertions.kotlin;

class PrintTrimmedWithCursorTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new PrintTrimmedWithCursor())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void passCursorInVisitorMethod() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        String name = method.getName().printTrimmed();
                                        return super.visitMethodInvocation(method, ctx);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        String name = method.getName().printTrimmed(getCursor());
                                        return super.visitMethodInvocation(method, ctx);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void anonymousVisitor() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.TreeVisitor;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class Sample {
                                    TreeVisitor<?, ExecutionContext> visitor() {
                                        return new JavaIsoVisitor<ExecutionContext>() {
                                            @Override
                                            public J.Literal visitLiteral(J.Literal literal, ExecutionContext ctx) {
                                                String text = literal.printTrimmed();
                                                return super.visitLiteral(literal, ctx);
                                            }
                                        };
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.TreeVisitor;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class Sample {
                                    TreeVisitor<?, ExecutionContext> visitor() {
                                        return new JavaIsoVisitor<ExecutionContext>() {
                                            @Override
                                            public J.Literal visitLiteral(J.Literal literal, ExecutionContext ctx) {
                                                String text = literal.printTrimmed(getCursor());
                                                return super.visitLiteral(literal, ctx);
                                            }
                                        };
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void lambdaInVisitorMethod() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        method.getArguments().forEach(arg -> System.out.println(arg.printTrimmed()));
                                        return super.visitMethodInvocation(method, ctx);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        method.getArguments().forEach(arg -> System.out.println(arg.printTrimmed(getCursor())));
                                        return super.visitMethodInvocation(method, ctx);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void constructorArgumentInVisitorMethod() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        StringBuilder name = new StringBuilder(method.getName().printTrimmed());
                                        return super.visitMethodInvocation(method, ctx);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        StringBuilder name = new StringBuilder(method.getName().printTrimmed(getCursor()));
                                        return super.visitMethodInvocation(method, ctx);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void helperMethodOfVisitor() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        String name = name(method);
                                        return super.visitMethodInvocation(method, ctx);
                                    }

                                    private String name(J.MethodInvocation method) {
                                        return method.getName().printTrimmed();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        String name = name(method);
                                        return super.visitMethodInvocation(method, ctx);
                                    }

                                    private String name(J.MethodInvocation method) {
                                        return method.getName().printTrimmed(getCursor());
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

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        String name = name(method);
                                        return super.visitMethodInvocation(method, ctx);
                                    }

                                    private static String name(J.MethodInvocation method) {
                                        return method.getName().printTrimmed();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        String name = name(method);
                                        return super.visitMethodInvocation(method, ctx);
                                    }

                                    private String name(J.MethodInvocation method) {
                                        return method.getName().printTrimmed(getCursor());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void staticAsFirstModifier() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        String name = name(method);
                                        return super.visitMethodInvocation(method, ctx);
                                    }

                                    static private String name(J.MethodInvocation method) {
                                        return method.getName().printTrimmed();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        String name = name(method);
                                        return super.visitMethodInvocation(method, ctx);
                                    }

                                    private String name(J.MethodInvocation method) {
                                        return method.getName().printTrimmed(getCursor());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void recursiveStaticHelper() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.Expression;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        String text = text(method.getName());
                                        return super.visitMethodInvocation(method, ctx);
                                    }

                                    private static String text(Expression expression) {
                                        if (expression instanceof J.Parentheses) {
                                            return text(((J.Parentheses<Expression>) expression).getTree());
                                        }
                                        return expression.printTrimmed();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.Expression;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        String text = text(method.getName());
                                        return super.visitMethodInvocation(method, ctx);
                                    }

                                    private String text(Expression expression) {
                                        if (expression instanceof J.Parentheses) {
                                            return text(((J.Parentheses<Expression>) expression).getTree());
                                        }
                                        return expression.printTrimmed(getCursor());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void staticHelperCalledFromLambda() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.Expression;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        method.getArguments().forEach(arg -> System.out.println(text(arg)));
                                        return super.visitMethodInvocation(method, ctx);
                                    }

                                    private static String text(Expression expression) {
                                        return expression.printTrimmed();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.java.JavaIsoVisitor;
                                import org.openrewrite.java.tree.Expression;
                                import org.openrewrite.java.tree.J;

                                class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                    @Override
                                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                        method.getArguments().forEach(arg -> System.out.println(text(arg)));
                                        return super.visitMethodInvocation(method, ctx);
                                    }

                                    private String text(Expression expression) {
                                        return expression.printTrimmed(getCursor());
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void staticHelperCalledFromStaticMethod() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.J;

                                    class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                        static String named(J.MethodInvocation method) {
                                            return name(method);
                                        }

                                        private static String name(J.MethodInvocation method) {
                                            return method.getName().printTrimmed();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void staticHelperUsedAsMethodReference() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.Expression;
                                    import org.openrewrite.java.tree.J;

                                    import java.util.stream.Collectors;

                                    class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                        @Override
                                        public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                            String arguments = method.getArguments().stream()
                                                    .map(SampleVisitor::text)
                                                    .collect(Collectors.joining(", "));
                                            return super.visitMethodInvocation(method, ctx);
                                        }

                                        private static String text(Expression expression) {
                                            return expression.printTrimmed();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void staticHelperCalledFromAnonymousClass() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.J;

                                    import java.util.Comparator;

                                    class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                        @Override
                                        public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                            Comparator<J.MethodInvocation> byName = new Comparator<J.MethodInvocation>() {
                                                @Override
                                                public int compare(J.MethodInvocation a, J.MethodInvocation b) {
                                                    return name(a).compareTo(name(b));
                                                }
                                            };
                                            return super.visitMethodInvocation(method, ctx);
                                        }

                                        private static String name(J.MethodInvocation method) {
                                            return method.getName().printTrimmed();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void staticHelperCalledWithClassName() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.J;

                                    class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                        @Override
                                        public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                            String name = SampleVisitor.name(method);
                                            return super.visitMethodInvocation(method, ctx);
                                        }

                                        private static String name(J.MethodInvocation method) {
                                            return method.getName().printTrimmed();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void kotlinVisitor() {
            rewriteRun(
                    spec -> spec.parser(KotlinParser.builder().classpath(JavaParser.runtimeClasspath())),
                    kotlin(
                            """
                                    import org.openrewrite.ExecutionContext
                                    import org.openrewrite.java.JavaIsoVisitor
                                    import org.openrewrite.java.tree.J

                                    class SampleVisitor : JavaIsoVisitor<ExecutionContext>() {
                                        override fun visitMethodInvocation(method: J.MethodInvocation, ctx: ExecutionContext): J.MethodInvocation {
                                            val name = method.name.printTrimmed()
                                            return super.visitMethodInvocation(method, ctx)
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void printTrimmedInConstructor() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.J;

                                    class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                        SampleVisitor(J.MethodInvocation method) {
                                            System.out.println(method.getName().printTrimmed());
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void staticHelperCalledFromConstructor() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.J;

                                    class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                        private final String name;

                                        SampleVisitor(J.MethodInvocation method) {
                                            this.name = name(method);
                                        }

                                        private static String name(J.MethodInvocation method) {
                                            return method.getName().printTrimmed();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void annotationBeforeStaticModifier() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.J;

                                    class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                        @Override
                                        public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                            String name = name(method);
                                            return super.visitMethodInvocation(method, ctx);
                                        }

                                        private @SuppressWarnings("unused") static String name(J.MethodInvocation method) {
                                            return method.getName().printTrimmed();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void nonPrivateStaticHelper() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.J;

                                    class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                        static String name(J.MethodInvocation method) {
                                            return method.getName().printTrimmed();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void outsideVisitor() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.java.tree.J;

                                    class Names {
                                        String name(J.MethodInvocation method) {
                                            return method.getName().printTrimmed();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void anonymousClassInsideVisitor() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.J;

                                    import java.util.Comparator;

                                    class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                        @Override
                                        public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                            Comparator<J> byText = new Comparator<J>() {
                                                @Override
                                                public int compare(J a, J b) {
                                                    return a.printTrimmed().compareTo(b.printTrimmed());
                                                }
                                            };
                                            return super.visitMethodInvocation(method, ctx);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void nonJavaVisitor() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.Tree;
                                    import org.openrewrite.TreeVisitor;
                                    import org.openrewrite.java.tree.J;

                                    class SampleVisitor extends TreeVisitor<Tree, ExecutionContext> {
                                        @Override
                                        public Tree preVisit(Tree tree, ExecutionContext ctx) {
                                            if (tree instanceof J) {
                                                String text = ((J) tree).printTrimmed();
                                            }
                                            return tree;
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void alreadyPassesCursor() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.ExecutionContext;
                                    import org.openrewrite.java.JavaIsoVisitor;
                                    import org.openrewrite.java.tree.J;

                                    class SampleVisitor extends JavaIsoVisitor<ExecutionContext> {
                                        @Override
                                        public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                                            String name = method.getName().printTrimmed(getCursor());
                                            return super.visitMethodInvocation(method, ctx);
                                        }
                                    }
                                    """
                    )
            );
        }
    }
}
