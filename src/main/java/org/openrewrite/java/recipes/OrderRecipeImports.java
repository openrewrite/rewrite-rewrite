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
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.java.OrderImports;
import org.openrewrite.java.RemoveUnusedImports;
import org.openrewrite.java.style.ImportLayoutStyle;
import org.openrewrite.java.style.IntelliJ;
import org.openrewrite.java.tree.J;
import org.openrewrite.style.NamedStyles;
import org.openrewrite.style.Style;

import static java.util.Collections.emptySet;
import static java.util.Collections.singletonList;

@EqualsAndHashCode(callSuper = false)
@Value
public class OrderRecipeImports extends Recipe {

    private static final int FOLD_FROM = 5;

    String displayName = "Order imports and remove unused ones, keeping wildcards";

    String description = "Orders imports by the layout the source file already uses, and removes unused ones. " +
            "Five or more imports from one package or type, static or not, become a wildcard import, " +
            "unless the style of the source file asks for more. " +
            "Wildcard imports that are in use stay, however few names they cover.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        TreeVisitor<?, ExecutionContext> removeUnusedImports = new RemoveUnusedImports().getVisitor();
        TreeVisitor<?, ExecutionContext> orderImports = new OrderImports(null, null).getVisitor();
        return new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
                if (!(tree instanceof J.CompilationUnit)) {
                    return tree;
                }
                J.CompilationUnit cu = (J.CompilationUnit) tree;
                ImportLayoutStyle style = Style.from(ImportLayoutStyle.class, cu, IntelliJ::importLayout);
                // `RemoveUnusedImports` expands a wildcard that covers fewer names than these counts
                cu = visitWithCounts(removeUnusedImports, cu, 0, 0, ctx);
                // Last, so that unused imports do not count towards a wildcard
                return visitWithCounts(orderImports, cu,
                        Math.max(FOLD_FROM, style.getClassCountToUseStarImport()),
                        Math.max(FOLD_FROM, style.getNameCountToUseStarImport()), ctx);
            }
        };
    }

    private static J.CompilationUnit visitWithCounts(TreeVisitor<?, ExecutionContext> visitor, J.CompilationUnit cu,
                                                     int classCount, int nameCount, ExecutionContext ctx) {
        J.CompilationUnit styled = cu.withMarkers(cu.getMarkers().add(new NamedStyles(Tree.randomId(),
                OrderRecipeImports.class.getName(), "Recipe imports", null, emptySet(),
                singletonList(new ImportLayoutStyle(classCount, nameCount, null, null)))));
        J.CompilationUnit after = (J.CompilationUnit) visitor.visitNonNull(styled, ctx);
        return after == styled ? cu : after.withMarkers(cu.getMarkers());
    }
}
