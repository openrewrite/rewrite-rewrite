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
import org.openrewrite.test.SourceSpecs;

import static org.openrewrite.java.Assertions.*;
import static org.openrewrite.kotlin.Assertions.kotlin;
import static org.openrewrite.kotlin.Assertions.srcTestKotlin;

class FindRecipesWithoutTestClassTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec
          .recipe(new FindRecipesWithoutTestClass())
          .parser(JavaParser.fromJavaVersion().classpath("rewrite-core", "rewrite-test"))
          .parser(KotlinParser.builder().classpath("rewrite-core", "rewrite-test"));
    }

    @DocumentExample
    @Test
    void recipeWithoutTestClass() {
        rewriteRun(
          srcMainJava(
            java(
              """
                package com.acme;

                import org.openrewrite.Recipe;

                public class Foo extends Recipe {
                    @Override
                    public String getDisplayName() {
                        return "Foo";
                    }

                    @Override
                    public String getDescription() {
                        return "Foo.";
                    }
                }
                """,
              """
                package com.acme;

                import org.openrewrite.Recipe;

                public class /*~~(Add `FooTest` to run only this recipe, unless its input or output does not compile without other recipes.)~~>*/Foo extends Recipe {
                    @Override
                    public String getDisplayName() {
                        return "Foo";
                    }

                    @Override
                    public String getDescription() {
                        return "Foo.";
                    }
                }
                """
            )
          ),
          srcTestJava(
            java(
              """
                package com.acme;

                class CompositeTest implements org.openrewrite.test.RewriteTest {
                }
                """
            )
          )
        );
    }

    @Test
    void testClassInAnotherPackage() {
        rewriteRun(
          srcMainJava(
            java(
              """
                package com.acme.json;

                public class Indents extends org.openrewrite.Recipe {
                    @Override
                    public String getDisplayName() {
                        return "Indents";
                    }

                    @Override
                    public String getDescription() {
                        return "Indents.";
                    }
                }
                """,
              """
                package com.acme.json;

                public class /*~~(Add `IndentsTest` to run only this recipe, unless its input or output does not compile without other recipes.)~~>*/Indents extends org.openrewrite.Recipe {
                    @Override
                    public String getDisplayName() {
                        return "Indents";
                    }

                    @Override
                    public String getDescription() {
                        return "Indents.";
                    }
                }
                """
            )
          ),
          srcTestJava(
            java(
              """
                package com.acme.yaml;

                class IndentsTest implements org.openrewrite.test.RewriteTest {
                }
                """
            )
          )
        );
    }

    @Test
    void testClassThatRunsNoRecipe() {
        rewriteRun(
          srcMainJava(
            java(
              """
                package com.acme;

                public class Foo extends org.openrewrite.Recipe {
                    @Override
                    public String getDisplayName() {
                        return "Foo";
                    }

                    @Override
                    public String getDescription() {
                        return "Foo.";
                    }
                }
                """,
              """
                package com.acme;

                public class /*~~(Add `FooTest` to run only this recipe, unless its input or output does not compile without other recipes.)~~>*/Foo extends org.openrewrite.Recipe {
                    @Override
                    public String getDisplayName() {
                        return "Foo";
                    }

                    @Override
                    public String getDescription() {
                        return "Foo.";
                    }
                }
                """
            )
          ),
          srcTestJava(
            java(
              """
                package com.acme;

                class FooTest {
                }
                """
            )
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void testClassInheritingRewriteTest() {
            rewriteRun(
              srcMainJava(recipe()),
              srcTestJava(
                java(
                  """
                    package com.acme;

                    abstract class RecipeTestBase implements org.openrewrite.test.RewriteTest {
                    }
                    """
                ),
                java(
                  """
                    package com.acme;

                    class FooTest extends RecipeTestBase {
                    }
                    """
                )
              )
            );
        }

        @Test
        void javaTestClass() {
            rewriteRun(
              srcMainJava(recipe()),
              srcTestJava(
                java(
                  """
                    package com.acme;

                    class FooTest implements org.openrewrite.test.RewriteTest {
                    }
                    """
                )
              )
            );
        }

        @Test
        void kotlinTestClass() {
            rewriteRun(
              srcMainJava(recipe()),
              srcTestKotlin(
                kotlin(
                  """
                    package com.acme

                    class FooTest : org.openrewrite.test.RewriteTest
                    """
                )
              )
            );
        }

        @Test
        void testClassInAnotherModule() {
            rewriteRun(
              mavenProject("recipes", srcMainJava(recipe())),
              mavenProject("recipes-test",
                srcTestJava(
                  java(
                    """
                      package com.acme;

                      class FooTest implements org.openrewrite.test.RewriteTest {
                      }
                      """
                  )
                )
              )
            );
        }

        @Test
        void abstractRecipe() {
            rewriteRun(
              srcMainJava(
                java(
                  """
                    public abstract class AbstractFoo extends org.openrewrite.Recipe {
                    }
                    """
                )
              )
            );
        }

        @Test
        void nestedRecipe() {
            rewriteRun(
              srcMainJava(
                java(
                  """
                    import org.openrewrite.Recipe;

                    public class Foo {
                        private static class Adapter extends Recipe {
                            @Override
                            public String getDisplayName() {
                                return "Adapter";
                            }

                            @Override
                            public String getDescription() {
                                return "Adapter.";
                            }
                        }
                    }
                    """
                )
              )
            );
        }

        @Test
        void recipeInTestSources() {
            rewriteRun(
              srcTestJava(recipe())
            );
        }

        @Test
        void notARecipe() {
            rewriteRun(
              srcMainJava(
                java(
                  """
                    import org.openrewrite.Recipe;

                    public class Foo {
                        Recipe recipe;
                    }
                    """
                )
              )
            );
        }

        private SourceSpecs recipe() {
            return java(
              """
                package com.acme;

                public class Foo extends org.openrewrite.Recipe {
                    @Override
                    public String getDisplayName() {
                        return "Foo";
                    }

                    @Override
                    public String getDescription() {
                        return "Foo.";
                    }
                }
                """
            );
        }
    }
}
