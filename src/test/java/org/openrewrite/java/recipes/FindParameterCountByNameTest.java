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

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static org.openrewrite.java.Assertions.java;

class FindParameterCountByNameTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec
                .recipe(new FindParameterCountByName())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void findParameterCountByName() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.openrewrite.java.tree.JavaType;

                                class Overloads {
                                    boolean noArgs(JavaType.Method constructor) {
                                        return constructor.getParameterNames().isEmpty();
                                    }

                                    boolean sameArity(JavaType.Method method, JavaType.Method candidate) {
                                        return candidate.getParameterNames().size() == method.getParameterTypes().size();
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.JavaType;

                                class Overloads {
                                    boolean noArgs(JavaType.Method constructor) {
                                        return /*~~(Count parameters with `getParameterTypes()`. A method type can record fewer parameter names than it has parameters)~~>*/constructor.getParameterNames().isEmpty();
                                    }

                                    boolean sameArity(JavaType.Method method, JavaType.Method candidate) {
                                        return /*~~(Count parameters with `getParameterTypes()`. A method type can record fewer parameter names than it has parameters)~~>*/candidate.getParameterNames().size() == method.getParameterTypes().size();
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void namesUsedAsNames() {
        rewriteRun(
                //language=java
                java(
                        """
                                import org.openrewrite.internal.ListUtils;
                                import org.openrewrite.java.tree.JavaType;

                                import java.util.List;

                                class Names {
                                    List<String> names(JavaType.Method method) {
                                        String first = method.getParameterNames().get(0);
                                        return ListUtils.concat(method.getParameterNames(), first + method.getParameterTypes().size());
                                    }
                                }
                                """
                )
        );
    }
}
