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

class UseAnnotationServiceForAllAnnotationsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseAnnotationServiceForAllAnnotations())
          .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void visitedClassDeclaration() {
        rewriteRun(
          java(
            """
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.java.JavaIsoVisitor;
              import org.openrewrite.java.tree.J;

              class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                  @Override
                  public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                      if (classDecl.getAllAnnotations().isEmpty()) {
                          return classDecl;
                      }
                      return super.visitClassDeclaration(classDecl, ctx);
                  }
              }
              """,
            """
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.java.JavaIsoVisitor;
              import org.openrewrite.java.service.AnnotationService;
              import org.openrewrite.java.tree.J;

              class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                  @Override
                  public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                      if (service(AnnotationService.class).getAllAnnotations(getCursor()).isEmpty()) {
                          return classDecl;
                      }
                      return super.visitClassDeclaration(classDecl, ctx);
                  }
              }
              """
          )
        );
    }

    @Test
    void otherMethodDeclaration() {
        rewriteRun(
          java(
            """
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.java.JavaIsoVisitor;
              import org.openrewrite.java.tree.J;
              import org.openrewrite.java.tree.Statement;

              class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                  int count;

                  @Override
                  public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                      for (Statement statement : classDecl.getBody().getStatements()) {
                          if (statement instanceof J.MethodDeclaration) {
                              count += ((J.MethodDeclaration) statement).getAllAnnotations().size();
                          }
                      }
                      return classDecl;
                  }
              }
              """,
            """
              import org.openrewrite.Cursor;
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.java.JavaIsoVisitor;
              import org.openrewrite.java.service.AnnotationService;
              import org.openrewrite.java.tree.J;
              import org.openrewrite.java.tree.Statement;

              class CountAnnotations extends JavaIsoVisitor<ExecutionContext> {
                  int count;

                  @Override
                  public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                      for (Statement statement : classDecl.getBody().getStatements()) {
                          if (statement instanceof J.MethodDeclaration) {
                              count += service(AnnotationService.class).getAllAnnotations(new Cursor(getCursor(), (J.MethodDeclaration) statement)).size();
                          }
                      }
                      return classDecl;
                  }
              }
              """
          )
        );
    }

    @Nested
    class NoChange {

        @Test
        void outsideVisitor() {
            rewriteRun(
              java(
                """
                  import org.openrewrite.java.tree.J;

                  class Annotations {
                      static boolean any(J.MethodDeclaration method) {
                          return !method.getAllAnnotations().isEmpty();
                      }
                  }
                  """
              )
            );
        }
    }
}
