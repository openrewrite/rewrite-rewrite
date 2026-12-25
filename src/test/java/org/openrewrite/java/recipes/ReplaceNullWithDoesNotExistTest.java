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

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class ReplaceNullWithDoesNotExistTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new ReplaceNullWithDoesNotExist())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void replaceFirstNullArgument() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    void test() {
                                        java(null, "after content");
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    void test() {
                                        java(doesNotExist(), "after content");
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void replaceSecondNullArgument() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    void test() {
                                        java("before content", null);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    void test() {
                                        java("before content", doesNotExist());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void replaceOnlyFirstNullWhenBothAreNull() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    void test() {
                                        java(null, null);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    void test() {
                                        java(doesNotExist(), doesNotExist());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void handleYamlAssertions() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.yaml.Assertions.yaml;

                                class Test implements RewriteTest {
                                    void test() {
                                        yaml(null, "content: value");
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.yaml.Assertions.yaml;

                                class Test implements RewriteTest {
                                    void test() {
                                        yaml(doesNotExist(), "content: value");
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void handleThreeArgumentMethods() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    void test() {
                                        java(null, "after", spec -> spec.path("Test.java"));
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    void test() {
                                        java(doesNotExist(), "after", spec -> spec.path("Test.java"));
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void doNotCallInstanceMethodFromStaticContext() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import org.openrewrite.test.SourceSpecs;

                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    static final SourceSpecs FIELD = java(null, "class A {}");

                                    static SourceSpecs method() {
                                        return java(null, "class B {}");
                                    }

                                    static class Specs {
                                        SourceSpecs nested() {
                                            return java(null, "class C {}");
                                        }
                                    }
                                }
                                """
                ),
                //language=java
                java(
                        """
                                import org.openrewrite.test.SourceSpecs;

                                import static org.openrewrite.java.Assertions.java;

                                class Helper {
                                    SourceSpecs method() {
                                        return java(null, "class D {}");
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void doNotCallInstanceMethodFromImplicitlyStaticContext() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import org.openrewrite.test.SourceSpecs;

                                import static org.openrewrite.java.Assertions.java;

                                interface Test extends RewriteTest {
                                    SourceSpecs CONSTANT = java(null, "class A {}");

                                    enum NestedEnum {
                                        INSTANCE;

                                        SourceSpecs method() {
                                            return java(null, "class B {}");
                                        }
                                    }

                                    record NestedRecord(int i) {
                                        SourceSpecs method() {
                                            return java(null, "class C {}");
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void replaceInAnonymousRewriteTest() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class Helper {
                                    static final RewriteTest TEST = new RewriteTest() {
                                        void test() {
                                            rewriteRun(java(null, "class A {}"));
                                        }
                                    };
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class Helper {
                                    static final RewriteTest TEST = new RewriteTest() {
                                        void test() {
                                            rewriteRun(java(doesNotExist(), "class A {}"));
                                        }
                                    };
                                }
                                """
                )
        );
    }

    @Test
    void replaceInNestedTestClass() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    class Nested {
                                        void test() {
                                            rewriteRun(java(null, "class A {}"));
                                        }
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    class Nested {
                                        void test() {
                                            rewriteRun(java(doesNotExist(), "class A {}"));
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void doNotChangeNonNullArguments() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    void test() {
                                        java("before", "after");
                                        java("single argument");
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void doNotChangeNullInNonAssertionMethods() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                class Test implements RewriteTest {
                                    void test() {
                                        someMethod(null, null);
                                        String.valueOf(null);
                                    }

                                    void someMethod(Object a, Object b) {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void preserveFormatting() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    void test() {
                                        java(
                                            null,
                                            \"\"\"
                                            public class Foo {
                                            }
                                            \"\"\"
                                        );
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                import static org.openrewrite.java.Assertions.java;

                                class Test implements RewriteTest {
                                    void test() {
                                        java(
                                            doesNotExist(),
                                            \"\"\"
                                            public class Foo {
                                            }
                                            \"\"\"
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void handleFullyQualifiedAssertionCalls() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.test.RewriteTest;
                                class Test implements RewriteTest {
                                    void test() {
                                        org.openrewrite.java.Assertions.java(null, "after");
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.test.RewriteTest;
                                class Test implements RewriteTest {
                                    void test() {
                                        org.openrewrite.java.Assertions.java(doesNotExist(), "after");
                                    }
                                }
                                """
                )
        );
    }
}
