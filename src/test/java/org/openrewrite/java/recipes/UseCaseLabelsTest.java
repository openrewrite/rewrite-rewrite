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

class UseCaseLabelsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseCaseLabels())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void noneMatchType() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;

                                class Complexity {
                                    boolean isDefault(J.Case caze) {
                                        return caze.getExpressions().stream().noneMatch(
                                                expr -> expr instanceof J.Identifier &&
                                                        "default".equals(((J.Identifier) expr).getSimpleName()));
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.J;

                                class Complexity {
                                    boolean isDefault(J.Case caze) {
                                        return caze.getCaseLabels().stream().noneMatch(
                                                expr -> expr instanceof J.Identifier &&
                                                        "default".equals(((J.Identifier) expr).getSimpleName()));
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void anyMatchType() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;

                                class Labels {
                                    boolean hasLiteral(J.Case caze) {
                                        return caze.getExpressions().stream().anyMatch(e -> e instanceof J.Literal);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.J;

                                class Labels {
                                    boolean hasLiteral(J.Case caze) {
                                        return caze.getCaseLabels().stream().anyMatch(e -> e instanceof J.Literal);
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void expressionsIterated() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.java.tree.Expression;
                                    import org.openrewrite.java.tree.J;

                                    import java.util.List;

                                    class Labels {
                                        void collect(J.Case caze, List<Expression> labels) {
                                            for (Expression label : caze.getExpressions()) {
                                                labels.add(label);
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void lambdaUsesExpression() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.java.tree.J;

                                    class Labels {
                                        boolean typed(J.Case caze) {
                                            return caze.getExpressions().stream().anyMatch(e -> e instanceof J.Literal && e.getType() != null);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void allMatch() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.java.tree.J;

                                    class Labels {
                                        boolean onlyLiterals(J.Case caze) {
                                            return caze.getExpressions().stream().allMatch(e -> e instanceof J.Literal);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void explicitlyTypedParameter() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.java.tree.Expression;
                                    import org.openrewrite.java.tree.J;

                                    class Labels {
                                        boolean hasLiteral(J.Case caze) {
                                            return caze.getExpressions().stream().anyMatch((Expression e) -> e instanceof J.Literal);
                                        }
                                    }
                                    """
                    )
            );
        }
    }
}
