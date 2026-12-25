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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;
import org.openrewrite.test.SourceSpecs;

import static org.openrewrite.test.SourceSpecs.text;

class MarkRecipesCsvAsGeneratedTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new MarkRecipesCsvAsGenerated());
    }

    private static SourceSpecs recipesCsv(String path) {
        return text(
                "ecosystem,packageName,name\n",
                spec -> spec.path(path)
        );
    }

    private static SourceSpecs recipesCsv() {
        return recipesCsv("src/main/resources/META-INF/rewrite/recipes.csv");
    }

    @DocumentExample
    @Test
    void appendsEntryToExistingGitattributes() {
        rewriteRun(
                text(
                        """
                                /gradlew        text eol=lf
                                *.bat           text eol=crlf
                                """,
                        """
                                /gradlew        text eol=lf
                                *.bat           text eol=crlf

                                **/META-INF/rewrite/recipes.csv linguist-generated
                                """,
                        spec -> spec.path(".gitattributes")
                ),
                recipesCsv()
        );
    }

    @Test
    void createsGitattributesWhenMissing() {
        rewriteRun(
                text(
                        null,
                        """
                                **/META-INF/rewrite/recipes.csv linguist-generated
                                """,
                        spec -> spec.path(".gitattributes")
                ),
                recipesCsv()
        );
    }

    @Test
    void createsGitattributesForRecipesCsvInSubmodule() {
        rewriteRun(
                text(
                        null,
                        """
                                **/META-INF/rewrite/recipes.csv linguist-generated
                                """,
                        spec -> spec.path(".gitattributes")
                ),
                recipesCsv("rewrite-java/src/main/resources/META-INF/rewrite/recipes.csv")
        );
    }

    @Test
    void appendsEntryWithoutTrailingNewline() {
        rewriteRun(
                text(
                        "* text eol=lf",
                        "* text eol=lf\n\n**/META-INF/rewrite/recipes.csv linguist-generated",
                        spec -> spec.path(".gitattributes")
                ),
                recipesCsv()
        );
    }

    @Test
    void replacesBlankGitattributes() {
        rewriteRun(
                text(
                        "\n",
                        "**/META-INF/rewrite/recipes.csv linguist-generated\n",
                        spec -> spec.path(".gitattributes").noTrim()
                ),
                recipesCsv()
        );
    }

    @Test
    void preservesCrlfLineEndings() {
        rewriteRun(
                text(
                        "* text eol=lf\r\n",
                        "* text eol=lf\r\n\r\n**/META-INF/rewrite/recipes.csv linguist-generated\r\n",
                        spec -> spec.path(".gitattributes").noTrim()
                ),
                recipesCsv()
        );
    }

    @Test
    void appendsWhenEntryUnsetsLinguistGenerated() {
        rewriteRun(
                text(
                        """
                                **/META-INF/rewrite/recipes.csv -linguist-generated
                                """,
                        """
                                **/META-INF/rewrite/recipes.csv -linguist-generated

                                **/META-INF/rewrite/recipes.csv linguist-generated
                                """,
                        spec -> spec.path(".gitattributes")
                ),
                recipesCsv()
        );
    }

    @Test
    void appendsWhenEntrySetsLinguistGeneratedFalse() {
        rewriteRun(
                text(
                        """
                                **/META-INF/rewrite/recipes.csv linguist-generated=false
                                """,
                        """
                                **/META-INF/rewrite/recipes.csv linguist-generated=false

                                **/META-INF/rewrite/recipes.csv linguist-generated
                                """,
                        spec -> spec.path(".gitattributes")
                ),
                recipesCsv()
        );
    }

    @Nested
    class NoChange {

        @Test
        void alignedEntryAlreadyPresent() {
            rewriteRun(
                    text(
                            """
                                    * text eol=lf
                                    **/META-INF/rewrite/recipes.csv             linguist-generated
                                    .moderne/context/**                         linguist-generated
                                    """,
                            spec -> spec.path(".gitattributes")
                    ),
                    recipesCsv()
            );
        }

        @Test
        void entryWithExplicitTrueAlreadyPresent() {
            rewriteRun(
                    text(
                            """
                                    src/main/resources/META-INF/rewrite/recipes.csv linguist-generated=true
                                    """,
                            spec -> spec.path(".gitattributes")
                    ),
                    recipesCsv()
            );
        }

        @Test
        void noRecipesCsv() {
            rewriteRun(
                    text(
                            """
                                    * text eol=lf
                                    """,
                            spec -> spec.path(".gitattributes")
                    )
            );
        }

        @Test
        void otherCsvFile() {
            rewriteRun(
                    recipesCsv("src/main/resources/recipes.csv")
            );
        }
    }
}
