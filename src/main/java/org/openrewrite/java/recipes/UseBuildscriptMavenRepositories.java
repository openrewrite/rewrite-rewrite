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

import lombok.Getter;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.Space;

public class UseBuildscriptMavenRepositories extends Recipe {

    private static final MethodMatcher GET_MAVEN_PLUGIN_REPOSITORIES = new MethodMatcher("org.openrewrite.gradle.marker.GradleProject getMavenPluginRepositories()");

    @Getter
    final String displayName = "Get Gradle plugin repositories from the buildscript";

    @Getter
    final String description = "Replace the deprecated `GradleProject.getMavenPluginRepositories()` with " +
            "`GradleProject.getBuildscript().getMavenRepositories()`.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesMethod<>(GET_MAVEN_PLUGIN_REPOSITORIES), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
                if (!GET_MAVEN_PLUGIN_REPOSITORIES.matches(mi) || mi.getSelect() == null) {
                    return mi;
                }
                J.MethodInvocation replaced = JavaTemplate.builder("#{any(org.openrewrite.gradle.marker.GradleProject)}.getBuildscript().getMavenRepositories()")
                        .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "rewrite-core", "rewrite-java", "rewrite-gradle", "rewrite-maven"))
                        .build()
                        .apply(getCursor(), mi.getCoordinates().replace(), mi.getSelect());
                return replaced.withSelect(withSelectAfter((J.MethodInvocation) replaced.getSelect(), mi.getPadding().getSelect().getAfter()));
            }

            private J.MethodInvocation withSelectAfter(J.MethodInvocation getBuildscript, Space after) {
                return getBuildscript.getPadding().withSelect(getBuildscript.getPadding().getSelect().withAfter(after));
            }
        });
    }
}
