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

class UseRewriteTestDefaultsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseRewriteTestDefaults())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void shouldRefactorWhenAllTestsUseSameRecipe() {
        rewriteRun(
                java(
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                            org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                        );
                                    }
                                }
                                """,
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample());
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void shouldHandleComplexRecipeSpec() {
        rewriteRun(
                java(
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RewriteTest;
                                import org.openrewrite.java.JavaParser;

                                class MyTest implements RewriteTest {
                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            spec -> spec
                                                .recipe(new org.openrewrite.java.recipes.MissingOptionExample())
                                                .parser(JavaParser.fromJavaVersion().classpath("junit")),
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            spec -> spec
                                                .recipe(new org.openrewrite.java.recipes.MissingOptionExample())
                                                .parser(JavaParser.fromJavaVersion().classpath("junit")),
                                            org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                        );
                                    }
                                }
                                """,
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;
                                import org.openrewrite.java.JavaParser;

                                class MyTest implements RewriteTest {

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec
                                                .recipe(new org.openrewrite.java.recipes.MissingOptionExample())
                                                .parser(JavaParser.fromJavaVersion().classpath("junit"));
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void removeRecipeThatDefaultsAlreadySets() {
        rewriteRun(
                java(
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.text.ChangeText("changed"));
                                    }

                                    @Test
                                    void same() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.text.ChangeText("changed")),
                                            org.openrewrite.test.SourceSpecs.text("before", "changed")
                                        );
                                    }

                                    @Test
                                    void otherOption() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.text.ChangeText("other")),
                                            org.openrewrite.test.SourceSpecs.text("before", "other")
                                        );
                                    }
                                }
                                """,
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.text.ChangeText("changed"));
                                    }

                                    @Test
                                    void same() {
                                        rewriteRun(
                                            org.openrewrite.test.SourceSpecs.text("before", "changed")
                                        );
                                    }

                                    @Test
                                    void otherOption() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.text.ChangeText("other")),
                                            org.openrewrite.test.SourceSpecs.text("before", "other")
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void removeRepeatedRecipeOnTheSameLineAsSources() {
        rewriteRun(
                java(
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.java.recipes.FindRecipes());
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(spec -> spec.recipe(new org.openrewrite.java.recipes.FindRecipes()), org.openrewrite.test.SourceSpecs.text("a"));
                                    }
                                }
                                """,
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.java.recipes.FindRecipes());
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(org.openrewrite.test.SourceSpecs.text("a"));
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void keepOtherConfigurationAlongsideRepeatedRecipe() {
        rewriteRun(
                java(
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.java.recipes.FindRecipes()).cycles(1);
                                    }

                                    @Test
                                    void recipeFirst() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.java.recipes.FindRecipes())
                                                .expectedCyclesThatMakeChanges(1),
                                            org.openrewrite.test.SourceSpecs.text("a")
                                        );
                                    }

                                    @Test
                                    void recipeLast() {
                                        rewriteRun(
                                            spec -> spec.expectedCyclesThatMakeChanges(1)
                                                .recipe(new org.openrewrite.java.recipes.FindRecipes()),
                                            org.openrewrite.test.SourceSpecs.text("b")
                                        );
                                    }

                                    @Test
                                    void block() {
                                        rewriteRun(
                                            spec -> {
                                                spec.recipe(new org.openrewrite.java.recipes.FindRecipes());
                                                spec.expectedCyclesThatMakeChanges(1);
                                            },
                                            org.openrewrite.test.SourceSpecs.text("c")
                                        );
                                    }
                                }
                                """,
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.java.recipes.FindRecipes()).cycles(1);
                                    }

                                    @Test
                                    void recipeFirst() {
                                        rewriteRun(
                                            spec -> spec.expectedCyclesThatMakeChanges(1),
                                            org.openrewrite.test.SourceSpecs.text("a")
                                        );
                                    }

                                    @Test
                                    void recipeLast() {
                                        rewriteRun(
                                            spec -> spec.expectedCyclesThatMakeChanges(1),
                                            org.openrewrite.test.SourceSpecs.text("b")
                                        );
                                    }

                                    @Test
                                    void block() {
                                        rewriteRun(
                                            spec -> {
                                                spec.expectedCyclesThatMakeChanges(1);
                                            },
                                            org.openrewrite.test.SourceSpecs.text("c")
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void removeRepeatedDeclarativeRecipe() {
        rewriteRun(
                java(
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipeFromResources("org.openrewrite.java.recipes.RecipeTestingBestPractices");
                                    }

                                    @Test
                                    void same() {
                                        rewriteRun(
                                            spec -> {
                                                spec.recipeFromResources("org.openrewrite.java.recipes.RecipeTestingBestPractices");
                                            },
                                            org.openrewrite.test.SourceSpecs.text("a")
                                        );
                                    }

                                    @Test
                                    void other() {
                                        rewriteRun(
                                            spec -> spec.recipeFromResources("org.openrewrite.java.recipes.RecipeNullabilityBestPractices"),
                                            org.openrewrite.test.SourceSpecs.text("b")
                                        );
                                    }
                                }
                                """,
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipeFromResources("org.openrewrite.java.recipes.RecipeTestingBestPractices");
                                    }

                                    @Test
                                    void same() {
                                        rewriteRun(
                                            org.openrewrite.test.SourceSpecs.text("a")
                                        );
                                    }

                                    @Test
                                    void other() {
                                        rewriteRun(
                                            spec -> spec.recipeFromResources("org.openrewrite.java.recipes.RecipeNullabilityBestPractices"),
                                            org.openrewrite.test.SourceSpecs.text("b")
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void shouldHandleNestedClasses() {
        rewriteRun(
                java(
                        """
                                import org.junit.jupiter.api.Nested;
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Nested
                                    class NestedTest {
                                        @Test
                                        void test3() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                                org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                            );
                                        }

                                        @Test
                                        void test4() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                                org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                            );
                                        }
                                    }
                                }
                                """,
                        """
                                import org.junit.jupiter.api.Nested;
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample());
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Nested
                                    class NestedTest {
                                        @Test
                                        void test3() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                                org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                            );
                                        }

                                        @Test
                                        void test4() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                                org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                            );
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void shouldPreserveOtherRewriteRunOverloads() {
        rewriteRun(
                java(
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                            org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                        );
                                    }

                                    @Test
                                    void test3() {
                                        var input = "class C {}";
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                            org.openrewrite.java.Assertions.java(input, input)
                                        );
                                    }
                                }
                                """,
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample());
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                        );
                                    }

                                    @Test
                                    void test3() {
                                        var input = "class C {}";
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java(input, input)
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void shouldHandleClassWithFieldInitializedByMethodCall() {
        rewriteRun(
                java(
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RewriteTest;

                                import java.util.LinkedHashMap;
                                import java.util.Map;

                                class MyTest implements RewriteTest {

                                    private static final Map<String, String> PROPS = loadProperties();

                                    private static Map<String, String> loadProperties() {
                                        return new LinkedHashMap<>();
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                            org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                        );
                                    }
                                }
                                """,
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import java.util.LinkedHashMap;
                                import java.util.Map;

                                class MyTest implements RewriteTest {

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample());
                                    }

                                    private static final Map<String, String> PROPS = loadProperties();

                                    private static Map<String, String> loadProperties() {
                                        return new LinkedHashMap<>();
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                        );
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void shouldHandleMethodReference() {
        rewriteRun(
                java(
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {
                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            this::configureSpec,
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            this::configureSpec,
                                            org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                        );
                                    }

                                    private void configureSpec(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample());
                                    }
                                }
                                """,
                        """
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                class MyTest implements RewriteTest {

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        configureSpec(spec);
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                        );
                                    }

                                    private void configureSpec(RecipeSpec spec) {
                                        spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void shouldRefactorWhenNestedTestsSetTheirOwnRecipe() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.junit.jupiter.api.Nested;
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.java.recipes.MissingOptionExample;
                                import org.openrewrite.java.recipes.UseTreeRandomId;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class MyTest implements RewriteTest {
                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            spec -> spec.recipe(new MissingOptionExample()),
                                            java("class A {}", "class A { }")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            spec -> spec.recipe(new MissingOptionExample()),
                                            java("class B {}", "class B { }")
                                        );
                                    }

                                    @Nested
                                    class NoChange {
                                        @Test
                                        void test3() {
                                            rewriteRun(
                                                spec -> spec.recipe(new UseTreeRandomId()),
                                                java("class C {}")
                                            );
                                        }
                                    }
                                }
                                """,
                        """
                                import org.junit.jupiter.api.Nested;
                                import org.junit.jupiter.api.Test;
                                import org.openrewrite.java.recipes.MissingOptionExample;
                                import org.openrewrite.java.recipes.UseTreeRandomId;
                                import org.openrewrite.test.RecipeSpec;
                                import org.openrewrite.test.RewriteTest;

                                import static org.openrewrite.java.Assertions.java;

                                class MyTest implements RewriteTest {

                                    @Override
                                    public void defaults(RecipeSpec spec) {
                                        spec.recipe(new MissingOptionExample());
                                    }

                                    @Test
                                    void test1() {
                                        rewriteRun(
                                            java("class A {}", "class A { }")
                                        );
                                    }

                                    @Test
                                    void test2() {
                                        rewriteRun(
                                            java("class B {}", "class B { }")
                                        );
                                    }

                                    @Nested
                                    class NoChange {
                                        @Test
                                        void test3() {
                                            rewriteRun(
                                                spec -> spec.recipe(new UseTreeRandomId()),
                                                java("class C {}")
                                            );
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class NoChange {
        @Test
        void keepRecipeThatNestedTestsRunWithout() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.junit.jupiter.api.Nested;
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.java.recipes.MissingOptionExample;
                                    import org.openrewrite.test.RewriteTest;

                                    import static org.openrewrite.java.Assertions.java;

                                    class MyTest implements RewriteTest {
                                        @Test
                                        void test1() {
                                            rewriteRun(
                                                spec -> spec.recipe(new MissingOptionExample()),
                                                java("class A {}", "class A { }")
                                            );
                                        }

                                        @Test
                                        void test2() {
                                            rewriteRun(
                                                spec -> spec.recipe(new MissingOptionExample()),
                                                java("class B {}", "class B { }")
                                            );
                                        }

                                        @Nested
                                        class NoChange {
                                            @Test
                                            void test3() {
                                                rewriteRun(
                                                    java("class C {}")
                                                );
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void keepRecipeThatAnonymousClassRunsWithout() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.junit.jupiter.api.Nested;
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.java.recipes.MissingOptionExample;
                                    import org.openrewrite.test.RewriteTest;

                                    import static org.openrewrite.java.Assertions.java;

                                    class MyTest implements RewriteTest {
                                        @Test
                                        void test1() {
                                            rewriteRun(
                                                spec -> spec.recipe(new MissingOptionExample()),
                                                java("class A {}", "class A { }")
                                            );
                                        }

                                        @Test
                                        void test2() {
                                            rewriteRun(
                                                spec -> spec.recipe(new MissingOptionExample()),
                                                java("class B {}", "class B { }")
                                            );
                                        }

                                        @Nested
                                        class NoChange {
                                            @Test
                                            void test3() {
                                                Runnable runnable = new Runnable() {
                                                    @Override
                                                    public void run() {
                                                        rewriteRun(
                                                            java("class C {}")
                                                        );
                                                    }
                                                };
                                                runnable.run();
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void keepRecipeWhenNestedTestsSetTheirsConditionally() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.junit.jupiter.api.Nested;
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.java.recipes.MissingOptionExample;
                                    import org.openrewrite.java.recipes.UseTreeRandomId;
                                    import org.openrewrite.test.RewriteTest;

                                    import static org.openrewrite.java.Assertions.java;

                                    class MyTest implements RewriteTest {
                                        @Test
                                        void test1() {
                                            rewriteRun(
                                                spec -> spec.recipe(new MissingOptionExample()),
                                                java("class A {}", "class A { }")
                                            );
                                        }

                                        @Test
                                        void test2() {
                                            rewriteRun(
                                                spec -> spec.recipe(new MissingOptionExample()),
                                                java("class B {}", "class B { }")
                                            );
                                        }

                                        @Nested
                                        class NoChange {
                                            @Test
                                            void test3() {
                                                rewriteRun(
                                                    spec -> {
                                                        if (Runtime.version().feature() > 21) {
                                                            spec.recipe(new UseTreeRandomId());
                                                        }
                                                    },
                                                    java("class C {}")
                                                );
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void keepAssertionsThatNestedTestsDoNotMake() {
            rewriteRun(
                    //language=java
                    java(
                            """
                                    import org.junit.jupiter.api.Nested;
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.java.recipes.MissingOptionExample;
                                    import org.openrewrite.test.RewriteTest;

                                    import static org.openrewrite.java.Assertions.java;

                                    class MyTest implements RewriteTest {
                                        @Test
                                        void test1() {
                                            rewriteRun(
                                                spec -> spec.recipe(new MissingOptionExample()).expectedCyclesThatMakeChanges(1),
                                                java("class A {}", "class A { }")
                                            );
                                        }

                                        @Test
                                        void test2() {
                                            rewriteRun(
                                                spec -> spec.recipe(new MissingOptionExample()).expectedCyclesThatMakeChanges(1),
                                                java("class B {}", "class B { }")
                                            );
                                        }

                                        @Nested
                                        class NoChange {
                                            @Test
                                            void test3() {
                                                rewriteRun(
                                                    spec -> spec.recipe(new MissingOptionExample()),
                                                    java("class C {}")
                                                );
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void shouldNotRefactorWhenOnlyOneTest() {
            rewriteRun(
                    java(
                            """
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.test.RewriteTest;

                                    class MyTest implements RewriteTest {
                                        @Test
                                        void test1() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                                org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                            );
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void shouldNotRefactorWhenTestsUseDifferentRecipes() {
            rewriteRun(
                    java(
                            """
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.test.RewriteTest;

                                    class MyTest implements RewriteTest {
                                        @Test
                                        void test1() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                                org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                            );
                                        }

                                        @Test
                                        void test2() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.FindRecipes()),
                                                org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                            );
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void shouldNotRefactorWhenSomeTestsHaveDifferentSpecs() {
            rewriteRun(
                    java(
                            """
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.test.RewriteTest;

                                    class MyTest implements RewriteTest {
                                        @Test
                                        void test1() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                                org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                            );
                                        }

                                        @Test
                                        void test2() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()).expectedCyclesThatMakeChanges(2),
                                                org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                            );
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void shouldNotRefactorWhenDefaultsAlreadyExists() {
            rewriteRun(
                    java(
                            """
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;

                                    class MyTest implements RewriteTest {
                                        @Override
                                        public void defaults(RecipeSpec spec) {
                                            spec.recipe(new org.openrewrite.java.recipes.FindRecipes());
                                        }

                                        @Test
                                        void test1() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                                org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                            );
                                        }

                                        @Test
                                        void test2() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                                org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                            );
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void shouldHandleTestsWithNoRecipeSpec() {
            rewriteRun(
                    java(
                            """
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.test.RewriteTest;

                                    class MyTest implements RewriteTest {
                                        @Test
                                        void test1() {
                                            rewriteRun(
                                                org.openrewrite.java.Assertions.java("class A {}", "class A {}")
                                            );
                                        }

                                        @Test
                                        void test2() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample()),
                                                org.openrewrite.java.Assertions.java("class B {}", "class B {}")
                                            );
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void keepRecipeWhenDefaultsMaySetAnother() {
            rewriteRun(
                    java(
                            """
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;

                                    class MyTest implements RewriteTest {
                                        boolean other;

                                        @Override
                                        public void defaults(RecipeSpec spec) {
                                            spec.recipe(new org.openrewrite.java.recipes.FindRecipes());
                                            if (other) {
                                                spec.recipe(new org.openrewrite.java.recipes.MissingOptionExample());
                                            }
                                        }

                                        @Test
                                        void test1() {
                                            rewriteRun(
                                                spec -> spec.recipe(new org.openrewrite.java.recipes.FindRecipes()),
                                                org.openrewrite.test.SourceSpecs.text("a")
                                            );
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void keepRecipeInNestedClassWithoutDefaults() {
            rewriteRun(
                    java(
                            """
                                    import org.junit.jupiter.api.Nested;
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;

                                    class MyTest implements RewriteTest {
                                        @Override
                                        public void defaults(RecipeSpec spec) {
                                            spec.recipe(new org.openrewrite.java.recipes.FindRecipes());
                                        }

                                        @Nested
                                        class Inner implements RewriteTest {
                                            @Test
                                            void test1() {
                                                rewriteRun(
                                                    spec -> spec.recipe(new org.openrewrite.java.recipes.FindRecipes()),
                                                    org.openrewrite.test.SourceSpecs.text("a")
                                                );
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void keepEmptySpec() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;
                                    import org.openrewrite.test.SourceSpecs;

                                    interface MyTest extends RewriteTest {
                                        @Override
                                        default void defaults(RecipeSpec spec) {
                                            spec.recipe(new org.openrewrite.java.recipes.FindRecipes());
                                        }

                                        default void run(SourceSpecs... sourceSpecs) {
                                            rewriteRun(spec -> {
                                            }, sourceSpecs);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void keepSpecThatIsTheOnlyArgument() {
            rewriteRun(
                    java(
                            """
                                    import org.junit.jupiter.api.Test;
                                    import org.openrewrite.test.RecipeSpec;
                                    import org.openrewrite.test.RewriteTest;

                                    class MyTest implements RewriteTest {
                                        @Override
                                        public void defaults(RecipeSpec spec) {
                                            spec.recipe(new org.openrewrite.java.recipes.FindRecipes());
                                        }

                                        @Test
                                        void test1() {
                                            rewriteRun(spec -> spec.recipe(new org.openrewrite.java.recipes.FindRecipes()));
                                        }
                                    }
                                    """
                    )
            );
        }
    }
}
