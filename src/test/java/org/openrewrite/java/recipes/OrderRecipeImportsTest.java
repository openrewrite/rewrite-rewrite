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
import org.openrewrite.java.style.ImportLayoutStyle;
import org.openrewrite.java.style.IntelliJ;
import org.openrewrite.style.NamedStyles;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static java.util.Collections.emptySet;
import static java.util.Collections.singletonList;
import static org.openrewrite.Tree.randomId;
import static org.openrewrite.java.Assertions.java;

class OrderRecipeImportsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new OrderRecipeImports());
    }

    @DocumentExample
    @Test
    void foldFiveImports() {
        rewriteRun(
          //language=java
          java(
            """
              import java.util.ArrayList;
              import java.util.HashMap;
              import java.util.HashSet;
              import java.util.LinkedList;
              import java.util.TreeMap;

              import static java.util.Collections.emptyEnumeration;
              import static java.util.Collections.emptyIterator;
              import static java.util.Collections.emptyList;
              import static java.util.Collections.emptyMap;
              import static java.util.Collections.emptySet;

              class A {
                  ArrayList v0;
                  HashMap v1;
                  HashSet v2;
                  LinkedList v3;
                  TreeMap v4;
                  Object emptyList = emptyList();
                  Object emptyMap = emptyMap();
                  Object emptySet = emptySet();
                  Object emptyIterator = emptyIterator();
                  Object emptyEnumeration = emptyEnumeration();
              }
              """,
            """
              import java.util.*;

              import static java.util.Collections.*;

              class A {
                  ArrayList v0;
                  HashMap v1;
                  HashSet v2;
                  LinkedList v3;
                  TreeMap v4;
                  Object emptyList = emptyList();
                  Object emptyMap = emptyMap();
                  Object emptySet = emptySet();
                  Object emptyIterator = emptyIterator();
                  Object emptyEnumeration = emptyEnumeration();
              }
              """
          )
        );
    }

    @Test
    void removeUnusedImports() {
        rewriteRun(
          //language=java
          java(
            """
              import java.util.ArrayList;
              import java.util.concurrent.*;

              import static java.util.Collections.emptyList;
              import static java.util.Objects.*;

              class A {
                  ArrayList v0;
                  Object emptyList = emptyList();
              }
              """,
            """
              import java.util.ArrayList;

              import static java.util.Collections.emptyList;

              class A {
                  ArrayList v0;
                  Object emptyList = emptyList();
              }
              """
          )
        );
    }

    @Test
    void unusedImportsDoNotCountTowardsWildcard() {
        rewriteRun(
          //language=java
          java(
            """
              import java.util.ArrayList;
              import java.util.HashMap;
              import java.util.HashSet;
              import java.util.LinkedList;
              import java.util.TreeMap;

              import static java.util.Collections.emptyEnumeration;
              import static java.util.Collections.emptyIterator;
              import static java.util.Collections.emptyList;
              import static java.util.Collections.emptyMap;
              import static java.util.Collections.emptySet;

              class A {
                  ArrayList v0;
                  HashMap v1;
                  HashSet v2;
                  LinkedList v3;
                  Object emptyList = emptyList();
                  Object emptyMap = emptyMap();
                  Object emptySet = emptySet();
                  Object emptyIterator = emptyIterator();
              }
              """,
            """
              import java.util.ArrayList;
              import java.util.HashMap;
              import java.util.HashSet;
              import java.util.LinkedList;

              import static java.util.Collections.emptyIterator;
              import static java.util.Collections.emptyList;
              import static java.util.Collections.emptyMap;
              import static java.util.Collections.emptySet;

              class A {
                  ArrayList v0;
                  HashMap v1;
                  HashSet v2;
                  LinkedList v3;
                  Object emptyList = emptyList();
                  Object emptyMap = emptyMap();
                  Object emptySet = emptySet();
                  Object emptyIterator = emptyIterator();
              }
              """
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void fourImports() {
            rewriteRun(
              //language=java
              java(
                """
                  import java.util.ArrayList;
                  import java.util.HashMap;
                  import java.util.HashSet;
                  import java.util.LinkedList;

                  import static java.util.Collections.emptyIterator;
                  import static java.util.Collections.emptyList;
                  import static java.util.Collections.emptyMap;
                  import static java.util.Collections.emptySet;

                  class A {
                      ArrayList v0;
                      HashMap v1;
                      HashSet v2;
                      LinkedList v3;
                      Object emptyList = emptyList();
                      Object emptyMap = emptyMap();
                      Object emptySet = emptySet();
                      Object emptyIterator = emptyIterator();
                  }
                  """
              )
            );
        }

        @Test
        void wildcardsOfThreeNames() {
            rewriteRun(
              //language=java
              java(
                """
                  import java.util.*;

                  import static java.util.Collections.*;

                  class A {
                      ArrayList v0;
                      HashMap v1;
                      HashSet v2;
                      Object emptyList = emptyList();
                      Object emptyMap = emptyMap();
                      Object emptySet = emptySet();
                  }
                  """
              )
            );
        }

        @Test
        void fiveImportsWhenStyleAsksForMore() {
            ImportLayoutStyle style = IntelliJ.importLayout().withClassCountToUseStarImport(99);
            rewriteRun(
              spec -> spec.parser(JavaParser.fromJavaVersion().styles(singletonList(
                new NamedStyles(randomId(), "test", "Test", null, emptySet(), singletonList(style))))),
              //language=java
              java(
                """
                  import java.util.ArrayList;
                  import java.util.HashMap;
                  import java.util.HashSet;
                  import java.util.LinkedList;
                  import java.util.TreeMap;

                  class A {
                      ArrayList v0;
                      HashMap v1;
                      HashSet v2;
                      LinkedList v3;
                      TreeMap v4;
                  }
                  """
              )
            );
        }
    }
}
