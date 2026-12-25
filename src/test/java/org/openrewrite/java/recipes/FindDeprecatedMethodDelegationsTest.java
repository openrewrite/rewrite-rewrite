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

import org.intellij.lang.annotations.Language;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;
import org.openrewrite.test.SourceSpecs;
import org.openrewrite.test.TypeValidation;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.openrewrite.java.Assertions.*;
import static org.openrewrite.maven.Assertions.pomXml;

class FindDeprecatedMethodDelegationsTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new FindDeprecatedMethodDelegations());
    }

    @DocumentExample
    @Test
    void constructorDelegation() {
        rewriteRun(
                spec -> spec.dataTable(DeprecatedMethodDelegations.Row.class, rows -> assertThat(rows)
                        .singleElement()
                        .extracting(DeprecatedMethodDelegations.Row::getRecipeYaml)
                        .isEqualTo(
                                """
                                        - org.openrewrite.java.InlineMethodCalls:
                                            methodPattern: 'com.example.Foo <constructor>(java.lang.String)'
                                            replacement: 'this(a, null)'
                                            imports:
                                              - 'com.example.Foo'""")),
                java(
                        """
                                package com.example;

                                public class Foo {
                                    public Foo(String a, String b) {
                                    }

                                    @Deprecated
                                    public Foo(String a) {
                                        this(a, null);
                                    }
                                }
                                """,
                        """
                                package com.example;

                                public class Foo {
                                    public Foo(String a, String b) {
                                    }

                                    /*~~>*/@Deprecated
                                    public Foo(String a) {
                                        this(a, null);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void methodDelegation() {
        rewriteRun(
                spec -> spec.dataTable(DeprecatedMethodDelegations.Row.class, rows -> assertThat(rows)
                        .singleElement()
                        .satisfies(row -> {
                            assertThat(row.getMethodPattern()).isEqualTo("com.example.Bar oldMethod(java.lang.String)");
                            assertThat(row.getReplacement()).isEqualTo("newMethod(s, \"default\")");
                        })),
                java(
                        """
                                package com.example;

                                public class Bar {
                                    public void newMethod(String s, String defaultVal) {
                                    }

                                    @Deprecated
                                    public void oldMethod(String s) {
                                        newMethod(s, "default");
                                    }
                                }
                                """,
                        """
                                package com.example;

                                public class Bar {
                                    public void newMethod(String s, String defaultVal) {
                                    }

                                    /*~~>*/@Deprecated
                                    public void oldMethod(String s) {
                                        newMethod(s, "default");
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void returnStatementDelegation() {
        rewriteRun(
                spec -> spec.dataTable(DeprecatedMethodDelegations.Row.class, rows -> assertThat(rows)
                        .singleElement()
                        .extracting(DeprecatedMethodDelegations.Row::getReplacement)
                        .isEqualTo("newMethod(s, 0)")),
                java(
                        """
                                package com.example;

                                public class Ret {
                                    public String newMethod(String s, int n) {
                                        return s + n;
                                    }

                                    @Deprecated
                                    public String oldMethod(String s) {
                                        return newMethod(s, 0);
                                    }
                                }
                                """,
                        """
                                package com.example;

                                public class Ret {
                                    public String newMethod(String s, int n) {
                                        return s + n;
                                    }

                                    /*~~>*/@Deprecated
                                    public String oldMethod(String s) {
                                        return newMethod(s, 0);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void toBeRemovedAnnotation() {
        rewriteRun(
                java(
                        """
                                package com.example;

                                import org.openrewrite.internal.ToBeRemoved;

                                public class Tbr {
                                    public void newMethod(String s, int n) {
                                    }

                                    @ToBeRemoved(after = "2025-01-01")
                                    public void oldMethod(String s) {
                                        newMethod(s, 0);
                                    }
                                }
                                """,
                        """
                                package com.example;

                                import org.openrewrite.internal.ToBeRemoved;

                                public class Tbr {
                                    public void newMethod(String s, int n) {
                                    }

                                    /*~~>*/@ToBeRemoved(after = "2025-01-01")
                                    public void oldMethod(String s) {
                                        newMethod(s, 0);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void protectedDelegatingToProtected() {
        rewriteRun(
                java(
                        """
                                package com.example;

                                public class Prot {
                                    protected void newMethod(String s, int n) {
                                    }

                                    @Deprecated
                                    protected void oldMethod(String s) {
                                        newMethod(s, 0);
                                    }
                                }
                                """,
                        """
                                package com.example;

                                public class Prot {
                                    protected void newMethod(String s, int n) {
                                    }

                                    /*~~>*/@Deprecated
                                    protected void oldMethod(String s) {
                                        newMethod(s, 0);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void recordsImportsTheReplacementNeeds() {
        rewriteRun(
                spec -> spec.dataTable(DeprecatedMethodDelegations.Row.class, rows -> assertThat(rows)
                        .singleElement()
                        .extracting(DeprecatedMethodDelegations.Row::getRecipeYaml)
                        .isEqualTo(
                                """
                                        - org.openrewrite.java.InlineMethodCalls:
                                            methodPattern: 'com.example.Timeout <constructor>(java.lang.String)'
                                            replacement: 'this(name, emptyList(), Duration.ofSeconds(1), new Timeout.Unit())'
                                            imports:
                                              - 'com.example.Timeout'
                                              - 'java.time.Duration'
                                            staticImports:
                                              - 'java.util.Collections.emptyList'""")),
                java(
                        """
                                package com.example;

                                import java.time.Duration;
                                import java.util.List;

                                import static java.util.Collections.emptyList;

                                public class Timeout {
                                    public static class Unit {
                                    }

                                    public Timeout(String name, List<String> tags, Duration duration, Unit unit) {
                                    }

                                    @Deprecated
                                    public Timeout(String name) {
                                        this(name, emptyList(), Duration.ofSeconds(1), new Timeout.Unit());
                                    }
                                }
                                """,
                        """
                                package com.example;

                                import java.time.Duration;
                                import java.util.List;

                                import static java.util.Collections.emptyList;

                                public class Timeout {
                                    public static class Unit {
                                    }

                                    public Timeout(String name, List<String> tags, Duration duration, Unit unit) {
                                    }

                                    /*~~>*/@Deprecated
                                    public Timeout(String name) {
                                        this(name, emptyList(), Duration.ofSeconds(1), new Timeout.Unit());
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void nestedClassConstructorImportsOutermostClass() {
        rewriteRun(
                spec -> spec.dataTable(DeprecatedMethodDelegations.Row.class, rows -> assertThat(rows)
                        .singleElement()
                        .extracting(DeprecatedMethodDelegations.Row::getRecipeYaml)
                        .isEqualTo(
                                """
                                        - org.openrewrite.java.InlineMethodCalls:
                                            methodPattern: 'com.example.Report$Row <constructor>(java.lang.String)'
                                            replacement: 'this(name, null)'
                                            imports:
                                              - 'com.example.Report'""")),
                java(
                        """
                                package com.example;

                                public class Report {
                                    public static class Row {
                                        public Row(String name, String detail) {
                                        }

                                        @Deprecated
                                        public Row(String name) {
                                            this(name, null);
                                        }
                                    }
                                }
                                """,
                        """
                                package com.example;

                                public class Report {
                                    public static class Row {
                                        public Row(String name, String detail) {
                                        }

                                        /*~~>*/@Deprecated
                                        public Row(String name) {
                                            this(name, null);
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void multiLineReplacementCollapsed() {
        rewriteRun(
                spec -> spec.dataTable(DeprecatedMethodDelegations.Row.class, rows -> assertThat(rows)
                        .singleElement()
                        .extracting(DeprecatedMethodDelegations.Row::getReplacement)
                        .isEqualTo("newMethod(new StringBuilder().append(a).toString(), b)")),
                java(
                        """
                                package com.example;

                                public class Multi {
                                    public void newMethod(String a, String b) {
                                    }

                                    @Deprecated
                                    public void oldMethod(String a, String b) {
                                        newMethod(
                                                new StringBuilder()
                                                        .append(a)
                                                        .toString(),
                                                b);
                                    }
                                }
                                """,
                        """
                                package com.example;

                                public class Multi {
                                    public void newMethod(String a, String b) {
                                    }

                                    /*~~>*/@Deprecated
                                    public void oldMethod(String a, String b) {
                                        newMethod(
                                                new StringBuilder()
                                                        .append(a)
                                                        .toString(),
                                                b);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void blankLineBeforeDelegationStripped() {
        rewriteRun(
                spec -> spec.dataTable(DeprecatedMethodDelegations.Row.class, rows -> assertThat(rows)
                        .singleElement()
                        .extracting(DeprecatedMethodDelegations.Row::getReplacement)
                        .isEqualTo("this(a, null)")),
                java(
                        """
                                package com.example;

                                public class Spaced {
                                    public Spaced(String a, String b) {
                                    }

                                    @Deprecated
                                    public Spaced(String a) {

                                        this(a, null);
                                    }
                                }
                                """,
                        """
                                package com.example;

                                public class Spaced {
                                    public Spaced(String a, String b) {
                                    }

                                    /*~~>*/@Deprecated
                                    public Spaced(String a) {

                                        this(a, null);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void commentsInDelegationBodyStripped() {
        rewriteRun(
                spec -> spec.dataTable(DeprecatedMethodDelegations.Row.class, rows -> assertThat(rows)
                        .singleElement()
                        .extracting(DeprecatedMethodDelegations.Row::getReplacement)
                        .isEqualTo("newMethod(s, \"default\")")),
                java(
                        """
                                package com.example;

                                public class Commented {
                                    public void newMethod(String s, String defaultVal) {
                                    }

                                    @Deprecated
                                    public void oldMethod(String s) {
                                        newMethod(s, /* noinspection */ "default");
                                    }
                                }
                                """,
                        """
                                package com.example;

                                public class Commented {
                                    public void newMethod(String s, String defaultVal) {
                                    }

                                    /*~~>*/@Deprecated
                                    public void oldMethod(String s) {
                                        newMethod(s, /* noinspection */ "default");
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void singleQuotesEscapedInYaml() {
        rewriteRun(
                spec -> spec.dataTable(DeprecatedMethodDelegations.Row.class, rows -> assertThat(rows)
                        .singleElement()
                        .extracting(DeprecatedMethodDelegations.Row::getRecipeYaml)
                        .isEqualTo(
                                """
                                        - org.openrewrite.java.InlineMethodCalls:
                                            methodPattern: 'com.example.Quote oldMethod(java.lang.String)'
                                            replacement: 'newMethod(s, ''-'')'""")),
                java(
                        """
                                package com.example;

                                public class Quote {
                                    public void newMethod(String s, char separator) {
                                    }

                                    @Deprecated
                                    public void oldMethod(String s) {
                                        newMethod(s, '-');
                                    }
                                }
                                """,
                        """
                                package com.example;

                                public class Quote {
                                    public void newMethod(String s, char separator) {
                                    }

                                    /*~~>*/@Deprecated
                                    public void oldMethod(String s) {
                                        newMethod(s, '-');
                                    }
                                }
                                """
                )
        );
    }

    @Nested
    class Classpath {

        @Test
        void moduleBuildForItsOwnTypes() {
            rewriteRun(
                    spec -> spec.dataTable(DeprecatedMethodDelegations.Row.class, rows -> assertThat(rows)
                            .singleElement()
                            .satisfies(row -> {
                                assertThat(row.getClasspath()).isEqualTo("com.example:lib");
                                assertThat(row.getRecipeYaml()).isEqualTo(
                                        """
                                                - org.openrewrite.java.InlineMethodCalls:
                                                    methodPattern: 'com.example.Lib <constructor>(java.lang.String)'
                                                    replacement: 'this(name, new Label())'
                                                    imports:
                                                      - 'com.example.Label'
                                                      - 'com.example.Lib'
                                                    classpathFromResources:
                                                      - 'lib-'""");
                            })),
                    mavenProject("lib",
                            pomXml(
                                    """
                                            <project>
                                                <groupId>com.example</groupId>
                                                <artifactId>lib</artifactId>
                                                <version>1.2.0</version>
                                            </project>
                                            """
                            ),
                            srcMainJava(
                                    java(
                                            """
                                                    package com.example;

                                                    public class Label {
                                                    }
                                                    """
                                    ),
                                    java(
                                            """
                                                    package com.example;

                                                    public class Lib {
                                                        public Lib(String name, Label label) {
                                                        }

                                                        @Deprecated
                                                        public Lib(String name) {
                                                            this(name, new Label());
                                                        }
                                                    }
                                                    """,
                                            """
                                                    package com.example;

                                                    public class Lib {
                                                        public Lib(String name, Label label) {
                                                        }

                                                        /*~~>*/@Deprecated
                                                        public Lib(String name) {
                                                            this(name, new Label());
                                                        }
                                                    }
                                                    """
                                    )
                            )
                    )
            );
        }

        @Test
        void typeArgumentsInConstructorSignature() {
            rewriteRun(
                    classpath("com.example:api com.example:lib"),
                    api(
                            java(
                                    """
                                            package com.example.api;

                                            public class Element {
                                            }
                                            """
                            )
                    ),
                    lib(
                            """
                                    package com.example;

                                    import com.example.api.Element;

                                    import java.util.List;

                                    public class Lib {
                                        public Lib(String name, List<Element> elements) {
                                        }

                                        @Deprecated
                                        public Lib(String name) {
                                            this(name, List.of());
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void overloadsWithAsManyParameters() {
            rewriteRun(
                    classpath("com.example:api com.example:lib"),
                    api(
                            java(
                                    """
                                            package com.example.api;

                                            public class Element {
                                            }
                                            """
                            )
                    ),
                    lib(
                            """
                                    package com.example;

                                    import com.example.api.Element;

                                    public class Lib {
                                        public Lib(String name, String label) {
                                        }

                                        public Lib(Element element, String label) {
                                        }

                                        @Deprecated
                                        public Lib(String name) {
                                            this(name, "");
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void supertypesOfClassDeclaringMethod() {
            rewriteRun(
                    classpath("com.example:api com.example:lib"),
                    api(
                            java(
                                    """
                                            package com.example.api;

                                            public class Base {
                                            }
                                            """
                            )
                    ),
                    lib(
                            """
                                    package com.example;

                                    import com.example.api.Base;

                                    public class Lib extends Base {
                                        public void newMethod(String name, String label) {
                                        }

                                        @Deprecated
                                        public void oldMethod(String name) {
                                            newMethod(name, "");
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void leavesOutTypesTheReplacementDoesNotResolve() {
            rewriteRun(
                    classpath("com.example:lib"),
                    api(
                            java(
                                    """
                                            package com.example.api;

                                            public class Base {
                                            }
                                            """
                            ),
                            java(
                                    """
                                            package com.example.api;

                                            public class Other {
                                            }
                                            """
                            )
                    ),
                    lib(
                            """
                                    package com.example;

                                    import com.example.api.Base;
                                    import com.example.api.Other;

                                    public class Lib extends Base {
                                        public Lib(String name, String label) {
                                        }

                                        public Lib(Other other) {
                                        }

                                        @Deprecated
                                        public Lib(String name) {
                                            this(name, "");
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void typeArgumentsInWildcardBound() {
            rewriteRun(
                    classpath("com.example:api com.example:lib"),
                    api(
                            java(
                                    """
                                            package com.example.api;

                                            public class Element {
                                            }
                                            """
                            )
                    ),
                    lib(
                            """
                                    package com.example;

                                    import com.example.api.Element;

                                    import java.util.List;
                                    import java.util.function.Supplier;

                                    public class Lib {
                                        public Lib(String name, Supplier<? extends List<Element>> elements) {
                                        }

                                        @Deprecated
                                        public Lib(String name) {
                                            this(name, () -> List.of());
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void typeArgumentsInTypeVariableBound() {
            rewriteRun(
                    classpath("com.example:api com.example:lib"),
                    api(
                            java(
                                    """
                                            package com.example.api;

                                            public class Element {
                                            }
                                            """
                            )
                    ),
                    lib(
                            """
                                    package com.example;

                                    import com.example.api.Element;

                                    import java.util.List;
                                    import java.util.function.Supplier;

                                    public class Lib {
                                        public <T extends List<Element>> Lib(String name, Supplier<T> elements) {
                                        }

                                        @Deprecated
                                        public Lib(String name) {
                                            this(name, () -> List.of());
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void recursiveTypeVariableBound() {
            rewriteRun(
                    classpath("com.example:api com.example:lib"),
                    api(
                            java(
                                    """
                                            package com.example.api;

                                            public class Element {
                                            }
                                            """
                            )
                    ),
                    lib(
                            """
                                    package com.example;

                                    import com.example.api.Element;

                                    public class Lib {
                                        public <T extends Comparable<T>> Lib(String name, T value, Element element) {
                                        }

                                        @Deprecated
                                        public Lib(String name) {
                                            this(name, null, null);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void staticallyImportedConstant() {
            rewriteRun(
                    classpath("com.example:api com.example:lib"),
                    api(
                            java(
                                    """
                                            package com.example.api;

                                            public class Element {
                                                public static final String DEFAULT_LABEL = "";
                                            }
                                            """
                            )
                    ),
                    lib(
                            """
                                    package com.example;

                                    import static com.example.api.Element.DEFAULT_LABEL;

                                    public class Lib {
                                        public Lib(String name, String label) {
                                        }

                                        @Deprecated
                                        public Lib(String name) {
                                            this(name, DEFAULT_LABEL);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void dependencyTheModuleDoesNotDeclare() {
            List<Path> slf4j = JavaParser.dependenciesFromClasspath("slf4j-api");
            rewriteRun(
                    spec -> classpath("com.example:lib org.slf4j:slf4j-api").accept(spec
                            .parser(JavaParser.fromJavaVersion().classpath(slf4j))
                            .beforeRecipe(addTypesToSourceSet("main", List.of(), slf4j))),
                    lib(
                            """
                                    package com.example;

                                    import org.slf4j.Logger;

                                    public class Lib {
                                        public Lib(String name, Logger logger) {
                                        }

                                        @Deprecated
                                        public Lib(String name) {
                                            this(name, null);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void supertypesBetweenArgumentAndParameter() {
            rewriteRunWithElementHierarchy(
                    "com.example:api com.example:base com.example:lib com.example:middle",
                    """
                            package com.example;

                            import com.example.api.Element;
                            import com.example.base.Base;

                            public class Lib {
                                public Lib(String name, Base base) {
                                }

                                @Deprecated
                                public Lib(String name) {
                                    this(name, new Element());
                                }
                            }
                            """
            );
        }

        @Test
        void supertypesOfForwardedParametersPassedAsVarargs() {
            rewriteRunWithElementHierarchy(
                    "com.example:api com.example:base com.example:lib com.example:middle",
                    """
                            package com.example;

                            import com.example.api.Element;

                            public class Lib {
                                public void newMethod(String name, Element... elements) {
                                }

                                @Deprecated
                                public void oldMethod(Element first, Element second) {
                                    newMethod("", first, second);
                                }
                            }
                            """
            );
        }

        @Test
        void noSupertypesWhenArgumentIsParameterType() {
            rewriteRunWithElementHierarchy(
                    "com.example:api com.example:lib",
                    """
                            package com.example;

                            import com.example.api.Element;

                            public class Lib {
                                public Lib(String name, Element element) {
                                }

                                @Deprecated
                                public Lib(String name) {
                                    this(name, new Element());
                                }
                            }
                            """
            );
        }

        @Test
        void supertypesOfArrayElements() {
            rewriteRunWithElementHierarchy(
                    "com.example:api com.example:base com.example:lib com.example:middle",
                    """
                            package com.example;

                            import com.example.api.Element;
                            import com.example.base.Base;

                            public class Lib {
                                public void newMethod(String name, Base[] bases) {
                                }

                                @Deprecated
                                public void oldMethod(Element[] elements) {
                                    newMethod("", elements);
                                }
                            }
                            """
            );
        }

        @Test
        void supertypesOfTypeVariableBounds() {
            rewriteRunWithElementHierarchy(
                    "com.example:api com.example:base com.example:lib com.example:middle",
                    """
                            package com.example;

                            import com.example.api.Element;
                            import com.example.base.Base;

                            public class Lib {
                                public void newMethod(String name, Base base) {
                                }

                                @Deprecated
                                public <T extends Element> void oldMethod(T element) {
                                    newMethod("", element);
                                }
                            }
                            """
            );
        }

        @Test
        void supertypesOfTypeArguments() {
            rewriteRunWithElementHierarchy(
                    "com.example:api com.example:base com.example:lib com.example:middle",
                    """
                            package com.example;

                            import com.example.api.Element;
                            import com.example.base.Base;
                            import java.util.List;

                            public class Lib {
                                public void newMethod(String name, List<? extends Base> bases) {
                                }

                                @Deprecated
                                public void oldMethod(List<Element> elements) {
                                    newMethod("", elements);
                                }
                            }
                            """
            );
        }

        @Test
        void argumentSupertypeInJdkOutsideJavaPackage() {
            rewriteRun(
                    classpath("com.example:api com.example:lib"),
                    api(java(
                            """
                                    package com.example.api;

                                    import org.xml.sax.helpers.DefaultHandler;

                                    public class Handler extends DefaultHandler {
                                    }
                                    """
                    )),
                    lib(
                            """
                                    package com.example;

                                    import com.example.api.Handler;

                                    public class Lib {
                                        public void newMethod(String name, Object handler) {
                                        }

                                        @Deprecated
                                        public void oldMethod(Handler handler) {
                                            newMethod("", handler);
                                        }
                                    }
                                    """
                    )
            );
        }

        private static Consumer<RecipeSpec> classpath(String expected) {
            return spec -> spec.dataTable(DeprecatedMethodDelegations.Row.class, rows -> assertThat(rows)
                    .singleElement()
                    .extracting(DeprecatedMethodDelegations.Row::getClasspath)
                    .isEqualTo(expected));
        }

        private static SourceSpecs api(SourceSpecs... sources) {
            return module("api", sources);
        }

        private static SourceSpecs module(String artifactId, SourceSpecs... sources) {
            return mavenProject(artifactId, pomXml(pom(artifactId)), srcMainJava(sources));
        }

        private void rewriteRunWithElementHierarchy(String expectedClasspath, @Language("java") String libSource) {
            rewriteRun(
                    classpath(expectedClasspath),
                    module("base", java(
                            """
                                    package com.example.base;

                                    public class Base {
                                    }
                                    """
                    )),
                    module("middle", java(
                            """
                                    package com.example.middle;

                                    import com.example.base.Base;

                                    public class Middle extends Base {
                                    }
                                    """
                    )),
                    api(java(
                            """
                                    package com.example.api;

                                    import com.example.middle.Middle;

                                    public class Element extends Middle {
                                    }
                                    """
                    )),
                    lib(libSource)
            );
        }

        private static SourceSpecs lib(@Language("java") String source) {
            return mavenProject("lib", pomXml(pom("lib")),
                    srcMainJava(java(source, source.replace("@Deprecated", "/*~~>*/@Deprecated"))));
        }

        private static String pom(String artifactId) {
            return """
                    <project>
                        <groupId>com.example</groupId>
                        <artifactId>%s</artifactId>
                        <version>1.2.0</version>
                    </project>
                    """.formatted(artifactId);
        }
    }

    @Nested
    class NoChange {

        @Test
        void nonDeprecatedMethod() {
            rewriteRun(
                    java(
                            """
                                    package com.example;

                                    public class Baz {
                                        public void newMethod(String s) {
                                        }

                                        public void oldMethod(String s) {
                                            newMethod(s);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void complexBody() {
            rewriteRun(
                    java(
                            """
                                    package com.example;

                                    public class Qux {
                                        public void newMethod(String s) {
                                        }

                                        @Deprecated
                                        public void oldMethod(String s) {
                                            System.out.println("logging");
                                            newMethod(s);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void delegationToOtherClass() {
            rewriteRun(
                    java(
                            """
                                    package com.example;

                                    public class External {
                                        @Deprecated
                                        public void oldMethod(String s) {
                                            System.out.println(s);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void privateDeprecatedMethod() {
            rewriteRun(
                    java(
                            """
                                    package com.example;

                                    public class Priv {
                                        public void newMethod(String s, int n) {
                                        }

                                        @Deprecated
                                        void oldMethod(String s) {
                                            newMethod(s, 0);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void packagePrivateClass() {
            rewriteRun(
                    java(
                            """
                                    package com.example;

                                    class Hidden {
                                        public void newMethod(String s, int n) {
                                        }

                                        @Deprecated
                                        public void oldMethod(String s) {
                                            newMethod(s, 0);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void delegationToPrivateConstructor() {
            rewriteRun(
                    java(
                            """
                                    package com.example;

                                    public class Ctor {
                                        private Ctor(String a, String b) {
                                        }

                                        @Deprecated
                                        public Ctor(String a) {
                                            this(a, null);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void replacementReferencingPrivateField() {
            rewriteRun(
                    java(
                            """
                                    package com.example;

                                    public class Field {
                                        private static final int DEFAULT = 0;

                                        public void newMethod(String s, int n) {
                                        }

                                        @Deprecated
                                        public void oldMethod(String s) {
                                            newMethod(s, DEFAULT);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void replacementWithUnqualifiedInstanceCall() {
            rewriteRun(
                    java(
                            """
                                    package com.example;

                                    import java.util.List;

                                    public class Inst {
                                        public List<String> getNames() {
                                            return null;
                                        }

                                        public void withNames(List<String> names, String extra) {
                                        }

                                        @Deprecated
                                        public void withName(String extra) {
                                            withNames(getNames(), extra);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void parameterUsedTwice() {
            rewriteRun(
                    java(
                            """
                                    package com.example;

                                    public class Twice {
                                        public void newMethod(String s, boolean empty) {
                                        }

                                        @Deprecated
                                        public void oldMethod(String s) {
                                            newMethod(s, s.isEmpty());
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void patternMatchingAnotherOverload() {
            rewriteRun(
                    spec -> spec.typeValidationOptions(TypeValidation.none()),
                    java(
                            """
                                    package com.example;

                                    public class Overloaded {
                                        public void newMethod(Missing m, int n) {
                                        }

                                        public void oldMethod(String s) {
                                        }

                                        @Deprecated
                                        public void oldMethod(Missing m) {
                                            newMethod(m, 0);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void patternOfTypeVariableMatchingAnotherOverload() {
            rewriteRun(
                    java(
                            """
                                    package com.example;

                                    public class Overloaded {
                                        public void newMethod(Object o, int n) {
                                        }

                                        public void oldMethod(String s) {
                                        }

                                        @Deprecated
                                        public <T> void oldMethod(T t) {
                                            newMethod(t, 0);
                                        }
                                    }
                                    """
                    )
            );
        }

        @Test
        void sources() {
            rewriteRun(
                    srcTestJava(
                            java(
                                    """
                                            package com.example;

                                            public class Fixture {
                                                public void newMethod(String s, int n) {
                                                }

                                                @Deprecated
                                                public void oldMethod(String s) {
                                                    newMethod(s, 0);
                                                }
                                            }
                                            """
                            )
                    )
            );
        }
    }
}
