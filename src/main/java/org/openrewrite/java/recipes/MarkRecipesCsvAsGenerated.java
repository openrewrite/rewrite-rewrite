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

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.Value;
import org.jspecify.annotations.Nullable;
import org.openrewrite.*;
import org.openrewrite.internal.StringUtils;
import org.openrewrite.text.PlainText;
import org.openrewrite.text.PlainTextVisitor;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Collection;
import java.util.regex.Pattern;

import static java.util.Collections.emptyList;
import static java.util.Collections.singletonList;

@EqualsAndHashCode(callSuper = false)
@Value
public class MarkRecipesCsvAsGenerated extends ScanningRecipe<MarkRecipesCsvAsGenerated.Accumulator> {

    private static final Path GITATTRIBUTES_PATH = Paths.get(".gitattributes");
    private static final Path RECIPES_CSV_PATH = Paths.get("META-INF", "rewrite", "recipes.csv");

    private static final String RECIPES_CSV_ENTRY = "**/META-INF/rewrite/recipes.csv linguist-generated";

    // Any pattern ending in `recipes.csv` that sets, rather than unsets, `linguist-generated`
    private static final Pattern EXISTING_ENTRY = Pattern.compile(
            "^[ \\t]*\\S*recipes\\.csv[ \\t](?:[^\\n]*[ \\t])?linguist-generated(?:=true)?(?=\\s|$)",
            Pattern.MULTILINE
    );

    String displayName = "Mark `recipes.csv` as generated in `.gitattributes`";

    String description = "Marks `**/META-INF/rewrite/recipes.csv` as `linguist-generated` in `.gitattributes`, so GitHub " +
            "collapses changes to the generated recipe listing in pull request diffs and excludes it from language " +
            "statistics. Only acts when the repository contains a `recipes.csv`, creating `.gitattributes` if it " +
            "does not exist yet.";

    @Data
    public static class Accumulator {
        boolean recipesCsvExists;
        boolean gitattributesExists;
    }

    @Override
    public Accumulator getInitialValue(ExecutionContext ctx) {
        return new Accumulator();
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Accumulator acc) {
        return new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
                if (tree instanceof SourceFile) {
                    Path path = ((SourceFile) tree).getSourcePath();
                    if (GITATTRIBUTES_PATH.equals(path)) {
                        acc.gitattributesExists = true;
                    } else if (path.endsWith(RECIPES_CSV_PATH)) {
                        acc.recipesCsvExists = true;
                    }
                }
                return tree;
            }
        };
    }

    @Override
    public Collection<? extends SourceFile> generate(Accumulator acc, ExecutionContext ctx) {
        if (!acc.recipesCsvExists || acc.gitattributesExists) {
            return emptyList();
        }
        return singletonList(PlainText.builder()
                .sourcePath(GITATTRIBUTES_PATH)
                .text(RECIPES_CSV_ENTRY + "\n")
                .build());
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(Accumulator acc) {
        if (!acc.recipesCsvExists) {
            return TreeVisitor.noop();
        }
        return new PlainTextVisitor<ExecutionContext>() {
            @Override
            public PlainText visitText(PlainText text, ExecutionContext ctx) {
                if (GITATTRIBUTES_PATH.equals(text.getSourcePath())) {
                    return text.withText(addEntry(text.getText()));
                }
                return text;
            }
        };
    }

    private static String addEntry(String content) {
        if (EXISTING_ENTRY.matcher(content).find()) {
            return content;
        }
        if (StringUtils.isBlank(content)) {
            return RECIPES_CSV_ENTRY + "\n";
        }
        String newline = content.contains("\r\n") ? "\r\n" : "\n";
        return content.endsWith("\n") ?
                content + newline + RECIPES_CSV_ENTRY + newline :
                content + newline + newline + RECIPES_CSV_ENTRY;
    }
}
