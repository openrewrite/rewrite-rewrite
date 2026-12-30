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
import org.openrewrite.*;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.search.IsLikelyNotTest;
import org.openrewrite.java.search.IsLikelyTest;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaSourceFile;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;
import org.openrewrite.marker.SearchResult;

import java.util.HashSet;
import java.util.Set;

public class FindRecipesWithoutTestClass extends ScanningRecipe<Set<String>> {

    private static final String RECIPE = "org.openrewrite.Recipe";
    private static final String REWRITE_TEST = "org.openrewrite.test.RewriteTest";

    @Getter
    final String displayName = "Find recipes without their own test class";

    @Getter
    final String description = "Find imperative recipes `Foo` for which the repository has no `FooTest` in the same package. " +
            "Running a recipe only through the test of a composite leaves its edge cases untested, and makes it harder to tell " +
            "which recipe made a change. Recipes whose input or output only compiles in combination with other recipes are an exception.";

    @Override
    public Set<String> getInitialValue(ExecutionContext ctx) {
        return new HashSet<>();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Set<String> testClasses) {
        return Preconditions.check(
                Preconditions.and(
                        new UsesType<>(REWRITE_TEST, false),
                        new IsLikelyTest().getVisitor()
                ),
                new TreeVisitor<Tree, ExecutionContext>() {
                    @Override
                    public Tree preVisit(Tree tree, ExecutionContext ctx) {
                        stopAfterPreVisit();
                        if (tree instanceof JavaSourceFile) {
                            for (J.ClassDeclaration classDecl : ((JavaSourceFile) tree).getClasses()) {
                                if (classDecl.getType() != null && classDecl.getSimpleName().endsWith("Test")) {
                                    testClasses.add(classDecl.getType().getFullyQualifiedName());
                                }
                            }
                        }
                        return tree;
                    }
                }
        );
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(Set<String> testClasses) {
        return Preconditions.check(
                Preconditions.and(
                        new UsesType<>(RECIPE, true),
                        new IsLikelyNotTest().getVisitor()
                ),
                new JavaIsoVisitor<ExecutionContext>() {
                    @Override
                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                        JavaType.FullyQualified type = classDecl.getType();
                        if (type == null ||
                            classDecl.hasModifier(J.Modifier.Type.Abstract) ||
                            !TypeUtils.isAssignableTo(RECIPE, type) ||
                            testClasses.contains(type.getFullyQualifiedName() + "Test")) {
                            return classDecl;
                        }
                        return classDecl.withName(SearchResult.found(classDecl.getName(), String.format(
                                "Add `%sTest` to run only this recipe, unless its input or output does not compile without other recipes.",
                                classDecl.getSimpleName())));
                    }
                }
        );
    }
}
