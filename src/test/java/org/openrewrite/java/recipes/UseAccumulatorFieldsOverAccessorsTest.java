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

import static org.openrewrite.java.Assertions.java;

class UseAccumulatorFieldsOverAccessorsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseAccumulatorFieldsOverAccessors());
    }

    @DocumentExample
    @Test
    void valueAccumulator() {
        rewriteRun(
                java(
                        """
                                import lombok.Value;
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.ScanningRecipe;
                                import org.openrewrite.Tree;
                                import org.openrewrite.TreeVisitor;

                                import java.util.HashSet;
                                import java.util.Set;

                                public class FindPaths extends ScanningRecipe<FindPaths.Accumulator> {
                                    String displayName = "Find paths";
                                    String description = "Find paths.";

                                    @Value
                                    public static class Accumulator {
                                        Set<String> paths = new HashSet<>();
                                    }

                                    @Override
                                    public Accumulator getInitialValue(ExecutionContext ctx) {
                                        return new Accumulator();
                                    }

                                    @Override
                                    public TreeVisitor<?, ExecutionContext> getScanner(Accumulator acc) {
                                        return new TreeVisitor<Tree, ExecutionContext>() {
                                            @Override
                                            public Tree visit(Tree tree, ExecutionContext ctx) {
                                                acc.getPaths().add(tree.getId().toString());
                                                return tree;
                                            }
                                        };
                                    }

                                    @Override
                                    public TreeVisitor<?, ExecutionContext> getVisitor(Accumulator acc) {
                                        return acc.getPaths().isEmpty() ? TreeVisitor.noop() : new TreeVisitor<Tree, ExecutionContext>() {
                                        };
                                    }
                                }
                                """,
                        """
                                import lombok.Value;
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.ScanningRecipe;
                                import org.openrewrite.Tree;
                                import org.openrewrite.TreeVisitor;

                                import java.util.HashSet;
                                import java.util.Set;

                                public class FindPaths extends ScanningRecipe<FindPaths.Accumulator> {
                                    String displayName = "Find paths";
                                    String description = "Find paths.";

                                    @Value
                                    public static class Accumulator {
                                        Set<String> paths = new HashSet<>();
                                    }

                                    @Override
                                    public Accumulator getInitialValue(ExecutionContext ctx) {
                                        return new Accumulator();
                                    }

                                    @Override
                                    public TreeVisitor<?, ExecutionContext> getScanner(Accumulator acc) {
                                        return new TreeVisitor<Tree, ExecutionContext>() {
                                            @Override
                                            public Tree visit(Tree tree, ExecutionContext ctx) {
                                                acc.paths.add(tree.getId().toString());
                                                return tree;
                                            }
                                        };
                                    }

                                    @Override
                                    public TreeVisitor<?, ExecutionContext> getVisitor(Accumulator acc) {
                                        return acc.paths.isEmpty() ? TreeVisitor.noop() : new TreeVisitor<Tree, ExecutionContext>() {
                                        };
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void dataAccumulatorWithBooleans() {
        rewriteRun(
                java(
                        """
                                import lombok.Data;
                                import org.openrewrite.ScanningRecipe;

                                abstract class FindFiles extends ScanningRecipe<FindFiles.Accumulator> {
                                    @Data
                                    static class Accumulator {
                                        boolean found;
                                        boolean isRoot;
                                        Boolean boxed;
                                    }

                                    boolean matches(Accumulator acc) {
                                        return acc.isFound() && acc.isRoot() && acc.getBoxed();
                                    }
                                }
                                """,
                        """
                                import lombok.Data;
                                import org.openrewrite.ScanningRecipe;

                                abstract class FindFiles extends ScanningRecipe<FindFiles.Accumulator> {
                                    @Data
                                    static class Accumulator {
                                        boolean found;
                                        boolean isRoot;
                                        Boolean boxed;
                                    }

                                    boolean matches(Accumulator acc) {
                                        return acc.found && acc.isRoot && acc.boxed;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void dataAccumulatorSetters() {
        rewriteRun(
                java(
                        """
                                import lombok.Data;
                                import org.openrewrite.ScanningRecipe;

                                abstract class MarkFiles extends ScanningRecipe<MarkFiles.Accumulator> {
                                    @Data
                                    static class Accumulator {
                                        boolean found;
                                        boolean isRoot;
                                        String path;
                                    }

                                    void mark(Accumulator acc, String path) {
                                        acc.setFound(true);
                                        acc.setRoot(path.isEmpty());
                                        if (acc.getPath() == null) {
                                            acc.setPath(path);
                                        }
                                    }
                                }
                                """,
                        """
                                import lombok.Data;
                                import org.openrewrite.ScanningRecipe;

                                abstract class MarkFiles extends ScanningRecipe<MarkFiles.Accumulator> {
                                    @Data
                                    static class Accumulator {
                                        boolean found;
                                        boolean isRoot;
                                        String path;
                                    }

                                    void mark(Accumulator acc, String path) {
                                        acc.found = true;
                                        acc.isRoot = path.isEmpty();
                                        if (acc.path == null) {
                                            acc.path = path;
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void setterOnFieldNextToHandWrittenSetter() {
        rewriteRun(
                java(
                        """
                                import lombok.Setter;
                                import org.openrewrite.ScanningRecipe;

                                abstract class CountMarks extends ScanningRecipe<CountMarks.Accumulator> {
                                    static class Accumulator {
                                        @Setter
                                        private String path;

                                        private int count;

                                        void setCount(int count) {
                                            this.count = Math.max(count, 0);
                                        }
                                    }

                                    void mark(Accumulator acc, String path) {
                                        acc.setPath(path);
                                        acc.setCount(1);
                                    }
                                }
                                """,
                        """
                                import lombok.Setter;
                                import org.openrewrite.ScanningRecipe;

                                abstract class CountMarks extends ScanningRecipe<CountMarks.Accumulator> {
                                    static class Accumulator {
                                        @Setter
                                        private String path;

                                        private int count;

                                        void setCount(int count) {
                                            this.count = Math.max(count, 0);
                                        }
                                    }

                                    void mark(Accumulator acc, String path) {
                                        acc.path = path;
                                        acc.setCount(1);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void getterOnFieldNextToHandWrittenGetter() {
        rewriteRun(
                java(
                        """
                                import lombok.Getter;
                                import org.openrewrite.ScanningRecipe;

                                import java.util.HashSet;
                                import java.util.Set;

                                abstract class CountPaths extends ScanningRecipe<CountPaths.Accumulator> {
                                    static class Accumulator {
                                        @Getter
                                        private final Set<String> paths = new HashSet<>();

                                        private int count;

                                        int getCount() {
                                            return count + 1;
                                        }
                                    }

                                    boolean matches(Accumulator acc) {
                                        return acc.getPaths().size() == acc.getCount();
                                    }
                                }
                                """,
                        """
                                import lombok.Getter;
                                import org.openrewrite.ScanningRecipe;

                                import java.util.HashSet;
                                import java.util.Set;

                                abstract class CountPaths extends ScanningRecipe<CountPaths.Accumulator> {
                                    static class Accumulator {
                                        @Getter
                                        private final Set<String> paths = new HashSet<>();

                                        private int count;

                                        int getCount() {
                                            return count + 1;
                                        }
                                    }

                                    boolean matches(Accumulator acc) {
                                        return acc.paths.size() == acc.getCount();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void inLambda() {
        rewriteRun(
                java(
                        """
                                import lombok.Value;
                                import org.openrewrite.ScanningRecipe;

                                import java.util.HashSet;
                                import java.util.List;
                                import java.util.Set;

                                abstract class CollectPaths extends ScanningRecipe<CollectPaths.Accumulator> {
                                    @Value
                                    static class Accumulator {
                                        Set<String> paths = new HashSet<>();
                                    }

                                    void collect(Accumulator acc, List<String> found) {
                                        found.forEach(path -> acc.getPaths().add(path));
                                    }
                                }
                                """,
                        """
                                import lombok.Value;
                                import org.openrewrite.ScanningRecipe;

                                import java.util.HashSet;
                                import java.util.List;
                                import java.util.Set;

                                abstract class CollectPaths extends ScanningRecipe<CollectPaths.Accumulator> {
                                    @Value
                                    static class Accumulator {
                                        Set<String> paths = new HashSet<>();
                                    }

                                    void collect(Accumulator acc, List<String> found) {
                                        found.forEach(path -> acc.paths.add(path));
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void inNestedVisitorClass() {
        rewriteRun(
                java(
                        """
                                import lombok.Value;
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.ScanningRecipe;
                                import org.openrewrite.Tree;
                                import org.openrewrite.TreeVisitor;

                                import java.util.HashSet;
                                import java.util.Set;

                                abstract class ScanPaths extends ScanningRecipe<ScanPaths.Accumulator> {
                                    @Value
                                    static class Accumulator {
                                        Set<String> paths = new HashSet<>();
                                    }

                                    static class Scanner extends TreeVisitor<Tree, ExecutionContext> {
                                        private final Accumulator acc = new Accumulator();

                                        @Override
                                        public Tree visit(Tree tree, ExecutionContext ctx) {
                                            acc.getPaths().add(tree.getId().toString());
                                            return tree;
                                        }
                                    }
                                }
                                """,
                        """
                                import lombok.Value;
                                import org.openrewrite.ExecutionContext;
                                import org.openrewrite.ScanningRecipe;
                                import org.openrewrite.Tree;
                                import org.openrewrite.TreeVisitor;

                                import java.util.HashSet;
                                import java.util.Set;

                                abstract class ScanPaths extends ScanningRecipe<ScanPaths.Accumulator> {
                                    @Value
                                    static class Accumulator {
                                        Set<String> paths = new HashSet<>();
                                    }

                                    static class Scanner extends TreeVisitor<Tree, ExecutionContext> {
                                        private final Accumulator acc = new Accumulator();

                                        @Override
                                        public Tree visit(Tree tree, ExecutionContext ctx) {
                                            acc.paths.add(tree.getId().toString());
                                            return tree;
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class NoChange {

        @Test
        void accumulatorDeclaredElsewhere() {
            rewriteRun(
                    java(
                            """
                                    import lombok.Value;

                                    import java.util.HashSet;
                                    import java.util.Set;

                                    @Value
                                    public class Accumulator {
                                        Set<String> paths = new HashSet<>();
                                    }
                                    """
                    ),
                    java(
                            """
                                    import org.openrewrite.ScanningRecipe;

                                    abstract class FindPaths extends ScanningRecipe<Accumulator> {
                                        boolean matches(Accumulator acc) {
                                            return acc.getPaths().isEmpty();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void otherTopLevelClassInSameFile() {
            rewriteRun(
                    java(
                            """
                                    import lombok.Value;
                                    import org.openrewrite.ScanningRecipe;

                                    import java.util.HashSet;
                                    import java.util.Set;

                                    abstract class ReportPaths extends ScanningRecipe<ReportPaths.Accumulator> {
                                        @Value
                                        static class Accumulator {
                                            Set<String> paths = new HashSet<>();
                                        }
                                    }

                                    class Report {
                                        boolean matches(ReportPaths.Accumulator acc) {
                                            return acc.getPaths().isEmpty();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void otherNestedValueClass() {
            rewriteRun(
                    java(
                            """
                                    import lombok.Value;
                                    import org.openrewrite.ScanningRecipe;

                                    import java.util.Set;

                                    abstract class MatchPaths extends ScanningRecipe<Set<String>> {
                                        @Value
                                        static class Match {
                                            String path;
                                        }

                                        boolean matches(Match match) {
                                            return match.getPath().isEmpty();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void implicitThis() {
            rewriteRun(
                    java(
                            """
                                    import lombok.Value;
                                    import org.openrewrite.ScanningRecipe;

                                    import java.util.HashSet;
                                    import java.util.Set;

                                    abstract class CheckPaths extends ScanningRecipe<CheckPaths.Accumulator> {
                                        @Value
                                        static class Accumulator {
                                            Set<String> paths = new HashSet<>();

                                            boolean isEmpty() {
                                                return getPaths().isEmpty();
                                            }
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void lazyGetter() {
            rewriteRun(
                    java(
                            """
                                    import lombok.Getter;
                                    import org.openrewrite.ScanningRecipe;

                                    import java.util.HashSet;
                                    import java.util.Set;

                                    abstract class LazyPaths extends ScanningRecipe<LazyPaths.Accumulator> {
                                        static class Accumulator {
                                            @Getter(lazy = true)
                                            private final Set<String> paths = new HashSet<>();
                                        }

                                        boolean matches(Accumulator acc) {
                                            return acc.getPaths().isEmpty();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void inheritedGetterOfSkippedField() {
            rewriteRun(
                    java(
                            """
                                    import lombok.AccessLevel;
                                    import lombok.Data;
                                    import lombok.Getter;
                                    import org.openrewrite.ScanningRecipe;

                                    abstract class FindBasePaths extends ScanningRecipe<FindBasePaths.Accumulator> {
                                        static class Base {
                                            String getPath() {
                                                return "/";
                                            }
                                        }

                                        @Data
                                        static class Accumulator extends Base {
                                            @Getter(AccessLevel.NONE)
                                            String path;
                                        }

                                        boolean matches(Accumulator acc) {
                                            return acc.getPath().isEmpty();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void staticField() {
            rewriteRun(
                    java(
                            """
                                    import lombok.Getter;
                                    import org.openrewrite.ScanningRecipe;

                                    abstract class CountFiles extends ScanningRecipe<CountFiles.Accumulator> {
                                        static class Accumulator {
                                            @Getter
                                            static int count;
                                        }

                                        boolean matches(Accumulator acc) {
                                            return acc.getCount() > 0;
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void getterOverriddenInSubclass() {
            rewriteRun(
                    java(
                            """
                                    import lombok.Data;
                                    import org.openrewrite.ScanningRecipe;

                                    abstract class FindOverriddenFiles extends ScanningRecipe<FindOverriddenFiles.Accumulator> {
                                        @Data
                                        static class Accumulator {
                                            private String path;
                                        }

                                        static class RootAccumulator extends Accumulator {
                                            @Override
                                            public String getPath() {
                                                return "/";
                                            }
                                        }

                                        boolean matches(Accumulator acc) {
                                            return acc.getPath().isEmpty();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void inheritedGetterOfHiddenField() {
            rewriteRun(
                    java(
                            """
                                    import lombok.Getter;
                                    import org.openrewrite.ScanningRecipe;

                                    abstract class FindHiddenPaths extends ScanningRecipe<FindHiddenPaths.Accumulator> {
                                        static class Base {
                                            @Getter
                                            String path = "/";
                                        }

                                        static class Accumulator extends Base {
                                            String path;
                                        }

                                        boolean matches(Accumulator acc) {
                                            return acc.getPath().isEmpty();
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void chainedSetterResultInUse() {
            rewriteRun(
                    java(
                            """
                                    import lombok.Data;
                                    import lombok.experimental.Accessors;
                                    import org.openrewrite.ScanningRecipe;

                                    abstract class ChainFiles extends ScanningRecipe<ChainFiles.Accumulator> {
                                        @Data
                                        @Accessors(chain = true)
                                        static class Accumulator {
                                            String path;
                                        }

                                        Accumulator mark(Accumulator acc, String path) {
                                            return acc.setPath(path);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void suppressedSetter() {
            rewriteRun(
                    java(
                            """
                                    import lombok.AccessLevel;
                                    import lombok.Data;
                                    import lombok.Setter;
                                    import org.openrewrite.ScanningRecipe;

                                    abstract class FindBaseMarks extends ScanningRecipe<FindBaseMarks.Accumulator> {
                                        static class Base {
                                            void setPath(String path) {
                                            }
                                        }

                                        @Data
                                        static class Accumulator extends Base {
                                            @Setter(AccessLevel.NONE)
                                            String path;
                                        }

                                        void mark(Accumulator acc, String path) {
                                            acc.setPath(path);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void subclassOfAccumulator() {
            rewriteRun(
                    java(
                            """
                                    import lombok.Data;
                                    import org.openrewrite.ScanningRecipe;

                                    abstract class FindRootFiles extends ScanningRecipe<FindRootFiles.Accumulator> {
                                        @Data
                                        static class Accumulator {
                                            private String path;
                                        }

                                        static class RootAccumulator extends Accumulator {
                                        }

                                        boolean matches(RootAccumulator acc) {
                                            return acc.getPath().isEmpty();
                                        }
                                    }
                                    """
                    )
            );
        }
    }
}
