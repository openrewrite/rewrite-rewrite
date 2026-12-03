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

class UseCaseLabelsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseCaseLabels())
          .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void noneMatchType() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;

              class Complexity {
                  boolean isDefault(J.Case caze) {
                      return caze.getExpressions().stream().noneMatch(
                              expr -> expr instanceof J.Identifier &&
                                      "default".equals(((J.Identifier) expr).getSimpleName()));
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;

              class Complexity {
                  boolean isDefault(J.Case caze) {
                      return caze.getCaseLabels().stream().noneMatch(
                              expr -> expr instanceof J.Identifier &&
                                      "default".equals(((J.Identifier) expr).getSimpleName()));
                  }
              }
              """
          )
        );
    }

    @Test
    void anyMatchType() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;

              class Labels {
                  boolean hasLiteral(J.Case caze) {
                      return caze.getExpressions().stream().anyMatch(e -> e instanceof J.Literal);
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;

              class Labels {
                  boolean hasLiteral(J.Case caze) {
                      return caze.getCaseLabels().stream().anyMatch(e -> e instanceof J.Literal);
                  }
              }
              """
          )
        );
    }

    @Test
    void patternCheckedAndCast() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;

              class Labels {
                  boolean isDefault(J.Case case_) {
                      return case_.getPattern() instanceof J.Identifier && "default".equals(((J.Identifier) case_.getPattern()).getSimpleName());
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;

              class Labels {
                  boolean isDefault(J.Case case_) {
                      return case_.getCaseLabels().get(0) instanceof J.Identifier && "default".equals(((J.Identifier) case_.getCaseLabels().get(0)).getSimpleName());
                  }
              }
              """
          )
        );
    }

    @Test
    void patternAsTemplateParameter() {
        rewriteRun(
          java(
            """
              import org.openrewrite.Cursor;
              import org.openrewrite.java.JavaTemplate;
              import org.openrewrite.java.tree.Expression;
              import org.openrewrite.java.tree.J;
              import org.openrewrite.java.tree.JavaCoordinates;

              class Labels {
                  J toIf(Cursor cursor, JavaCoordinates coordinates, Expression selector, J.Case[] cases) {
                      return JavaTemplate.apply("if(#{any()} == #{any()}) {\\n}", cursor, coordinates, selector, cases[0].getPattern());
                  }
              }
              """,
            """
              import org.openrewrite.Cursor;
              import org.openrewrite.java.JavaTemplate;
              import org.openrewrite.java.tree.Expression;
              import org.openrewrite.java.tree.J;
              import org.openrewrite.java.tree.JavaCoordinates;

              class Labels {
                  J toIf(Cursor cursor, JavaCoordinates coordinates, Expression selector, J.Case[] cases) {
                      return JavaTemplate.apply("if(#{any()} == #{any()}) {\\n}", cursor, coordinates, selector, cases[0].getCaseLabels().get(0));
                  }
              }
              """
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void patternAsExpression() {
            rewriteRun(
              java(
                """
                  import org.openrewrite.java.tree.Expression;
                  import org.openrewrite.java.tree.J;

                  class Labels {
                      Expression first(J.Case caze) {
                          Expression pattern = caze.getPattern();
                          return pattern;
                      }
                  }
                  """
              )
            );
        }

        @Test
        void patternAsExpressionArgument() {
            rewriteRun(
              java(
                """
                  import org.openrewrite.java.tree.Expression;
                  import org.openrewrite.java.tree.J;

                  class Labels {
                      J.Case first(J.Case caze) {
                          return ifFor(caze.getPattern());
                      }

                      J.Case ifFor(Expression pattern) {
                          return null;
                      }
                  }
                  """
              )
            );
        }

        @Test
        void expressionsIterated() {
            rewriteRun(
              java(
                """
                  import org.openrewrite.java.tree.Expression;
                  import org.openrewrite.java.tree.J;

                  import java.util.List;

                  class Labels {
                      void collect(J.Case caze, List<Expression> labels) {
                          for (Expression label : caze.getExpressions()) {
                              labels.add(label);
                          }
                      }
                  }
                  """
              )
            );
        }

        @Test
        void lambdaUsesExpression() {
            rewriteRun(
              java(
                """
                  import org.openrewrite.java.tree.J;

                  class Labels {
                      boolean typed(J.Case caze) {
                          return caze.getExpressions().stream().anyMatch(e -> e instanceof J.Literal && e.getType() != null);
                      }
                  }
                  """
              )
            );
        }

        @Test
        void allMatch() {
            rewriteRun(
              java(
                """
                  import org.openrewrite.java.tree.J;

                  class Labels {
                      boolean onlyLiterals(J.Case caze) {
                          return caze.getExpressions().stream().allMatch(e -> e instanceof J.Literal);
                      }
                  }
                  """
              )
            );
        }

        @Test
        void explicitlyTypedParameter() {
            rewriteRun(
              java(
                """
                  import org.openrewrite.java.tree.Expression;
                  import org.openrewrite.java.tree.J;

                  class Labels {
                      boolean hasLiteral(J.Case caze) {
                          return caze.getExpressions().stream().anyMatch((Expression e) -> e instanceof J.Literal);
                      }
                  }
                  """
              )
            );
        }
    }
}
