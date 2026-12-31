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

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class UseVersionSelectorTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseVersionSelector())
          .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void findNewerVersion() {
        rewriteRun(
          java(
            """
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.maven.MavenDownloadingException;
              import org.openrewrite.maven.table.MavenMetadataFailures;
              import org.openrewrite.maven.trait.MavenDependency;
              import org.openrewrite.maven.tree.MavenResolutionResult;
              import org.openrewrite.semver.VersionComparator;

              class Versions {
                  String newer(MavenResolutionResult mrr, MavenMetadataFailures failures, VersionComparator comparator, ExecutionContext ctx) throws MavenDownloadingException {
                      return MavenDependency.findNewerVersion("io.micrometer", "micrometer-core", "1.15.0", mrr, failures, comparator, ctx);
                  }
              }
              """,
            """
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.maven.MavenDownloadingException;
              import org.openrewrite.maven.VersionSelector;
              import org.openrewrite.maven.internal.MavenPomDownloader;
              import org.openrewrite.maven.table.MavenMetadataFailures;
              import org.openrewrite.maven.tree.GroupArtifactVersion;
              import org.openrewrite.maven.tree.MavenResolutionResult;
              import org.openrewrite.semver.VersionComparator;

              class Versions {
                  String newer(MavenResolutionResult mrr, MavenMetadataFailures failures, VersionComparator comparator, ExecutionContext ctx) throws MavenDownloadingException {
                      return new VersionSelector(comparator, null, false, false, failures).upgrade(new GroupArtifactVersion("io.micrometer", "micrometer-core", "1.15.0"), MavenPomDownloader.of(mrr, ctx), mrr.getPom().getRepositories(), ctx);
                  }
              }
              """
          )
        );
    }

    @Test
    void staticImport() {
        rewriteRun(
          java(
            """
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.maven.MavenDownloadingException;
              import org.openrewrite.maven.table.MavenMetadataFailures;
              import org.openrewrite.maven.tree.MavenResolutionResult;
              import org.openrewrite.semver.VersionComparator;

              import static org.openrewrite.maven.trait.MavenDependency.findNewerVersion;

              class Versions {
                  String newer(MavenResolutionResult mrr, MavenMetadataFailures failures, VersionComparator comparator, ExecutionContext ctx) throws MavenDownloadingException {
                      return findNewerVersion("io.micrometer", "micrometer-core", "1.15.0", mrr, failures, comparator, ctx);
                  }
              }
              """,
            """
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.maven.MavenDownloadingException;
              import org.openrewrite.maven.VersionSelector;
              import org.openrewrite.maven.internal.MavenPomDownloader;
              import org.openrewrite.maven.table.MavenMetadataFailures;
              import org.openrewrite.maven.tree.GroupArtifactVersion;
              import org.openrewrite.maven.tree.MavenResolutionResult;
              import org.openrewrite.semver.VersionComparator;

              class Versions {
                  String newer(MavenResolutionResult mrr, MavenMetadataFailures failures, VersionComparator comparator, ExecutionContext ctx) throws MavenDownloadingException {
                      return new VersionSelector(comparator, null, false, false, failures).upgrade(new GroupArtifactVersion("io.micrometer", "micrometer-core", "1.15.0"), MavenPomDownloader.of(mrr, ctx), mrr.getPom().getRepositories(), ctx);
                  }
              }
              """
          )
        );
    }

    @Test
    void insideAnonymousMavenVisitor() {
        rewriteRun(
          java(
            """
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.TreeVisitor;
              import org.openrewrite.maven.MavenDownloadingException;
              import org.openrewrite.maven.MavenIsoVisitor;
              import org.openrewrite.maven.table.MavenMetadataFailures;
              import org.openrewrite.maven.trait.MavenDependency;
              import org.openrewrite.maven.tree.*;
              import org.openrewrite.semver.VersionComparator;
              import org.openrewrite.xml.tree.Xml;

              class Versions {
                  TreeVisitor<?, ExecutionContext> visitor(ResolvedDependency dep, MavenMetadataFailures failures, VersionComparator comparator) {
                      return new MavenIsoVisitor<>() {
                          @Override
                          public Xml.Document visitDocument(Xml.Document document, ExecutionContext ctx) {
                              String newer;
                              try {
                                  newer = MavenDependency.findNewerVersion(dep.getGroupId(), dep.getArtifactId(),
                                          dep.getVersion(), getResolutionResult(), failures, comparator, ctx);
                              } catch (MavenDownloadingException e) {
                                  newer = null;
                              }
                              return newer == null ? document : super.visitDocument(document, ctx);
                          }
                      };
                  }
              }
              """,
            """
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.TreeVisitor;
              import org.openrewrite.maven.MavenDownloadingException;
              import org.openrewrite.maven.MavenIsoVisitor;
              import org.openrewrite.maven.VersionSelector;
              import org.openrewrite.maven.internal.MavenPomDownloader;
              import org.openrewrite.maven.table.MavenMetadataFailures;
              import org.openrewrite.maven.tree.*;
              import org.openrewrite.semver.VersionComparator;
              import org.openrewrite.xml.tree.Xml;

              class Versions {
                  TreeVisitor<?, ExecutionContext> visitor(ResolvedDependency dep, MavenMetadataFailures failures, VersionComparator comparator) {
                      return new MavenIsoVisitor<>() {
                          @Override
                          public Xml.Document visitDocument(Xml.Document document, ExecutionContext ctx) {
                              String newer;
                              try {
                                  newer = new VersionSelector(comparator, null, false, false, failures).upgrade(new GroupArtifactVersion(dep.getGroupId(), dep.getArtifactId(), dep.getVersion()), MavenPomDownloader.of(getResolutionResult(), ctx), getResolutionResult().getPom().getRepositories(), ctx);
                              } catch (MavenDownloadingException e) {
                                  newer = null;
                              }
                              return newer == null ? document : super.visitDocument(document, ctx);
                          }
                      };
                  }
              }
              """
          )
        );
    }
}
