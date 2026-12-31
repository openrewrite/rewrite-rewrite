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
package org.openrewrite.java.recipes;

import lombok.EqualsAndHashCode;
import lombok.Value;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.staticanalysis.java.JavaFileChecker;

import java.util.List;

import static java.util.Collections.nCopies;

@EqualsAndHashCode(callSuper = false)
@Value
public class ReplaceArraysAsListWithListOf extends Recipe {

    private static final MethodMatcher ARRAYS_AS_LIST = new MethodMatcher("java.util.Arrays asList(..)");

    String displayName = "Replace `Arrays.asList(..)` with `List.of(..)`";

    String description = "Replaces `Arrays.asList(..)` with the shorter `List.of(..)`. " +
            "Calls that pass a `null` element are left alone, since `List.of(..)` throws a `NullPointerException` for those.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(Preconditions.and(new JavaFileChecker<>(), new UsesMethod<>(ARRAYS_AS_LIST)), new JavaVisitor<ExecutionContext>() {
            @Override
            public J visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation m = (J.MethodInvocation) super.visitMethodInvocation(method, ctx);
                if (!ARRAYS_AS_LIST.matches(m) || m.getTypeParameters() != null ||
                    m.getArguments().stream().anyMatch(this::mayBeNullLiteral)) {
                    return m;
                }
                maybeRemoveImport("java.util.Arrays");
                maybeRemoveImport("java.util.Arrays.asList");
                maybeAddImport("java.util.List");
                Object[] elements = m.getArguments().stream()
                        .filter(argument -> !(argument instanceof J.Empty))
                        .toArray();
                J.MethodInvocation listOf = JavaTemplate.builder("List.of(" + String.join(", ", nCopies(elements.length, "#{any()}")) + ")")
                        .contextSensitive()
                        .imports("java.util.List")
                        .build()
                        .apply(updateCursor(m), m.getCoordinates().replace(), elements);
                return listOf.getPadding().withArguments(m.getPadding().getArguments());
            }

            private boolean mayBeNullLiteral(Expression argument) {
                Expression unwrapped = argument.unwrap();
                if (unwrapped instanceof J.TypeCast) {
                    return mayBeNullLiteral(((J.TypeCast) unwrapped).getExpression());
                }
                if (unwrapped instanceof J.Ternary) {
                    return mayBeNullLiteral(((J.Ternary) unwrapped).getTruePart()) ||
                           mayBeNullLiteral(((J.Ternary) unwrapped).getFalsePart());
                }
                if (unwrapped instanceof J.NewArray) {
                    List<Expression> initializer = ((J.NewArray) unwrapped).getInitializer();
                    return initializer == null || initializer.stream().anyMatch(this::mayBeNullLiteral);
                }
                return J.Literal.isLiteralValue(unwrapped, null);
            }
        });
    }
}
