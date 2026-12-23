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
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.J;
import org.openrewrite.staticanalysis.java.JavaFileChecker;

import static org.openrewrite.java.recipes.HelperToInstanceMethodVisitor.enclosingMethod;
import static org.openrewrite.java.recipes.HelperToInstanceMethodVisitor.isJavaVisitorInstanceMethod;

public class PrintTrimmedWithCursor extends Recipe {

    private static final MethodMatcher PRINT_TRIMMED = new MethodMatcher("org.openrewrite.java.tree.J printTrimmed()", true);

    @Getter
    final String displayName = "Pass the visitor's cursor to `printTrimmed()`";

    @Getter
    final String description = "Replace the deprecated `J.printTrimmed()` with `printTrimmed(getCursor())` inside a `JavaVisitor` written in Java, " +
            "so that the tree prints with the printer of its source file's language, such as Kotlin or Groovy, rather than always as Java. " +
            "A `private static` helper method of the visitor becomes an instance method, when only the visitor's own instance methods call it.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        // The Java template that adds `getCursor()` can not be applied to Kotlin or Groovy sources
        return Preconditions.check(
                Preconditions.and(new JavaFileChecker<>(), new UsesMethod<>(PRINT_TRIMMED)),
                new HelperToInstanceMethodVisitor() {
                    @Override
                    protected boolean needsCursor(J.MethodInvocation method) {
                        return PRINT_TRIMMED.matches(method) && method.getSelect() != null;
                    }

                    @Override
                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                        J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
                        if (!needsCursor(mi) || !isJavaVisitorInstanceMethod(enclosingMethod(getCursor()))) {
                            return mi;
                        }
                        return JavaTemplate.builder("#{any(org.openrewrite.java.tree.J)}.printTrimmed(getCursor())")
                                .contextSensitive()
                                .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "rewrite-core-8", "rewrite-java-8"))
                                .build()
                                .apply(getCursor(), mi.getCoordinates().replace(), mi.getSelect());
                    }
                });
    }
}
