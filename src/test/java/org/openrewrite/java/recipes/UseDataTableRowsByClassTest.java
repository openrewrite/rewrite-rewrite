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
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.marker.JavaSourceSet;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.test.RecipeQualityValidation;
import org.openrewrite.test.RecipeQualityValidation.ParserTypes;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static java.util.Collections.emptyMap;
import static java.util.Collections.singletonList;
import static org.openrewrite.Tree.randomId;
import static org.openrewrite.java.Assertions.java;

class UseDataTableRowsByClassTest implements RewriteTest {

    private static final String WIDGETS = """
            import org.openrewrite.DataTable;
            import org.openrewrite.Recipe;

            public class Widgets extends DataTable<Widgets.Row> {
                public Widgets(Recipe recipe) {
                    super(recipe, "Widgets", "Widgets");
                }

                public static class Row {
                }
            }
            """;

    private static JavaSourceSet onClasspath(String fqn) {
        return new JavaSourceSet(randomId(), "main", singletonList(JavaType.ShallowClass.build(fqn)), emptyMap());
    }

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseDataTableRowsByClass())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void classNameLiteral() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.RecipeRun;
                                import org.openrewrite.table.SourcesFileResults;

                                import java.util.List;

                                class Test {
                                    int count(RecipeRun run) {
                                        List<SourcesFileResults.Row> rows = run.getDataTableRows("org.openrewrite.table.SourcesFileResults");
                                        return rows.size();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.RecipeRun;
                                import org.openrewrite.table.SourcesFileResults;

                                import java.util.List;

                                class Test {
                                    int count(RecipeRun run) {
                                        List<SourcesFileResults.Row> rows = run.getDataTableRows(SourcesFileResults.class);
                                        return rows.size();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void addImportForClassNameLiteral() {
        rewriteRun(
                // Without the data table class in use, the recipe doesn't know its row type to give the rows
                spec -> spec.recipeQualityValidation(RecipeQualityValidation.builder().parserTypedTrees(ParserTypes.Erasure).build()),
                java(
                        """
                                import org.openrewrite.RecipeRun;

                                class Test {
                                    boolean none(RecipeRun run) {
                                        return run.getDataTableRows("org.openrewrite.table.SourcesFileErrors").isEmpty();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.RecipeRun;
                                import org.openrewrite.table.SourcesFileErrors;

                                class Test {
                                    boolean none(RecipeRun run) {
                                        return run.getDataTableRows(SourcesFileErrors.class).isEmpty();
                                    }
                                }
                                """,
                        spec -> spec.markers(onClasspath("org.openrewrite.table.SourcesFileErrors"))
                )
        );
    }

    @Test
    void classGetNameWithDefaultGroup() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.RecipeRun;
                                import org.openrewrite.table.SourcesFileResults;

                                import java.util.List;

                                class Test {
                                    List<SourcesFileResults.Row> rows(RecipeRun run) {
                                        return run.getDataTableRows(SourcesFileResults.class.getName(), null);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.RecipeRun;
                                import org.openrewrite.table.SourcesFileResults;

                                import java.util.List;

                                class Test {
                                    List<SourcesFileResults.Row> rows(RecipeRun run) {
                                        return run.getDataTableRows(SourcesFileResults.class);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void classVariable() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.RecipeRun;
                                import org.openrewrite.table.SourcesFileResults;

                                import java.util.List;

                                class Test {
                                    List<SourcesFileResults.Row> rows(RecipeRun run, Class<SourcesFileResults> type) {
                                        return run.getDataTableRows(type.getName());
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.RecipeRun;
                                import org.openrewrite.table.SourcesFileResults;

                                import java.util.List;

                                class Test {
                                    List<SourcesFileResults.Row> rows(RecipeRun run, Class<SourcesFileResults> type) {
                                        return run.getDataTableRows(type);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void keepGroup() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.RecipeRun;
                                import org.openrewrite.table.SourcesFileResults;

                                import java.util.List;

                                class Test {
                                    List<SourcesFileResults.Row> rows(RecipeRun run, String group) {
                                        return run.getDataTableRows("org.openrewrite.table.SourcesFileResults", group);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.RecipeRun;
                                import org.openrewrite.table.SourcesFileResults;

                                import java.util.List;

                                class Test {
                                    List<SourcesFileResults.Row> rows(RecipeRun run, String group) {
                                        return run.getDataTableRows(SourcesFileResults.class, group);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void dataTableFromSources() {
        rewriteRun(
                java(
                        """
                                package com.example.table;

                                import org.openrewrite.DataTable;
                                import org.openrewrite.Recipe;

                                public class Findings extends DataTable<Findings.Row> {
                                    public Findings(Recipe recipe) {
                                        super(recipe, "Findings", "Findings.");
                                    }

                                    public static class Row {
                                    }
                                }
                                """
                ),
                java(
                        """
                                import com.example.table.Findings;
                                import org.openrewrite.RecipeRun;

                                import java.util.List;

                                class Test {
                                    List<Findings.Row> rows(RecipeRun run) {
                                        return run.getDataTableRows("com.example.table.Findings");
                                    }
                                }
                                """,
                        """
                                import com.example.table.Findings;
                                import org.openrewrite.RecipeRun;

                                import java.util.List;

                                class Test {
                                    List<Findings.Row> rows(RecipeRun run) {
                                        return run.getDataTableRows(Findings.class);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void storeRowsInTryWithResources() {
        rewriteRun(
                java(WIDGETS),
                java(
                        """
                                import org.openrewrite.DataTableStore;
                                import java.util.stream.Stream;

                                class Reader {
                                    long count(DataTableStore store) {
                                        try (Stream<?> rows = store.getRows(Widgets.class.getName(), null)) {
                                            return rows.count();
                                        }
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.DataTableStore;
                                import java.util.stream.Stream;

                                class Reader {
                                    long count(DataTableStore store) {
                                        try (Stream<?> rows = store.getRows(Widgets.class)) {
                                            return rows.count();
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void storeRowsOfGroupInChain() {
        rewriteRun(
                java(WIDGETS),
                java(
                        """
                                import org.openrewrite.DataTableStore;

                                class Reader {
                                    long count(DataTableStore store) {
                                        return store.getRows(Widgets.class.getName(), "architecture").count();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.DataTableStore;

                                class Reader {
                                    long count(DataTableStore store) {
                                        return store.getRows(Widgets.class, "architecture").count();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void storeRowsByClassNameLiteral() {
        rewriteRun(
                spec -> spec.recipeQualityValidation(RecipeQualityValidation.builder().parserTypedTrees(ParserTypes.Erasure).build()),
                java(
                        """
                                import org.openrewrite.DataTableStore;

                                class Reader {
                                    long count(DataTableStore store) {
                                        return store.getRows("org.openrewrite.table.SourcesFileResults", null).count();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.DataTableStore;
                                import org.openrewrite.table.SourcesFileResults;

                                class Reader {
                                    long count(DataTableStore store) {
                                        return store.getRows(SourcesFileResults.class).count();
                                    }
                                }
                                """,
                        spec -> spec.markers(onClasspath("org.openrewrite.table.SourcesFileResults"))
                )
        );
    }

    @Test
    void storeImplementationRows() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.CsvDataTableStore;
                                import org.openrewrite.table.SourcesFileResults;

                                class Reader {
                                    long count(CsvDataTableStore store) {
                                        return store.getRows(SourcesFileResults.class.getName(), null).count();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.CsvDataTableStore;
                                import org.openrewrite.table.SourcesFileResults;

                                class Reader {
                                    long count(CsvDataTableStore store) {
                                        return store.getRows(SourcesFileResults.class).count();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void classNameLiteralOfDataTableDeclaredInAnotherFile() {
        rewriteRun(
                spec -> spec.recipeQualityValidation(RecipeQualityValidation.builder().parserTypedTrees(ParserTypes.Erasure).build()),
                java(
                        """
                                package com.example.table;

                                import org.openrewrite.DataTable;
                                import org.openrewrite.Recipe;

                                public class Findings extends DataTable<Findings.Row> {
                                    public Findings(Recipe recipe) {
                                        super(recipe, "Findings", "Findings.");
                                    }

                                    public static class Row {
                                    }
                                }
                                """
                ),
                java(
                        """
                                import org.openrewrite.DataTableStore;

                                class Reader {
                                    long count(DataTableStore store) {
                                        return store.getRows("com.example.table.Findings", null).count();
                                    }
                                }
                                """,
                        """
                                import com.example.table.Findings;
                                import org.openrewrite.DataTableStore;

                                class Reader {
                                    long count(DataTableStore store) {
                                        return store.getRows(Findings.class).count();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void classNameLiteralOfDataTableExtendingAnother() {
        rewriteRun(
                spec -> spec.recipeQualityValidation(RecipeQualityValidation.builder().parserTypedTrees(ParserTypes.Erasure).build()),
                java(
                        """
                                package com.example.table;

                                import org.openrewrite.DataTable;
                                import org.openrewrite.Recipe;

                                public abstract class Base<R> extends DataTable<R> {
                                    protected Base(Recipe recipe, String name) {
                                        super(recipe, name, name);
                                    }
                                }
                                """
                ),
                java(
                        """
                                package com.example.table;

                                import org.openrewrite.Recipe;

                                public class Findings extends Base<Findings.Row> {
                                    public Findings(Recipe recipe) {
                                        super(recipe, "Findings");
                                    }

                                    public static class Row {
                                    }
                                }
                                """
                ),
                java(
                        """
                                import org.openrewrite.DataTableStore;

                                class Reader {
                                    long count(DataTableStore store) {
                                        return store.getRows("com.example.table.Findings", null).count();
                                    }
                                }
                                """,
                        """
                                import com.example.table.Findings;
                                import org.openrewrite.DataTableStore;

                                class Reader {
                                    long count(DataTableStore store) {
                                        return store.getRows(Findings.class).count();
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void nameNotKnownToBeAClass() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.RecipeRun;

                                    import java.util.List;

                                    class Test {
                                        List<Object> rows(RecipeRun run, String name, Class<?> type, Object table) {
                                            run.getDataTableRows(type.getName());
                                            run.getDataTableRows(table.getClass().getName());
                                            run.getDataTableRows("org.openrewrite.Outer$Table");
                                            run.getDataTableRows("table");
                                            return run.getDataTableRows(name);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void rowsOfAnotherType() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.RecipeRun;
                                    import org.openrewrite.table.SourcesFileResults;

                                    import java.util.List;

                                    class Test {
                                        List<String> rows(RecipeRun run) {
                                            return run.getDataTableRows(SourcesFileResults.class.getName());
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void storeRowsByNameOfDataTableInstance() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.DataTable;
                                    import org.openrewrite.DataTableStore;

                                    class Reader {
                                        long count(DataTableStore store, DataTable<?> table) {
                                            return store.getRows(table.getName(), table.getGroup()).count();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void storeRowsCastToStreamOfObjects() {
            rewriteRun(
                    java(WIDGETS),
                    java(
                            """
                                    import org.openrewrite.DataTableStore;
                                    import java.util.stream.Stream;

                                    class Reader {
                                        Stream<Object> rows(DataTableStore store) {
                                            Stream<Object> rows = (Stream<Object>) store.getRows(Widgets.class.getName(), null);
                                            return rows;
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void storeRowsByClassNameLiteralCastToStreamOfObjects() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.DataTableStore;
                                    import java.util.stream.Stream;

                                    class Reader {
                                        Stream<Object> rows(DataTableStore store) {
                                            return (Stream<Object>) store.getRows("org.openrewrite.table.SourcesFileResults", null);
                                        }
                                    }
                                    """,
                            spec -> spec.markers(onClasspath("org.openrewrite.table.SourcesFileResults"))
                    )
            );
        }

        @Test
        void storeRowsInVar() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.DataTableStore;
                                    import org.openrewrite.table.SourcesFileResults;

                                    class Reader {
                                        long count(DataTableStore store) {
                                            var rows = store.getRows(SourcesFileResults.class.getName(), null);
                                            return rows.count();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void classNameLiteralOfNoClass() {
            rewriteRun(
                    java(
                            """
                                    import org.openrewrite.DataTableStore;

                                    class Reader {
                                        long count(DataTableStore store) {
                                            return store.getRows("nonexistent.Table", null).count();
                                        }
                                    }
                                    """
                    )
            );
        }
    }
}
