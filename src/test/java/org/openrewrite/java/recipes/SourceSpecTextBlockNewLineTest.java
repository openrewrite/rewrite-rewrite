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
import org.openrewrite.java.style.TabsAndIndentsStyle;
import org.openrewrite.kotlin.KotlinParser;
import org.openrewrite.style.NamedStyles;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import java.util.List;
import java.util.Set;

import static org.openrewrite.Tree.randomId;
import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.kotlin.Assertions.kotlin;

class SourceSpecTextBlockNewLineTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new SourceSpecTextBlockNewLine())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()).styles(
                        List.of(
                                new NamedStyles(
                                        randomId(), "test", "test", "test", Set.of(), List.of(
                                        new TabsAndIndentsStyle(false, 4, 4, 2, false)
                                )
                                )
                        )
                )
                );
    }

    @DocumentExample
    @Test
    void newlineAfterClosing() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                      rewriteRun(
                                         text(
                                            \"""
                                             class Test {
                                \s
                                                \s
                                                 void test() {
                                                     System.out.println("Hello, world!");
                                                 }
                                             }
                                             \""")
                                      );
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                      rewriteRun(
                                         text(
                                            ""\"
                                             class Test {
                                \s
                                                \s
                                                 void test() {
                                                     System.out.println("Hello, world!");
                                                 }
                                             }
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
    void newlineAfterOpening() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                      rewriteRun(
                                         text(\"""
                                             class Test {
                                \s
                                                \s
                                                 void test() {
                                                     System.out.println("Hello, world!");
                                                 }
                                             }
                                             \"""
                                         )
                                      );
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                      rewriteRun(
                                         text(
                                           ""\"
                                             class Test {
                                \s
                                                \s
                                                 void test() {
                                                     System.out.println("Hello, world!");
                                                 }
                                             }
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
    void newlineBetweenMultipleTextBlocks() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                      rewriteRun(
                                         text(
                                           \"""
                                             class Test {
                                \s
                                                \s
                                                 void test() {
                                                     System.out.println("Hello, world!");
                                                 }
                                             }
                                             \""", ""\"
                                             class Test {
                                \s
                                                \s
                                                 void test() {
                                                     System.out.println("Hello, world!");
                                                 }
                                             }
                                             ""\"
                                         )
                                      );
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                      rewriteRun(
                                         text(
                                           \"""
                                             class Test {
                                \s
                                                \s
                                                 void test() {
                                                     System.out.println("Hello, world!");
                                                 }
                                             }
                                             \""",
                                           ""\"
                                             class Test {
                                \s
                                                \s
                                                 void test() {
                                                     System.out.println("Hello, world!");
                                                 }
                                             }
                                             ""\"
                                         )
                                      );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void newlineWithConsumer() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                      rewriteRun(
                                         text(
                                           \"""
                                             class Test {
                                \s
                                                \s
                                                 void test() {
                                                     System.out.println("Hello, world!");
                                                 }
                                             }
                                             \""", sourceSpecs -> {}
                                         )
                                      );
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                      rewriteRun(
                                         text(
                                           ""\"
                                             class Test {
                                \s
                                                \s
                                                 void test() {
                                                     System.out.println("Hello, world!");
                                                 }
                                             }
                                             \""",
                                           sourceSpecs -> {
                                           }
                                         )
                                      );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void doNotReflowContentsOnLargeContinuationIndent() {
        rewriteRun(
                spec -> spec.parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath())),
                //language=java
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                        rewriteRun(
                                          text(\"""
                                            module github.com/example/app

                                            go 1.21
                                            \""")
                                        );
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                        rewriteRun(
                                          text(
                                            \"""
                                            module github.com/example/app

                                            go 1.21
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
    void doNotDuplicateComment() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                      rewriteRun(
                                         //language=markdown
                                         text(
                                           \"""
                                           # Header
                                           \""")
                                      );
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.test.SourceSpecs.text;

                                class MyRecipeTest implements RewriteTest {
                                    void test() {
                                      rewriteRun(
                                         //language=markdown
                                         text(
                                           \"""
                                           # Header
                                           \"""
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
        void builderToString() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.openrewrite.test.RewriteTest;
                                    import static org.openrewrite.test.SourceSpecs.text;

                                    class MyRecipeTest implements RewriteTest {
                                        void test() {
                                          rewriteRun(
                                             text(
                                                \"""
                                                 class Test {
                                    \s
                                                    \s
                                                     void test() {
                                                         System.out.println("Hello, world!");
                                                     }
                                                 }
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
        void noChangeWhenNotTextBlock() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.openrewrite.test.RewriteTest;
                                    import static org.openrewrite.test.SourceSpecs.text;

                                    class MyRecipeTest implements RewriteTest {
                                        void test() {
                                          rewriteRun(
                                             text("(1 + 1)"),
                                             text("(1 + 1)", "1 + 1")
                                          );
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void noChangeWhenTextBlockHasNoWhitespace() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.openrewrite.test.RewriteTest;
                                    import static org.openrewrite.test.SourceSpecs.text;

                                    class MyRecipeTest implements RewriteTest {
                                        void test() {
                                          rewriteRun(text(
                                               \"""
                                               # Header
                                               \"""
                                          ));
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void keepKotlinTrailingCommaAfterTextBlock() {
            rewriteRun(
                    spec -> spec.parser(KotlinParser.builder().classpath(JavaParser.runtimeClasspath())),
                    //language=kotlin
                    kotlin(
                            """
                                    import org.openrewrite.test.RewriteTest
                                    import org.openrewrite.test.SourceSpecs.text

                                    class MyRecipeTest : RewriteTest {
                                        fun test() {
                                            rewriteRun(
                                                text(
                                                    \"""
                                                    fun blank(c: Char): Boolean = c.isWhitespace()
                                                    \""",
                                                    \"""
                                                    fun blank(c: Char): Boolean = Character.isWhitespace(c)
                                                    \""",
                                                ),
                                            )
                                        }
                                    }
                                    """
                    )
            );
        }
    }
}
