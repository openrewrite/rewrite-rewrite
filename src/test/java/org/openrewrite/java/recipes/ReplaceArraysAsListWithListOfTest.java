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
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class ReplaceArraysAsListWithListOfTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new ReplaceArraysAsListWithListOf());
    }

    @DocumentExample
    @Test
    void replaceArraysAsList() {
        rewriteRun(
          //language=java
          java(
            """
              import java.util.Arrays;
              import java.util.List;

              class A {
                  List<String> names = Arrays.asList("a", "b");
                  List<Object> mixed = Arrays.asList("a", 1);
                  List<String> empty = Arrays.asList();
                  List<String> wrapped = Arrays.asList(
                          "a", // first
                          "b");
              }
              """,
            """
              import java.util.List;

              class A {
                  List<String> names = List.of("a", "b");
                  List<Object> mixed = List.of("a", 1);
                  List<String> empty = List.of();
                  List<String> wrapped = List.of(
                          "a", // first
                          "b");
              }
              """
          )
        );
    }

    @Test
    void replaceStaticallyImportedAsList() {
        rewriteRun(
          //language=java
          java(
            """
              import java.util.Collection;

              import static java.util.Arrays.asList;

              class A {
                  Collection<String> names = asList("a", "b");
              }
              """,
            """
              import java.util.Collection;
              import java.util.List;

              class A {
                  Collection<String> names = List.of("a", "b");
              }
              """
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void nullElements() {
            rewriteRun(
              //language=java
              java(
                """
                  import java.util.Arrays;
                  import java.util.List;

                  class A {
                      List<Object> literal = Arrays.asList("a", null);
                      List<Object> cast = Arrays.asList("a", (String) null);
                      List<String> array = Arrays.asList(new String[]{"a", null});
                      List<String> emptyArray = Arrays.asList(new String[2]);

                      List<Object> ternary(boolean known) {
                          return Arrays.asList("a", (known ? "b" : null));
                      }
                  }
                  """
              )
            );
        }

        @Test
        void explicitTypeArguments() {
            rewriteRun(
              //language=java
              java(
                """
                  import java.util.Arrays;
                  import java.util.List;

                  class A {
                      List<Object> names = Arrays.<Object>asList("a", "b");
                  }
                  """
              )
            );
        }
    }
}
