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

class UseTypeUtilsIsFieldDeclaredByTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new UseTypeUtilsIsFieldDeclaredBy())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void ownerOfAFieldAccess() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.TypeUtils;

                                class Check {
                                    boolean isTimeUnit(J.FieldAccess fa) {
                                        return TypeUtils.isOfClassType(fa.getName().getFieldType().getOwner(), "java.util.concurrent.TimeUnit");
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.TypeUtils;

                                class Check {
                                    boolean isTimeUnit(J.FieldAccess fa) {
                                        return TypeUtils.isFieldDeclaredBy(fa, "java.util.concurrent.TimeUnit");
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void localVariableHoldingTheFieldTypeOfAFieldAccess() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;
                                import org.openrewrite.java.tree.TypeUtils;

                                class Check {
                                    static final String UTF_8 = "java.nio.charset.StandardCharsets";

                                    boolean isCharset(J.FieldAccess fa) {
                                        JavaType.Variable fieldType = fa.getName().getFieldType();
                                        return fieldType != null && TypeUtils.isOfClassType(fieldType.getOwner(), UTF_8);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;
                                import org.openrewrite.java.tree.TypeUtils;

                                class Check {
                                    static final String UTF_8 = "java.nio.charset.StandardCharsets";

                                    boolean isCharset(J.FieldAccess fa) {
                                        JavaType.Variable fieldType = fa.getName().getFieldType();
                                        return fieldType != null && TypeUtils.isFieldDeclaredBy(fieldType, UTF_8);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void identifierMayBeALocalVariable() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.TypeUtils;

                                class Check {
                                    boolean isTimeUnit(J.Identifier i) {
                                        return i.getFieldType() != null && TypeUtils.isOfClassType(i.getFieldType().getOwner(), "java.util.concurrent.TimeUnit");
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void reassignedLocalVariable() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;
                                import org.openrewrite.java.tree.TypeUtils;

                                class Check {
                                    boolean isTimeUnit(J.FieldAccess fa, J.Identifier i) {
                                        JavaType.Variable v = fa.getName().getFieldType();
                                        if (v == null) {
                                            v = i.getFieldType();
                                        }
                                        return v != null && TypeUtils.isOfClassType(v.getOwner(), "java.util.concurrent.TimeUnit");
                                    }
                                }
                                """
                )
        );
    }
}
