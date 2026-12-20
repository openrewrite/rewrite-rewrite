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
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.marker.SearchResult;

public class FindParameterCountByName extends Recipe {

    private static final MethodMatcher PARAMETER_NAMES =
            new MethodMatcher("org.openrewrite.java.tree.JavaType$Method getParameterNames()");
    private static final MethodMatcher SIZE = new MethodMatcher("java.util.List size()");
    private static final MethodMatcher IS_EMPTY = new MethodMatcher("java.util.List isEmpty()");

    private static final String MESSAGE = "Count parameters with `getParameterTypes()`. A method type can record " +
            "fewer parameter names than it has parameters, as the methods a library type declares do in LSTs the " +
            "Moderne CLI builds";

    @Getter
    final String displayName = "Count method parameters by their types";

    @Getter
    final String description = "Find `JavaType.Method.getParameterNames().size()` and `.isEmpty()`. A method type " +
            "can record fewer parameter names than it has parameter types, or none, as the methods a library type " +
            "declares do in LSTs the Moderne CLI builds, while the parser used in tests always records them. Code " +
            "that counts parameters by their names then takes a method for one with no parameters, or misses an " +
            "overload, only outside of tests.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesMethod<>(PARAMETER_NAMES), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation m = super.visitMethodInvocation(method, ctx);
                Expression select = m.getSelect() == null ? null : m.getSelect().unwrap();
                if ((SIZE.matches(m) || IS_EMPTY.matches(m)) && PARAMETER_NAMES.matches(select)) {
                    return SearchResult.found(m, MESSAGE);
                }
                return m;
            }
        });
    }
}
