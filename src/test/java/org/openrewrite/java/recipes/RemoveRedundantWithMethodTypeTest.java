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
import org.openrewrite.java.marker.JavaSourceSet;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;

import static java.util.Collections.emptyList;
import static java.util.Collections.singletonMap;
import static org.openrewrite.Tree.randomId;
import static org.openrewrite.java.Assertions.java;

class RemoveRedundantWithMethodTypeTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec.recipe(new RemoveRedundantWithMethodType())
                .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @DocumentExample
    @Test
    void renamedInvocation() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation mi) {
                                        JavaType.Method type = mi.getMethodType().withName("getTimeToLive");
                                        return mi.withName(mi.getName().withSimpleName("getTimeToLive").withType(type))
                                                .withMethodType(type);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation mi) {
                                        JavaType.Method type = mi.getMethodType().withName("getTimeToLive");
                                        return mi.withName(mi.getName().withSimpleName("getTimeToLive").withType(type));
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void typeRenamedFromAnotherMethodType() {
        // Where mi has no method type, rewrite before 8.134.0 leaves it without one, so withMethodType(type) is needed there
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation mi, JavaType.Method mt) {
                                        JavaType.Method type = mt.withName("getTimeToLive");
                                        return mi.withName(mi.getName().withSimpleName("getTimeToLive").withType(type))
                                                .withMethodType(type);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void callAfterTheRetypeKeepsTheLineBreak() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.Expression;
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                import java.util.List;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m, List<Expression> args) {
                                        JavaType.Method type = m.getMethodType().withName("maxTotalToolCalls");
                                        return m.withName(m.getName().withSimpleName("maxTotalToolCalls").withType(type))
                                                .withMethodType(type).withArguments(args);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.Expression;
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                import java.util.List;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m, List<Expression> args) {
                                        JavaType.Method type = m.getMethodType().withName("maxTotalToolCalls");
                                        return m.withName(m.getName().withSimpleName("maxTotalToolCalls").withType(type))
                                                .withArguments(args);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void sameNameDeclaredInEachBranchAndReceiverAssignedElsewhere() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation method, boolean error) {
                                        J.MethodInvocation m = method.withPrefix(method.getPrefix());
                                        if (error) {
                                            JavaType.Method mt = m.getMethodType() == null ? null : m.getMethodType().withName("error");
                                            m = m.withName(m.getName().withSimpleName("error").withType(mt))
                                                    .withMethodType(mt);
                                        } else {
                                            JavaType.Method mt = m.getMethodType() == null ? null : m.getMethodType().withName("warn");
                                            m = m.withName(m.getName().withSimpleName("warn").withType(mt))
                                                    .withMethodType(mt);
                                        }
                                        return m;
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation method, boolean error) {
                                        J.MethodInvocation m = method.withPrefix(method.getPrefix());
                                        if (error) {
                                            JavaType.Method mt = m.getMethodType() == null ? null : m.getMethodType().withName("error");
                                            m = m.withName(m.getName().withSimpleName("error").withType(mt));
                                        } else {
                                            JavaType.Method mt = m.getMethodType() == null ? null : m.getMethodType().withName("warn");
                                            m = m.withName(m.getName().withSimpleName("warn").withType(mt));
                                        }
                                        return m;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void renamedInTheStatementBefore() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation getter, String name) {
                                        JavaType.Method getterType = getter.getMethodType();
                                        if (getterType != null && getterType.getParameterTypes().isEmpty()) {
                                            getterType = getterType.withName(name).withReturnType(JavaType.Primitive.Int);
                                            getter = getter.withName(getter.getName().withSimpleName(name).withType(getterType))
                                                    .withMethodType(getterType);
                                        }
                                        return getter;
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation getter, String name) {
                                        JavaType.Method getterType = getter.getMethodType();
                                        if (getterType != null && getterType.getParameterTypes().isEmpty()) {
                                            getterType = getterType.withName(name).withReturnType(JavaType.Primitive.Int);
                                            getter = getter.withName(getter.getName().withSimpleName(name).withType(getterType));
                                        }
                                        return getter;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void renamedWithOtherStatementsUnderNullCheck() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation mi, String newName) {
                                        JavaType.Method methodType = mi.getMethodType();
                                        if (methodType != null) {
                                            JavaType returnType = methodType.getReturnType();
                                            methodType = methodType
                                                    .withName(newName)
                                                    .withReturnType(returnType);
                                        }
                                        return mi.withName(mi.getName().withSimpleName(newName).withType(methodType))
                                                .withMethodType(methodType);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation mi, String newName) {
                                        JavaType.Method methodType = mi.getMethodType();
                                        if (methodType != null) {
                                            JavaType returnType = methodType.getReturnType();
                                            methodType = methodType
                                                    .withName(newName)
                                                    .withReturnType(returnType);
                                        }
                                        return mi.withName(mi.getName().withSimpleName(newName).withType(methodType));
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void receiverReassignedAfterTheNullSafeType() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m, J.MethodInvocation other) {
                                        JavaType.Method mt = m.getMethodType() == null ? null : m.getMethodType().withName("error");
                                        m = other;
                                        return m.withName(m.getName().withSimpleName("error").withType(mt)).withMethodType(mt);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void variableAssignedAgainInALoop() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                import java.util.List;

                                class Rename {
                                    void rename(List<J.MethodInvocation> calls) {
                                        JavaType.Method mt = calls.get(0).getMethodType().withName("error");
                                        for (J.MethodInvocation m : calls) {
                                            m.withName(m.getName().withSimpleName("error").withType(mt)).withMethodType(mt);
                                            mt = null;
                                        }
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void nullCheckWithAnElse() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m, JavaType.Method fallback) {
                                        JavaType.Method mt = m.getMethodType();
                                        if (mt != null) {
                                            mt = mt.withName("error");
                                        } else {
                                            mt = fallback;
                                        }
                                        return m.withName(m.getName().withSimpleName("error").withType(mt)).withMethodType(mt);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void declarationIsLeftAlone() {
        // J.MethodDeclaration.withName keeps the method type only since rewrite 8.134.0, and older CLIs run older rewrite
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;

                                class Rename {
                                    J.MethodDeclaration rename(J.MethodDeclaration md) {
                                        return md.withName(md.getName().withSimpleName("myAddSuppressed").withType(md.getMethodType().withName("myAddSuppressed")))
                                                .withMethodType(md.getMethodType().withName("myAddSuppressed"));
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void renamedUnderNullCheck() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation method, String newName) {
                                        J.MethodInvocation m = method;
                                        JavaType.Method type = m.getMethodType();
                                        if (type != null) {
                                            type = type.withName(newName);
                                        }
                                        m = m.withName(m.getName().withSimpleName(newName).withType(type))
                                                .withMethodType(type);
                                        return m;
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation method, String newName) {
                                        J.MethodInvocation m = method;
                                        JavaType.Method type = m.getMethodType();
                                        if (type != null) {
                                            type = type.withName(newName);
                                        }
                                        m = m.withName(m.getName().withSimpleName(newName).withType(type));
                                        return m;
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void nullSafeRename() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m) {
                                        JavaType.Method mt = m.getMethodType() == null ? null : m.getMethodType().withName("warn");
                                        return m.withName(m.getName().withSimpleName("warn").withType(mt)).withMethodType(mt);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m) {
                                        JavaType.Method mt = m.getMethodType() == null ? null : m.getMethodType().withName("warn");
                                        return m.withName(m.getName().withSimpleName("warn").withType(mt));
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void nullSafeRenameOfAnotherTree() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m, J.MethodInvocation other) {
                                        JavaType.Method mt = other.getMethodType() == null ? null : other.getMethodType().withName("warn");
                                        return m.withName(m.getName().withSimpleName("warn").withType(mt)).withMethodType(mt);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void untypedCallsInBetween() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.Expression;
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                import java.util.List;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation mi, List<Expression> arguments) {
                                        JavaType.Method newMethodType = mi.getMethodType().withName("getFirst").withParameterTypes(null);
                                        return mi.withName(mi.getName().withSimpleName("getFirst").withType(newMethodType))
                                                .withArguments(arguments)
                                                .withMethodType(newMethodType);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.Expression;
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                import java.util.List;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation mi, List<Expression> arguments) {
                                        JavaType.Method newMethodType = mi.getMethodType().withName("getFirst").withParameterTypes(null);
                                        return mi.withName(mi.getName().withSimpleName("getFirst").withType(newMethodType))
                                                .withArguments(arguments);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void typeFromAHelperIsNotProvablyRenamed() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m, String newName) {
                                        JavaType.Method type = m.getMethodType();
                                        if (type != null) {
                                            type = renamed(type, newName);
                                        }
                                        return m.withName(m.getName().withSimpleName(newName).withType(type)).withMethodType(type);
                                    }

                                    JavaType.Method renamed(JavaType.Method type, String newName) {
                                        return type.withName(newName);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void typeRenamedToAnotherName() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m, JavaType.Method mt) {
                                        JavaType.Method type = mt.withName("other");
                                        return m.withName(m.getName().withSimpleName("getFirst").withType(type)).withMethodType(type);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void typeThatCouldBeNull() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m, JavaType.Method type) {
                                        return m.withName(m.getName().withSimpleName("getFirst").withType(type)).withMethodType(type);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void renameOnlyUnderAnotherCondition() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m, String newName, boolean rename) {
                                        JavaType.Method type = m.getMethodType();
                                        if (rename) {
                                            type = type.withName(newName);
                                        }
                                        return m.withName(m.getName().withSimpleName(newName).withType(type)).withMethodType(type);
                                    }
                                }
                                """
                )
        );
    }

    @Test
    void compiledAgainstAnOlderRewrite() {
        rewriteRun(
                java(
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m) {
                                        JavaType.Method mt = m.getMethodType() == null ? null : m.getMethodType().withName("error");
                                        return m.withName(m.getName().withSimpleName("error").withType(mt)).withMethodType(mt);
                                    }
                                }
                                """,
                        """
                                import org.openrewrite.java.tree.J;
                                import org.openrewrite.java.tree.JavaType;

                                class Rename {
                                    J.MethodInvocation rename(J.MethodInvocation m) {
                                        JavaType.Method mt = m.getMethodType() == null ? null : m.getMethodType().withName("error");
                                        return m.withName(m.getName().withSimpleName("error").withType(mt));
                                    }
                                }
                                """,
                        // Every rewrite 8 keeps an invocation's method type in withName
                        spec -> spec.markers(sourceSet("8.125.2"))
                )
        );
    }

    private static JavaSourceSet sourceSet(String rewriteVersion) {
        return new JavaSourceSet(randomId(), "main", emptyList(),
                singletonMap("org.openrewrite:rewrite-java:" + rewriteVersion, emptyList()));
    }
}
