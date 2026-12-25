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

import lombok.Getter;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.AnnotationMatcher;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.service.AnnotationService;
import org.openrewrite.java.tree.J;

import java.util.Comparator;

import static java.util.stream.Collectors.toList;

public class ReorderTestMethods extends Recipe {
    private static final String DOCUMENT_EXAMPLE_ANNOTATION_FQN = "org.openrewrite.DocumentExample";
    private static final AnnotationMatcher DOCUMENT_EXAMPLE_ANNOTATION_MATCHER =
            new AnnotationMatcher("@" + DOCUMENT_EXAMPLE_ANNOTATION_FQN);
    private static final AnnotationMatcher BEFORE_ANNOTATION_MATCHER = new AnnotationMatcher("@org.junit.jupiter.api.Before*");
    private static final AnnotationMatcher AFTER_ANNOTATION_MATCHER = new AnnotationMatcher("@org.junit.jupiter.api.After*");
    private static final AnnotationMatcher OVERRIDE_ANNOTATION_MATCHER = new AnnotationMatcher("@java.lang.Override");

    @Getter
    final String displayName = "Show `@DocumentExample`s first";

    @Getter
    final String description = "Reorders `RewriteTest` methods to place `defaults` and other overridden methods first, followed by any `@DocumentExample`s.";

    private static final Comparator<J.MethodDeclaration> methodDeclarationComparator = Comparator
            .<J.MethodDeclaration, Boolean>comparing(md -> md.getLeadingAnnotations().stream().anyMatch(BEFORE_ANNOTATION_MATCHER::matches))
            .thenComparing(md -> md.getLeadingAnnotations().stream().anyMatch(AFTER_ANNOTATION_MATCHER::matches))
            .thenComparing(md -> "defaults".equals(md.getSimpleName()) || md.getLeadingAnnotations().stream().anyMatch(OVERRIDE_ANNOTATION_MATCHER::matches))
            .thenComparing(md -> md.getLeadingAnnotations().stream().anyMatch(DOCUMENT_EXAMPLE_ANNOTATION_MATCHER::matches))
            .reversed();

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(new UsesType<>(DOCUMENT_EXAMPLE_ANNOTATION_FQN, false), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                J.ClassDeclaration cd = super.visitClassDeclaration(classDecl, ctx);
                if (!declaresDocumentExample(cd)) {
                    return cd;
                }

                return cd.withBody(cd.getBody().withStatements(
                        cd.getBody().getStatements().stream().sorted((left, right) ->
                                // Do not change order of helper methods, as those are often at top/bottom.
                                // This also locks into place methods before and after helper methods.
                                left instanceof J.MethodDeclaration && right instanceof J.MethodDeclaration ?
                                        isHelperMethod((J.MethodDeclaration) left) || isHelperMethod((J.MethodDeclaration) right) ?
                                                0 : methodDeclarationComparator.compare((J.MethodDeclaration) left, (J.MethodDeclaration) right) : 0).collect(toList())));
            }

            boolean declaresDocumentExample(J.ClassDeclaration cd) {
                AnnotationService annotationService = service(AnnotationService.class);
                return cd.getBody().getStatements().stream().anyMatch(s -> s instanceof J.MethodDeclaration &&
                        annotationService.isAnnotatedWith(s, DOCUMENT_EXAMPLE_ANNOTATION_FQN));
            }

            boolean isHelperMethod(J.MethodDeclaration md) {
                return md.hasModifier(J.Modifier.Type.Static) || md.hasModifier(J.Modifier.Type.Private);
            }
        });
    }
}
