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
import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.*;
import org.openrewrite.marker.Markers;

import static org.openrewrite.Tree.randomId;

public class UseBuildscriptMavenRepositories extends Recipe {

    private static final MethodMatcher GET_MAVEN_PLUGIN_REPOSITORIES = new MethodMatcher("org.openrewrite.gradle.marker.GradleProject getMavenPluginRepositories()");
    private static final MethodMatcher GET_BUILDSCRIPT = new MethodMatcher("org.openrewrite.gradle.marker.GradleProject getBuildscript()");
    private static final MethodMatcher GET_MAVEN_REPOSITORIES = new MethodMatcher("org.openrewrite.gradle.marker.GradleBuildscript getMavenRepositories()");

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
                if (!GET_MAVEN_PLUGIN_REPOSITORIES.matches(mi)) {
                    return mi;
                }
                JavaType.Method getBuildscript = method(mi.getMethodType().getDeclaringType(), GET_BUILDSCRIPT);
                JavaType.Method getMavenRepositories = getBuildscript == null ? null :
                        method(TypeUtils.asFullyQualified(getBuildscript.getReturnType()), GET_MAVEN_REPOSITORIES);
                if (getMavenRepositories == null) {
                    return mi;
                }
                J.MethodInvocation buildscript = mi
                        .withId(randomId())
                        .withPrefix(Space.EMPTY)
                        .withMarkers(Markers.EMPTY)
                        .withName(mi.getName().withId(randomId()).withSimpleName("getBuildscript").withType(getBuildscript))
                        .withMethodType(getBuildscript);
                return mi.getPadding().withSelect(JRightPadded.build(buildscript))
                        .withName(mi.getName().withSimpleName("getMavenRepositories").withType(getMavenRepositories))
                        .withMethodType(getMavenRepositories);
            }
        });
    }

    private static JavaType.@Nullable Method method(JavaType.@Nullable FullyQualified type, MethodMatcher matcher) {
        if (type != null) {
            for (JavaType.Method method : type.getMethods()) {
                if (matcher.matches(method)) {
                    return method;
                }
            }
        }
        return null;
    }
}
