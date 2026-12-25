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

class UseBuildscriptMavenRepositoriesTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseBuildscriptMavenRepositories())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void pluginRepositories() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.gradle.marker.GradleProject;
                                import org.openrewrite.maven.tree.MavenRepository;

                                import java.util.List;

                                class Repositories {
                                    List<MavenRepository> pluginRepositories(GradleProject gradleProject) {
                                        return gradleProject.getMavenPluginRepositories();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.gradle.marker.GradleProject;
                                import org.openrewrite.maven.tree.MavenRepository;

                                import java.util.List;

                                class Repositories {
                                    List<MavenRepository> pluginRepositories(GradleProject gradleProject) {
                                        return gradleProject.getBuildscript().getMavenRepositories();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void chainedSelect() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.gradle.marker.GradleProject;
                                import org.openrewrite.maven.tree.MavenRepository;

                                import java.util.ArrayList;
                                import java.util.List;
                                import java.util.Optional;

                                class Repositories {
                                    List<MavenRepository> allRepositories(Optional<GradleProject> gradleProject) {
                                        List<MavenRepository> repositories = new ArrayList<>(gradleProject.get().getMavenRepositories());
                                        repositories.addAll(gradleProject.get()
                                                .getMavenPluginRepositories());
                                        return repositories;
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.gradle.marker.GradleProject;
                                import org.openrewrite.maven.tree.MavenRepository;

                                import java.util.ArrayList;
                                import java.util.List;
                                import java.util.Optional;

                                class Repositories {
                                    List<MavenRepository> allRepositories(Optional<GradleProject> gradleProject) {
                                        List<MavenRepository> repositories = new ArrayList<>(gradleProject.get().getMavenRepositories());
                                        repositories.addAll(gradleProject.get().getBuildscript().getMavenRepositories());
                                        return repositories;
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void projectRepositories() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.gradle.marker.GradleProject;
                                    import org.openrewrite.maven.tree.MavenRepository;

                                    import java.util.List;

                                    class Repositories {
                                        List<MavenRepository> repositories(GradleProject gradleProject) {
                                            return gradleProject.getMavenRepositories();
                                        }
                                    }
                                    """
                    )
            );
        }
    }
}
