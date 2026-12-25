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

class ReorderTestMethodsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipes(new ReorderTestMethods())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void reorderTestMethods() {
        rewriteRun(
                //language=java
                java(
                        """
                                package org.openrewrite.java.cleanup;

                                import org.junit.jupiter.api.AfterEach;
                                import org.junit.jupiter.api.BeforeEach;
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.DocumentExample;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class UnnecessaryParenthesesTest implements RewriteTest {

                                    private static void leadingHelperMethod() {
                                        // This method should not affect the ordering of test methods.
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

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(Recipe.noop());
                                    }

                                    @BeforeEach void foo(){}

                                    @AfterEach void bar(){}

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

                                    private static void trailingHelperMethod() {
                                        // This method should not affect the ordering of test methods.
                                    }
                                }
                                """,
                        """
                                package org.openrewrite.java.cleanup;

                                import org.junit.jupiter.api.AfterEach;
                                import org.junit.jupiter.api.BeforeEach;
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.DocumentExample;
                                import org.openrewrite.Recipe;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class UnnecessaryParenthesesTest implements RewriteTest {

                                    private static void leadingHelperMethod() {
                                        // This method should not affect the ordering of test methods.
                                    }

                                    @BeforeEach void foo(){}

                                    @AfterEach void bar(){}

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

                                    private static void trailingHelperMethod() {
                                        // This method should not affect the ordering of test methods.
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void keepOverriddenMethodsAboveDocumentExample() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.DocumentExample;
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.test.RewriteTest;
                                import org.openrewrite.test.SourceSpec;

                                class SomeTest implements RewriteTest {

                                    @Override
                                    public ExecutionContext defaultExecutionContext(SourceSpec<?>[] sourceSpecs) {
                                        return RewriteTest.super.defaultExecutionContext(sourceSpecs);
                                    }

                                    @DocumentExample
                                    @Test
                                    void first() {
                                    }

                                    @Test
                                    void second() {
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void doNotReorderNestedClassesWithoutDocumentExample() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.DocumentExample;
                                import org.openrewrite.test.RewriteTest;

                                class SomeTest implements RewriteTest {

                                    @DocumentExample
                                    @Test
                                    void first() {
                                    }

                                    static class Analysis extends Base {

                                        public Analysis(String name) {
                                            super(name);
                                        }

                                        @Override
                                        protected String initial() {
                                            return "";
                                        }

                                        private String transfer(String in) {
                                            return in;
                                        }

                                        @Override
                                        protected String merge(String left, String right) {
                                            return left + right;
                                        }
                                    }

                                    static abstract class Base {
                                        Base(String name) {
                                        }

                                        protected abstract String initial();

                                        protected abstract String merge(String left, String right);
                                    }
                                }
                                """
                )
        );
    }
}
