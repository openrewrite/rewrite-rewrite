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

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.java;

class FindTypeUtilsAdoptionCandidatesTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new FindTypeUtilsAdoptionCandidates())
          .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void fieldOwnerCheck() {
        rewriteRun(
          spec -> spec.dataTable(TypeUtilsAdoptionCandidates.Row.class, rows -> {
              assertThat(rows).hasSize(1);
              assertThat(rows.getFirst().getEnclosingMethod()).isEqualTo("Check#isHttpMethodConstant");
              assertThat(rows.getFirst().getPattern()).isEqualTo("Field owner check");
          }),
          java(
            """
              import org.openrewrite.java.tree.Expression;
              import org.openrewrite.java.tree.J;
              import org.openrewrite.java.tree.JavaType;
              import org.openrewrite.java.tree.TypeUtils;

              class Check {
                  boolean isHttpMethodConstant(Expression expression) {
                      JavaType.Variable variable = null;
                      if (expression instanceof J.FieldAccess) {
                          variable = ((J.FieldAccess) expression).getName().getFieldType();
                      } else if (expression instanceof J.Identifier) {
                          variable = ((J.Identifier) expression).getFieldType();
                      }
                      return variable != null && TypeUtils.isOfClassType(variable.getOwner(), "org.springframework.http.HttpMethod");
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.Expression;
              import org.openrewrite.java.tree.J;
              import org.openrewrite.java.tree.JavaType;
              import org.openrewrite.java.tree.TypeUtils;

              class Check {
                  boolean isHttpMethodConstant(Expression expression) {
                      JavaType.Variable variable = null;
                      if (expression instanceof J.FieldAccess) {
                          variable = ((J.FieldAccess) expression).getName().getFieldType();
                      } else if (expression instanceof J.Identifier) {
                          variable = ((J.Identifier) expression).getFieldType();
                      }
                      return variable != null && /*~~(This checks by hand which class owns a field. Use `TypeUtils.isFieldDeclaredBy` instead, as long as the variable is a field and the class has to match exactly.)~~>*/TypeUtils.isOfClassType(variable.getOwner(), "org.springframework.http.HttpMethod");
                  }
              }
              """
          )
        );
    }

    @Test
    void ownerComparedWithAType() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;
              import org.openrewrite.java.tree.TypeUtils;

              class Check {
                  boolean declaredHere(J.Identifier i, J.ClassDeclaration cd) {
                      return TypeUtils.isOfType(i.getFieldType().getOwner(), cd.getType());
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;
              import org.openrewrite.java.tree.TypeUtils;

              class Check {
                  boolean declaredHere(J.Identifier i, J.ClassDeclaration cd) {
                      return /*~~(This checks by hand which class owns a field. Use `TypeUtils.isFieldDeclaredBy` instead, as long as the variable is a field and the class has to match exactly.)~~>*/TypeUtils.isOfType(i.getFieldType().getOwner(), cd.getType());
                  }
              }
              """
          )
        );
    }

    @Test
    void climbingFindOverriddenMethod() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.JavaType;
              import org.openrewrite.java.tree.TypeUtils;

              import java.util.Optional;

              class Climb {
                  int depth(JavaType.Method method) {
                      int depth = 0;
                      Optional<JavaType.Method> overridden = TypeUtils.findOverriddenMethod(method);
                      while (overridden.isPresent()) {
                          depth++;
                          overridden = TypeUtils.findOverriddenMethod(overridden.get());
                      }
                      return depth;
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.JavaType;
              import org.openrewrite.java.tree.TypeUtils;

              import java.util.Optional;

              class Climb {
                  int depth(JavaType.Method method) {
                      int depth = 0;
                      Optional<JavaType.Method> overridden = TypeUtils.findOverriddenMethod(method);
                      while (overridden.isPresent()) {
                          depth++;
                          overridden = /*~~(This loop climbs to one overridden method at a time. If it needs all of them, use `TypeUtils.findOverriddenMethods`, which also covers interfaces.)~~>*/TypeUtils.findOverriddenMethod(overridden.get());
                      }
                      return depth;
                  }
              }
              """
          )
        );
    }

    @Test
    void supertypeWalkThatLooksUpMethods() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.JavaType;

              class Walk {
                  boolean declaresClose(JavaType.FullyQualified type) {
                      if (type == null) {
                          return false;
                      }
                      for (JavaType.Method m : type.getMethods()) {
                          if ("close".equals(m.getName())) {
                              return true;
                          }
                      }
                      for (JavaType.FullyQualified i : type.getInterfaces()) {
                          if (declaresClose(i)) {
                              return true;
                          }
                      }
                      return declaresClose(type.getSupertype());
                  }

                  boolean annotated(JavaType.FullyQualified type) {
                      return type != null && (!type.getAnnotations().isEmpty() || annotated(type.getSupertype()));
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.JavaType;

              class Walk {
                  /*~~(This walks supertypes to look up methods. If it collects the methods that a method overrides, use `TypeUtils.findOverriddenMethods` instead.)~~>*/boolean declaresClose(JavaType.FullyQualified type) {
                      if (type == null) {
                          return false;
                      }
                      for (JavaType.Method m : type.getMethods()) {
                          if ("close".equals(m.getName())) {
                              return true;
                          }
                      }
                      for (JavaType.FullyQualified i : type.getInterfaces()) {
                          if (declaresClose(i)) {
                              return true;
                          }
                      }
                      return declaresClose(type.getSupertype());
                  }

                  boolean annotated(JavaType.FullyQualified type) {
                      return type != null && (!type.getAnnotations().isEmpty() || annotated(type.getSupertype()));
                  }
              }
              """
          )
        );
    }

    @Test
    void unprovableRenameThenRetype() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;
              import org.openrewrite.java.tree.JavaType;

              class Rename {
                  J.MethodInvocation rename(J.MethodInvocation m, JavaType.Method type) {
                      return m.withName(m.getName().withSimpleName("getFirst").withType(type)).withMethodType(type);
                  }

                  J.MethodInvocation provable(J.MethodInvocation m) {
                      JavaType.Method type = m.getMethodType().withName("getFirst");
                      return m.withName(m.getName().withSimpleName("getFirst").withType(type)).withMethodType(type);
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;
              import org.openrewrite.java.tree.JavaType;

              class Rename {
                  J.MethodInvocation rename(J.MethodInvocation m, JavaType.Method type) {
                      return /*~~(`withName` already updates the method type. Drop `withMethodType` if its argument is the renamed method type and never `null`.)~~>*/m.withName(m.getName().withSimpleName("getFirst").withType(type)).withMethodType(type);
                  }

                  J.MethodInvocation provable(J.MethodInvocation m) {
                      JavaType.Method type = m.getMethodType().withName("getFirst");
                      return m.withName(m.getName().withSimpleName("getFirst").withType(type)).withMethodType(type);
                  }
              }
              """
          )
        );
    }

    @Test
    void retypeThenStaleRename() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;

              class Rename {
                  J.MethodInvocation rename(J.MethodInvocation mi) {
                      return mi.withMethodType(mi.getMethodType().withName("hasSameSizeAs"))
                              .withName(mi.getName().withSimpleName("hasSameSizeAs"));
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;

              class Rename {
                  J.MethodInvocation rename(J.MethodInvocation mi) {
                      return /*~~(The name still carries the old method type, so `withName` undoes `withMethodType`. Call `withMethodType` last, or give the name the new type.)~~>*/mi.withMethodType(mi.getMethodType().withName("hasSameSizeAs"))
                              .withName(mi.getName().withSimpleName("hasSameSizeAs"));
                  }
              }
              """
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void provableFieldOwnerCheckIsLeftToTheFix() {
            rewriteRun(
              java(
                """
                  import org.openrewrite.java.tree.J;
                  import org.openrewrite.java.tree.TypeUtils;

                  class Check {
                      boolean isTimeUnit(J.FieldAccess fa) {
                          return TypeUtils.isOfClassType(fa.getName().getFieldType().getOwner(), "java.util.concurrent.TimeUnit");
                      }
                  }
                  """
              )
            );
        }

        @Test
        void findOverriddenMethodInALoopThatDoesNotClimb() {
            rewriteRun(
              java(
                """
                  import org.openrewrite.java.tree.J;
                  import org.openrewrite.java.tree.TypeUtils;

                  import java.util.List;

                  class Overrides {
                      int count(List<J.MethodDeclaration> methods) {
                          int count = 0;
                          for (J.MethodDeclaration method : methods) {
                              if (TypeUtils.findOverriddenMethod(method.getMethodType()).isPresent()) {
                                  count++;
                              }
                          }
                          return count;
                      }
                  }
                  """
              )
            );
        }

        @Test
        void supertypeAndMethodsWithoutAWalk() {
            rewriteRun(
              java(
                """
                  import org.openrewrite.java.tree.JavaType;

                  class NoWalk {
                      boolean check(JavaType.FullyQualified type) {
                          return type.getSupertype() != null && !type.getMethods().isEmpty();
                      }
                  }
                  """
              )
            );
        }
    }
}
