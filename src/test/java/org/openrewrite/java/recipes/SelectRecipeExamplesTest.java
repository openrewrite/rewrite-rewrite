/*
 * Copyright 2025 the original author or authors.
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

class SelectRecipeExamplesTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipes(new SelectRecipeExamples())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void selectFirstExample() {
        rewriteRun(
                //language=java
                java(
                        """
                                package org.openrewrite.java.cleanup;

                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class UnnecessaryParenthesesTest implements RewriteTest {

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(Recipe.noop());
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \""",
                                            \"""
                                              AFTER
                                              \"""
                                          )
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \""",
                                            \"""
                                              AFTER
                                              \"""
                                          )
                                        );
                                    }
                                }
                                """,
                        """
                                package org.openrewrite.java.cleanup;

                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.DocumentExample;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class UnnecessaryParenthesesTest implements RewriteTest {

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(Recipe.noop());
                                    }

                                    @DocumentExample
                                    @Test
                                    void test1() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \""",
                                            \"""
                                              AFTER
                                              \"""
                                          )
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \""",
                                            \"""
                                              AFTER
                                              \"""
                                          )
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void skipNotChangedTest() {
        rewriteRun(
                //language=java
                java(
                        """
                                package org.openrewrite.java.cleanup;

                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class UnnecessaryParenthesesTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(Recipe.noop());
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \"""
                                          )
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \""",
                                            \"""
                                              AFTER
                                              \"""
                                          )
                                        );
                                    }
                                }
                                """,
                        """
                                package org.openrewrite.java.cleanup;

                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.DocumentExample;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class UnnecessaryParenthesesTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(Recipe.noop());
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \"""
                                          )
                                        );
                                    }

                                    @DocumentExample
                                    @Test
                                    void test2() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \""",
                                            \"""
                                              AFTER
                                              \"""
                                          )
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void skipIssueAnnotatedTests() {
        rewriteRun(
                //language=java
                java(
                        """
                                package org.openrewrite.java.cleanup;

                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.Issue;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class UnnecessaryParenthesesTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(Recipe.noop());
                                    }

                                    @Issue("https://github.com/openrewrite/rewrite/issues/x")
                                    @Test
                                    void test1() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \""",
                                            \"""
                                              AFTER
                                              \"""
                                          )
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \""",
                                            \"""
                                              AFTER
                                              \"""
                                          )
                                        );
                                    }
                                }
                                """,
                        """
                                package org.openrewrite.java.cleanup;

                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.DocumentExample;
                                import org.openrewrite.Issue;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class UnnecessaryParenthesesTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(Recipe.noop());
                                    }

                                    @Issue("https://github.com/openrewrite/rewrite/issues/x")
                                    @Test
                                    void test1() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \""",
                                            \"""
                                              AFTER
                                              \"""
                                          )
                                        );
                                    }

                                    @DocumentExample
                                    @Test
                                    void test2() {
                                        rewriteRun(
                                          java(
                                            \"""
                                              BEFORE
                                              \""",
                                            \"""
                                              AFTER
                                              \"""
                                          )
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void selectWithinDirectory() {
        rewriteRun(
                //language=java
                java(
                        """
                                package org.openrewrite.java.cleanup;

                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;
                                import static org.openrewrite.test.SourceSpecs.dir;

                                class UnnecessaryParenthesesTest implements RewriteTest {

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(Recipe.noop());
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                          dir(
                                            "src/",
                                            java(
                                              ""\"
                                                BEFORE
                                                ""\",
                                              ""\"
                                                AFTER
                                                ""\"
                                            )
                                          )
                                        );
                                    }
                                }
                                """,
                        """
                                package org.openrewrite.java.cleanup;

                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.DocumentExample;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;
                                import static org.openrewrite.test.SourceSpecs.dir;

                                class UnnecessaryParenthesesTest implements RewriteTest {

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(Recipe.noop());
                                    }

                                    @DocumentExample
                                    @Test
                                    void test1() {
                                        rewriteRun(
                                          dir(
                                            "src/",
                                            java(
                                              ""\"
                                                BEFORE
                                                ""\",
                                              ""\"
                                                AFTER
                                                ""\"
                                            )
                                          )
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void selectAtLeastOneChangedSourceSpec() {
        rewriteRun(
                java(
                        """
                                package org.openrewrite.staticanalysis;

                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class ChainStringBuilderAppendCallsTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(Recipe.noop());
                                    }

                                    @Test
                                    void test() {
                                        rewriteRun(
                                         java(
                                           ""\"
                                             class A {
                                                 void method1() {
                                                 }
                                             }
                                             ""\",
                                           ""\"
                                             class A {
                                                 void method2() {
                                                 }
                                             }
                                             ""\"
                                          ),
                                          // the following SourceSpec leads to "No changes were made" in the docs, regrettably
                                          java(
                                            \"""
                                              class B {
                                                  void method1() {
                                                  }
                                              }
                                              \""",
                                              spec -> spec.after(actual -> {
                                                  String method2 = "method2";
                                                  return ""\"
                                                     class B {
                                                         void %s() {
                                                         }
                                                     }
                                                     ""\".formatted(method2);
                                                  })
                                          )
                                        );
                                    }
                                }
                                """,
                        """
                                package org.openrewrite.staticanalysis;

                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.DocumentExample;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class ChainStringBuilderAppendCallsTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(Recipe.noop());
                                    }

                                    @DocumentExample
                                    @Test
                                    void test() {
                                        rewriteRun(
                                         java(
                                           ""\"
                                             class A {
                                                 void method1() {
                                                 }
                                             }
                                             ""\",
                                           ""\"
                                             class A {
                                                 void method2() {
                                                 }
                                             }
                                             ""\"
                                          ),
                                          // the following SourceSpec leads to "No changes were made" in the docs, regrettably
                                          java(
                                            \"""
                                              class B {
                                                  void method1() {
                                                  }
                                              }
                                              \""",
                                              spec -> spec.after(actual -> {
                                                  String method2 = "method2";
                                                  return ""\"
                                                     class B {
                                                         void %s() {
                                                         }
                                                     }
                                                     ""\".formatted(method2);
                                                  })
                                          )
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void skipTestsThatOnlyAssertOnParsedSources() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package org.openrewrite.java.cleanup;

                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.test.RewriteTest;

                                    import static org.junit.jupiter.api.Assertions.assertEquals;
                                    import static org.openrewrite.java.Assertions.java;

                                    class ParserTest implements RewriteTest {
                                        @Test
                                        void test1() {
                                            rewriteRun(
                                              java(
                                                \"""
                                                  class A {}
                                                  \""",
                                                spec -> spec.afterRecipe(cu -> assertEquals("A", "A"))
                                              )
                                            );
                                        }
                                    }
                                    """
                    )
            );
        }


        @Test
        void skipDisabledAnnotatedTests() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package org.openrewrite.java.cleanup;

                                    import org.junit.jupiter.api.Disabled;
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.Recipe;
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;

                                    import static org.openrewrite.java.Assertions.java;

                                    class UnnecessaryParenthesesTest implements RewriteTest {
                                        @Override
                                        public void defaults(RecipeSpec spec) {
                                            spec.recipe(Recipe.noop());
                                        }

                                        @Disabled("some reason")
                                        @Test
                                        void test1() {
                                            rewriteRun(
                                              java(
                                                \"""
                                                  BEFORE
                                                  \""",
                                                \"""
                                                  AFTER
                                                  \"""
                                              )
                                            );
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void ignoreIfHasAnnotated() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    package org.openrewrite.java.cleanup;

                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.Recipe;
                                    import org.openrewrite.DocumentExample;
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;

                                    import static org.openrewrite.java.Assertions.java;

                                    class UnnecessaryParenthesesTest implements RewriteTest {
                                        @Override
                                        public void defaults(RecipeSpec spec) {
                                            spec.recipe(Recipe.noop());
                                        }

                                        @DocumentExample
                                        @Test
                                        void test1() {
                                            rewriteRun(
                                              java(
                                                \"""
                                                  BEFORE
                                                  \""",
                                                \"""
                                                  AFTER
                                                  \"""
                                              )
                                            );
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void skipNestedClasses() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.junit.jupiter.api.Nested;
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.test.RewriteTest;

                                    import static org.openrewrite.test.SourceSpecs.text;

                                    class OuterClass implements RewriteTest {
                                      @Nested
                                      class InnerClass {
                                        @Test
                                        void test1() {
                                          rewriteRun(text("before", "after"));
                                        }
                                      }
                                    }
                                    """
                    )
            );
        }
    }
}
