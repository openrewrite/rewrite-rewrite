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

class UseRecipeQualityValidationTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseRecipeQualityValidation())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void inTestMethod() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import org.openrewrite.test.TypeValidation;

                                class SomeTest implements RewriteTest {
                                    void test() {
                                        rewriteRun(spec -> spec.afterTypeValidationOptions(TypeValidation.none()));
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RecipeQualityValidation;
                                import org.openrewrite.test.RewriteTest;
                                import org.openrewrite.test.TypeValidation;

                                class SomeTest implements RewriteTest {
                                    void test() {
                                        rewriteRun(spec -> spec.recipeQualityValidation(RecipeQualityValidation.builder().types(TypeValidation.none()).build()));
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void inDefaultsThatAlsoSetsOtherOptions() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;
                                import org.openrewrite.test.TypeValidation;

                                class SomeTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.afterTypeValidationOptions(TypeValidation.all().methodInvocations(false))
                                          .cycles(1);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RecipeQualityValidation;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;
                                import org.openrewrite.test.TypeValidation;

                                class SomeTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipeQualityValidation(RecipeQualityValidation.builder().types(TypeValidation.all().methodInvocations(false)).build())
                                          .cycles(1);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void keepsChainLayoutAndComment() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;
                                import org.openrewrite.test.TypeValidation;

                                class SomeTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.cycles(1)
                                          .expectedCyclesThatMakeChanges(1)
                                          // the output is not typed
                                          .afterTypeValidationOptions(TypeValidation.none());
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RecipeQualityValidation;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;
                                import org.openrewrite.test.TypeValidation;

                                class SomeTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.cycles(1)
                                          .expectedCyclesThatMakeChanges(1)
                                          // the output is not typed
                                          .recipeQualityValidation(RecipeQualityValidation.builder().types(TypeValidation.none()).build());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void staticallyImportedTypeValidation() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.test.TypeValidation.none;

                                class SomeTest implements RewriteTest {
                                    void test() {
                                        rewriteRun(spec -> spec.afterTypeValidationOptions(none()));
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RecipeQualityValidation;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.test.TypeValidation.none;

                                class SomeTest implements RewriteTest {
                                    void test() {
                                        rewriteRun(spec -> spec.recipeQualityValidation(RecipeQualityValidation.builder().types(none()).build()));
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void defaultsOfAbstractBaseClass() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;
                                    import org.openrewrite.test.TypeValidation;

                                    abstract class BaseTest implements RewriteTest {
                                        @Override
                                        public void defaults(RecipeSpec spec) {
                                            spec.afterTypeValidationOptions(TypeValidation.none());
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void testsOfTheDeprecatedOptionItself() {
            rewriteRun(
                    java(
                            """
                                    package org.openrewrite.test;

                                    class UnneededOptOutsTest implements RewriteTest {
                                        void test() {
                                            rewriteRun(spec -> spec.afterTypeValidationOptions(TypeValidation.none()));
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void classDefaultsSetRecipeQualityValidation() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.test.RecipeQualityValidation;
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;
                                    import org.openrewrite.test.TypeValidation;

                                    class SomeTest implements RewriteTest {
                                        @Override
                                        public void defaults(RecipeSpec spec) {
                                            spec.recipeQualityValidation(RecipeQualityValidation.builder().compilableOutput(false).build());
                                        }

                                        void test() {
                                            rewriteRun(spec -> spec.afterTypeValidationOptions(TypeValidation.none()));
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void sameMethodSetsRecipeQualityValidation() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.test.RecipeQualityValidation;
                                    import org.openrewrite.test.RewriteTest;
                                    import org.openrewrite.test.TypeValidation;

                                    class SomeTest implements RewriteTest {
                                        void test() {
                                            rewriteRun(spec -> spec
                                              .recipeQualityValidation(RecipeQualityValidation.builder().compilableOutput(false).build())
                                              .afterTypeValidationOptions(TypeValidation.none()));
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void superclassDeclaresDefaults() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;

                                    abstract class BaseTest implements RewriteTest {
                                        @Override
                                        public void defaults(RecipeSpec spec) {
                                        }
                                    }
                                    """
                    ),
                    java(
                            """
                                    import org.openrewrite.test.TypeValidation;

                                    class SomeTest extends BaseTest {
                                        void test() {
                                            rewriteRun(spec -> spec.afterTypeValidationOptions(TypeValidation.none()));
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void interfaceDeclaresDefaults() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;

                                    interface BaseTest extends RewriteTest {
                                        @Override
                                        default void defaults(RecipeSpec spec) {
                                        }
                                    }
                                    """
                    ),
                    java(
                            """
                                    import org.openrewrite.test.TypeValidation;

                                    class SomeTest implements BaseTest {
                                        void test() {
                                            rewriteRun(spec -> spec.afterTypeValidationOptions(TypeValidation.none()));
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void outerClassDefaultsSetRecipeQualityValidation() {
            rewriteRun(
                    java(
                            """
                                    import org.junit.jupiter.api.Nested;
                                    import org.openrewrite.test.RecipeQualityValidation;
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;
                                    import org.openrewrite.test.TypeValidation;

                                    class SomeTest implements RewriteTest {
                                        @Override
                                        public void defaults(RecipeSpec spec) {
                                            spec.recipeQualityValidation(RecipeQualityValidation.builder().compilableOutput(false).build());
                                        }

                                        @Nested
                                        class Inner {
                                            void test() {
                                                rewriteRun(spec -> spec.afterTypeValidationOptions(TypeValidation.none()));
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }
    }
}
