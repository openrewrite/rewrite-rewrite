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
package org.openrewrite.java.recipes.migrate;

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.Recipe;
import org.openrewrite.config.Environment;
import org.openrewrite.java.InlineMethodCalls;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.java;

class InlineMethodsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipeFromResources("org.openrewrite.recipes.rewrite.InlineMethods")
          .parser(JavaParser.fromJavaVersion()
            .classpath("rewrite-core", "rewrite-maven")
            // Releases after 2.101.0 no longer have the two-argument constructor
            .dependsOn(
              """
                package org.openrewrite.staticanalysis;

                import org.openrewrite.Recipe;

                public class RemoveUnusedLocalVariables extends Recipe {
                    public RemoveUnusedLocalVariables(String[] ignoreVariablesNamed, String withType, Boolean withSideEffects) {
                    }

                    @Deprecated
                    public RemoveUnusedLocalVariables(String[] ignoreVariablesNamed, Boolean withSideEffects) {
                        this(ignoreVariablesNamed, null, withSideEffects);
                    }

                    @Override
                    public String getDisplayName() {
                        return "";
                    }

                    @Override
                    public String getDescription() {
                        return "";
                    }
                }
                """
            ));
    }

    @DocumentExample
    @Test
    void staticAnalysisRemoveUnusedLocalVariables() {
        rewriteRun(
          java(
            """
              import org.openrewrite.staticanalysis.RemoveUnusedLocalVariables;

              class Test {
                  void test() {
                      RemoveUnusedLocalVariables recipe = new RemoveUnusedLocalVariables(new String[]{"foo"}, true);
                  }
              }
              """,
            """
              import org.openrewrite.staticanalysis.RemoveUnusedLocalVariables;

              class Test {
                  void test() {
                      RemoveUnusedLocalVariables recipe = new RemoveUnusedLocalVariables(new String[]{"foo"}, null, true);
                  }
              }
              """
          )
        );
    }

    @Test
    void keepsImportOfConstructedClass() {
        rewriteRun(
          java(
            """
              import org.openrewrite.Recipe;
              import org.openrewrite.staticanalysis.RemoveUnusedLocalVariables;

              class Test {
                  Recipe recipe() {
                      return new RemoveUnusedLocalVariables(new String[]{"foo"}, true);
                  }
              }
              """,
            """
              import org.openrewrite.Recipe;
              import org.openrewrite.staticanalysis.RemoveUnusedLocalVariables;

              class Test {
                  Recipe recipe() {
                      return new RemoveUnusedLocalVariables(new String[]{"foo"}, null, true);
                  }
              }
              """
          )
        );
    }

    @Test
    void addsImportsTheReplacementNeeds() {
        rewriteRun(
          java(
            """
              import org.openrewrite.maven.MavenSettings;
              import org.openrewrite.maven.cache.MavenArtifactCache;
              import org.openrewrite.maven.utilities.MavenArtifactDownloader;

              class Test {
                  MavenArtifactDownloader downloader(MavenArtifactCache cache, MavenSettings settings) {
                      return new MavenArtifactDownloader(cache, settings, Throwable::printStackTrace);
                  }
              }
              """,
            """
              import org.openrewrite.InMemoryExecutionContext;
              import org.openrewrite.ipc.http.HttpUrlConnectionSender;
              import org.openrewrite.maven.MavenSettings;
              import org.openrewrite.maven.cache.MavenArtifactCache;
              import org.openrewrite.maven.utilities.MavenArtifactDownloader;

              class Test {
                  MavenArtifactDownloader downloader(MavenArtifactCache cache, MavenSettings settings) {
                      return new MavenArtifactDownloader(cache, settings, new HttpUrlConnectionSender(), Throwable::printStackTrace, new InMemoryExecutionContext());
                  }
              }
              """
          )
        );
    }

    @Test
    void addsStaticImportOfGitProvenanceMethod() {
        rewriteRun(
          // Releases after 8.128.0 no longer have the one-argument method
          spec -> spec.parser(JavaParser.fromJavaVersion().dependsOn(
            """
              package org.openrewrite.marker.ci;

              public interface BuildEnvironment {
              }
              """,
            """
              package org.openrewrite.marker;

              import org.openrewrite.marker.ci.BuildEnvironment;

              import java.nio.file.Path;

              public class GitProvenance {
                  @Deprecated
                  public static GitProvenance fromProjectDirectory(Path projectDir) {
                      return fromProjectDirectory(projectDir, null);
                  }

                  public static GitProvenance fromProjectDirectory(Path projectDir, BuildEnvironment environment) {
                      return null;
                  }
              }
              """
          )),
          java(
            """
              import org.openrewrite.marker.GitProvenance;

              import java.nio.file.Path;

              class Test {
                  GitProvenance test(Path dir) {
                      return GitProvenance.fromProjectDirectory(dir);
                  }
              }
              """,
            """
              import org.openrewrite.marker.GitProvenance;

              import java.nio.file.Path;

              import static org.openrewrite.marker.GitProvenance.fromProjectDirectory;

              class Test {
                  GitProvenance test(Path dir) {
                      return fromProjectDirectory(dir, null);
                  }
              }
              """
          )
        );
    }

    @Test
    void addsStaticImportOfScopeMethod() {
        rewriteRun(
          // Releases after 8.128.0 no longer have `asGradleConfigurationName`
          spec -> spec.parser(JavaParser.fromJavaVersion().dependsOn(
            """
              package org.openrewrite.maven.tree;

              public enum Scope {
                  Compile;

                  @Deprecated
                  public static String asGradleConfigurationName(Scope scope) {
                      return asConsumableGradleConfigurationName(scope);
                  }

                  public static String asConsumableGradleConfigurationName(Scope scope) {
                      return "";
                  }
              }
              """
          )),
          java(
            """
              import org.openrewrite.maven.tree.Scope;

              class Test {
                  String test(Scope scope) {
                      return Scope.asGradleConfigurationName(scope);
                  }
              }
              """,
            """
              import org.openrewrite.maven.tree.Scope;

              import static org.openrewrite.maven.tree.Scope.asConsumableGradleConfigurationName;

              class Test {
                  String test(Scope scope) {
                      return asConsumableGradleConfigurationName(scope);
                  }
              }
              """
          )
        );
    }

    @Test
    void addsImportsOfTaintTypes() {
        rewriteRun(
          spec -> spec.parser(JavaParser.fromJavaVersion()
            .classpath("rewrite-core")
            .dependsOn(
              """
                package org.openrewrite.analysis.java.taint;

                public interface TaintType {
                }
                """,
              """
                package org.openrewrite.analysis.java.taint;

                public enum StandardTaintType implements TaintType {
                    UNTRUSTED
                }
                """,
              """
                package org.openrewrite.analysis.java.taint;

                import org.openrewrite.Tree;

                import java.util.Set;

                public class TaintedValue {
                    public TaintedValue(String variableName, Tree variableTree, Tree taintSource, Set<TaintType> taintTypes) {
                    }

                    @Deprecated
                    public TaintedValue(String variableName, Tree variableTree, Tree taintSource) {
                    }
                }
                """
            )),
          java(
            """
              import org.openrewrite.Tree;
              import org.openrewrite.analysis.java.taint.TaintedValue;

              class Test {
                  TaintedValue test(Tree variable, Tree source) {
                      return new TaintedValue("name", variable, source);
                  }
              }
              """,
            """
              import org.openrewrite.Tree;
              import org.openrewrite.analysis.java.taint.StandardTaintType;
              import org.openrewrite.analysis.java.taint.TaintedValue;

              import static java.util.Collections.singleton;

              class Test {
                  TaintedValue test(Tree variable, Tree source) {
                      return new TaintedValue("name", variable, source, singleton(StandardTaintType.UNTRUSTED));
                  }
              }
              """
          )
        );
    }

    @Test
    void everyMethodPatternIsValid() {
        Recipe inlineMethods = Environment.builder().scanRuntimeClasspath().build()
          .activateRecipes("org.openrewrite.recipes.rewrite.InlineMethods");
        assertThat(flatten(inlineMethods).filter(InlineMethodCalls.class::isInstance).map(InlineMethodCalls.class::cast))
          .isNotEmpty()
          .allSatisfy(step -> assertThat(MethodMatcher.validate(step.getMethodPattern()).isValid())
            .as(step.getMethodPattern())
            .isTrue());
    }

    private static Stream<Recipe> flatten(Recipe recipe) {
        return Stream.concat(Stream.of(recipe), recipe.getRecipeList().stream().flatMap(InlineMethodsTest::flatten));
    }
}
