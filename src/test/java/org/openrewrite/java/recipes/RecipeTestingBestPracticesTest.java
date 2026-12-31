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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.openrewrite.DocumentExample;
import org.openrewrite.java.JavaParser;
import org.openrewrite.kotlin.KotlinParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.kotlin.Assertions.kotlin;
import static org.openrewrite.test.SourceSpecs.text;

class RecipeTestingBestPracticesTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.recipes.rewrite.OpenRewriteRecipeBestPractices")
          .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void collapsesSingleReturnLambdaWithInlineActual() {
        rewriteRun(
          java(
            """
              import org.openrewrite.test.RewriteTest;

              import java.util.function.UnaryOperator;

              import static org.assertj.core.api.Assertions.assertThat;

              class FooTest implements RewriteTest {
                  UnaryOperator<String> assertion() {
                      return after -> {
                          assertThat(after).contains("~~>");
                          return after;
                      };
                  }
              }
              """,
            """
              import org.openrewrite.test.RewriteTest;

              import java.util.function.UnaryOperator;

              import static org.assertj.core.api.Assertions.assertThat;

              class FooTest implements RewriteTest {
                  UnaryOperator<String> assertion() {
                      return after -> assertThat(after).contains("~~>").actual();
                  }
              }

              """
          )
        );
    }

    @Test
    void addCheckReturnValueAnnotationToLombokConfig() {
        rewriteRun(
          text(
            """
              config.stopBubbling = true
              """,
            """
              config.stopBubbling = true
              lombok.checkReturnValueAnnotation += lombok
              """,
            spec -> spec.path("lombok.config").noTrim()
          )
        );
    }

    @Test
    void markRecipesCsvAsGenerated() {
        rewriteRun(
          text(
            null,
            """
              **/META-INF/rewrite/recipes.csv linguist-generated
              """,
            spec -> spec.path(".gitattributes")
          ),
          text(
            "ecosystem,packageName,name\n",
            spec -> spec.path("src/main/resources/META-INF/rewrite/recipes.csv")
          )
        );
    }

    @Test
    void deleteExamplesYml() {
        rewriteRun(
          text(
            """
              type: specs.openrewrite.org/v1beta/example
              recipeName: org.openrewrite.java.recipes.SingleDocumentExample
              """,
            null,
            spec -> spec.path("src/main/resources/META-INF/rewrite/examples.yml")
          ),
          text(
            """
              type: specs.openrewrite.org/v1beta/example
              recipeName: org.openrewrite.java.recipes.SingleDocumentExample
              """,
            null,
            spec -> spec.path("rewrite-java/src/main/resources/META-INF/rewrite/examples.yml")
          )
        );
    }

    @Test
    void findIgnoredResultsOfLstWithers() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;

              import static java.util.Collections.emptyList;

              class Foo {
                  void foo(J.Literal literal, J.MethodInvocation method) {
                      literal.withValue(1);
                      method.withArguments(emptyList());
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;

              import static java.util.Collections.emptyList;

              class Foo {
                  void foo(J.Literal literal, J.MethodInvocation method) {
                      /*~~(The result of `withValue` is ignored, but `@CheckReturnValue` on the method says callers must use it. Use the result, remove the call, or annotate the method with `@CanIgnoreReturnValue` if ignoring it is fine.)~~>*/literal.withValue(1);
                      /*~~(The result of `withArguments` is ignored, but `@CheckReturnValue` on package `org.openrewrite.java.tree` says callers must use it. Use the result, remove the call, or annotate the method with `@CanIgnoreReturnValue` if ignoring it is fine.)~~>*/method.withArguments(emptyList());
                  }
              }

              """
          )
        );
    }

    @Test
    void saysWhatToDoInsteadOfTurningTypeValidationOff() {
        rewriteRun(
          java(
            """
              import org.openrewrite.test.RecipeSpec;
              import org.openrewrite.test.RewriteTest;
              import org.openrewrite.test.TypeValidation;

              class LooseTest implements RewriteTest {
                  @Override
                  public void defaults(RecipeSpec spec) {
                      spec.typeValidationOptions(TypeValidation.none());
                  }
              }
              """,
            """
              import org.openrewrite.test.RecipeSpec;
              import org.openrewrite.test.RewriteTest;
              import org.openrewrite.test.TypeValidation;

              class LooseTest implements RewriteTest {
                  @Override
                  public void defaults(RecipeSpec spec) {
                      spec.typeValidationOptions(/*~~(This turns off all type validation. Fix the missing types, or relax only the validation that fails.)~~>*/TypeValidation.none());
                  }
              }

              """
          )
        );
    }

    @Test
    void findsQualityChecksTurnedOffButNotOn() {
        rewriteRun(
          java(
            """
              import org.openrewrite.test.RecipeQualityValidation;
              import org.openrewrite.test.RecipeSpec;
              import org.openrewrite.test.RewriteTest;

              class QualityTest implements RewriteTest {
                  @Override
                  public void defaults(RecipeSpec spec) {
                      spec.recipeQualityValidation(RecipeQualityValidation.builder().parserTypedTrees(true).build());
                  }

                  void loose(RecipeSpec spec) {
                      spec.recipeQualityValidation(RecipeQualityValidation.builder().minimalFormatting(false).build());
                  }
              }
              """,
            """
              import org.openrewrite.test.RecipeQualityValidation;
              import org.openrewrite.test.RecipeSpec;
              import org.openrewrite.test.RewriteTest;

              class QualityTest implements RewriteTest {
                  @Override
                  public void defaults(RecipeSpec spec) {
                      spec.recipeQualityValidation(RecipeQualityValidation.builder().parserTypedTrees(true).build());
                  }

                  void loose(RecipeSpec spec) {
                      spec.recipeQualityValidation(/*~~(Fix what this quality check reports in the recipe instead of turning the check off in the test.)~~>*/RecipeQualityValidation.builder().minimalFormatting(false).build());
                  }
              }

              """
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void threeStaticImports() {
            rewriteRun(
              java(
                """
                  import static java.util.Collections.emptyList;
                  import static java.util.Collections.emptyMap;
                  import static java.util.Collections.emptySet;

                  class A {
                      Object list = emptyList();
                      Object map = emptyMap();
                      Object set = emptySet();
                  }

                  """
              )
            );
        }

        @Test
        void staticWildcardOfThreeNames() {
            rewriteRun(
              java(
                """
                  import static java.util.Collections.*;

                  class A {
                      Object list = emptyList();
                      Object map = emptyMap();
                      Object set = emptySet();
                  }

                  """
              )
            );
        }

        @Test
        void wildcardOfThreeTypes() {
            rewriteRun(
              java(
                """
                  import java.util.*;

                  class A {
                      List<String> list;
                      Map<String, String> map;
                      Set<String> set;
                  }

                  """
              )
            );
        }

        @Test
        void singleLineIfInKotlin() {
            rewriteRun(
              spec -> spec.parser(KotlinParser.builder().classpath(JavaParser.runtimeClasspath())),
              kotlin(
                """
                  import org.openrewrite.Recipe

                  fun countSteps(recipe: Recipe): Int {
                      if (recipe.recipeList.isEmpty()) return 1
                      return recipe.recipeList.size
                  }

                  """
              )
            );
        }

        @Test
        void arraysAsListWithNullElement() {
            rewriteRun(
              java(
                """
                  import org.openrewrite.test.RewriteTest;

                  import java.util.Arrays;
                  import java.util.List;

                  class FooTest implements RewriteTest {
                      List<String> expected() {
                          return Arrays.asList("a", null);
                      }
                  }

                  """
              )
            );
        }

        @Test
        void doNotChangeRefasterTemplates() {
            rewriteRun(
              spec -> spec.parser(JavaParser.fromJavaVersion().dependsOn(
                """
                  package com.google.errorprone.refaster.annotation;
                  public @interface AfterTemplate {}
                  """,
                """
                  package com.google.errorprone.refaster.annotation;
                  public @interface BeforeTemplate {}
                  """)),
              java(
                """
                  import com.google.errorprone.refaster.annotation.AfterTemplate;
                  import com.google.errorprone.refaster.annotation.BeforeTemplate;

                  import java.util.Comparator;

                  public class UseStringCaseInsensitiveOrder {
                      @BeforeTemplate
                      Comparator<String> before() {
                          return (s1, s2) -> s1.compareToIgnoreCase(s2);
                      }

                      @AfterTemplate
                      Comparator<String> after() {
                          return String.CASE_INSENSITIVE_ORDER;
                      }
                  }
                  """
              )
            );
        }

        @Test
        void doNotChangeGeneratedParsers() {
            rewriteRun(
              java(
                """
                  import java.util.ArrayList;
                  import java.util.List;

                  public class CobolParser {
                      List<String> tokens() {
                          List<String> tokens = new ArrayList<String>();
                          return tokens;
                      }
                  }
                  """,
                spec -> spec.path("src/main/java/org/openrewrite/cobol/internal/grammar/CobolParser.java")
              )
            );
        }

        @ParameterizedTest
        @ValueSource(strings = {
          "src/test/resources/project/src/main/java/Tokens.java",
          "rewrite-maven-plugin/src/test/resources-its/project/src/main/java/Tokens.java",
          "src/integrationTest/resources/Tokens.java",
          "src/expected/java/Tokens.java"
        })
        void doNotChangeTestFixtures(String path) {
            rewriteRun(
              java(
                """
                  import java.util.ArrayList;
                  import java.util.List;

                  public class Tokens {
                      List<String> tokens() {
                          List<String> tokens = new ArrayList<String>();
                          return tokens;
                      }
                  }
                  """,
                spec -> spec.path(path)
              )
            );
        }

        @Test
        void doNotChangeKotlinRecipeDslPatterns() {
            rewriteRun(
              spec -> spec.parser(KotlinParser.builder().classpath("rewrite-core", "rewrite-kotlin")),
              kotlin(
                """
                  import org.openrewrite.Recipe
                  import org.openrewrite.recipe
                  import java.util.Collections

                  val ReverseInPlace: Recipe = recipe(
                      displayName = "Reverse in place",
                      description = "Reverse the list in place.",
                  ) {
                      edit {
                          rewrite { list: MutableList<Int> -> Collections.reverse(list) } to { list -> list.reverse() }
                      }
                  }
                  """
              )
            );
        }

        @Test
        void retainExistingCheckReturnValueAnnotation() {
            rewriteRun(
              text(
                """
                  lombok.checkReturnValueAnnotation += lombok
                  """,
                spec -> spec.path("lombok.config").noTrim()
              )
            );
        }
    }
}
