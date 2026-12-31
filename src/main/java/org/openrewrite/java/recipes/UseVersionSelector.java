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

import lombok.EqualsAndHashCode;
import lombok.Value;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;

import java.util.List;

@Value
@EqualsAndHashCode(callSuper = false)
public class UseVersionSelector extends Recipe {

    private static final String MAVEN_DEPENDENCY = "org.openrewrite.maven.trait.MavenDependency";
    private static final String VERSION_SELECTOR = "org.openrewrite.maven.VersionSelector";
    private static final String MAVEN_POM_DOWNLOADER = "org.openrewrite.maven.internal.MavenPomDownloader";
    private static final String GROUP_ARTIFACT_VERSION = "org.openrewrite.maven.tree.GroupArtifactVersion";

    private static final MethodMatcher FIND_NEWER_VERSION = new MethodMatcher(MAVEN_DEPENDENCY + " findNewerVersion(..)");

    String displayName = "Find newer Maven versions with `VersionSelector`";

    String description = "Replace the deprecated `MavenDependency.findNewerVersion(..)` with `VersionSelector.upgrade(..)`.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesMethod<>(FIND_NEWER_VERSION), new JavaVisitor<ExecutionContext>() {
            @Override
            public J visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation mi = (J.MethodInvocation) super.visitMethodInvocation(method, ctx);
                if (!FIND_NEWER_VERSION.matches(mi)) {
                    return mi;
                }
                maybeRemoveImport(MAVEN_DEPENDENCY);
                maybeRemoveImport(MAVEN_DEPENDENCY + ".findNewerVersion");
                maybeAddImport(VERSION_SELECTOR);
                maybeAddImport(MAVEN_POM_DOWNLOADER);
                maybeAddImport(GROUP_ARTIFACT_VERSION);

                List<Expression> args = mi.getArguments();
                Expression model = args.get(3);
                Expression metadataFailures = args.get(4);
                Expression versionComparator = args.get(5);
                Expression executionContext = args.get(6);
                return JavaTemplate.builder(
                                "new VersionSelector(#{any(org.openrewrite.semver.VersionComparator)}, null, false, false, #{any(org.openrewrite.maven.table.MavenMetadataFailures)})" +
                                ".upgrade(new GroupArtifactVersion(#{any(String)}, #{any(String)}, #{any(String)}), " +
                                "MavenPomDownloader.of(#{model:any(org.openrewrite.maven.tree.MavenResolutionResult)}, #{ctx:any(org.openrewrite.ExecutionContext)}), " +
                                "#{model}.getPom().getRepositories(), #{ctx})")
                        .imports(VERSION_SELECTOR, MAVEN_POM_DOWNLOADER, GROUP_ARTIFACT_VERSION)
                        .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "rewrite-core-8", "rewrite-maven-8"))
                        .build()
                        .apply(getCursor(), mi.getCoordinates().replace(),
                                versionComparator, metadataFailures,
                                args.get(0), args.get(1), args.get(2),
                                model, executionContext);
            }
        });
    }
}
