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

import lombok.Getter;
import org.jspecify.annotations.Nullable;
import org.openrewrite.Cursor;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.*;
import org.openrewrite.staticanalysis.java.JavaFileChecker;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.Collections.singletonList;

public class UseCaseLabels extends Recipe {

    private static final MethodMatcher GET_PATTERN = new MethodMatcher("org.openrewrite.java.tree.J$Case getPattern()");
    private static final MethodMatcher GET_EXPRESSIONS = new MethodMatcher("org.openrewrite.java.tree.J$Case getExpressions()");
    private static final MethodMatcher GET_CASE_LABELS = new MethodMatcher("org.openrewrite.java.tree.J$Case getCaseLabels()");
    private static final MethodMatcher STREAM = new MethodMatcher("java.util.Collection stream()", true);
    private static final MethodMatcher ANY_MATCH = new MethodMatcher("java.util.stream.Stream anyMatch(java.util.function.Predicate)");
    private static final MethodMatcher NONE_MATCH = new MethodMatcher("java.util.stream.Stream noneMatch(java.util.function.Predicate)");
    private static final String EXPRESSION = "org.openrewrite.java.tree.Expression";

    @Getter
    final String displayName = "Use `J.Case.getCaseLabels()`";

    @Getter
    final String description = "Replace the deprecated `J.Case.getPattern()` with `getCaseLabels().get(0)` where its result is checked " +
            "with `instanceof`, cast, or passed as an `Object`, and the deprecated `J.Case.getExpressions()` with `getCaseLabels()` " +
            "where its stream is searched with `anyMatch` or `noneMatch` for a type of `Expression`. " +
            "The deprecated methods leave out the type patterns that `getCaseLabels()` includes, so other calls are left alone.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                Preconditions.and(new JavaFileChecker<>(),
                        Preconditions.or(new UsesMethod<>(GET_PATTERN), new UsesMethod<>(GET_EXPRESSIONS))),
                new JavaIsoVisitor<ExecutionContext>() {
                    @Override
                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                        J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
                        if (GET_PATTERN.matches(mi) && mi.getSelect() != null && takesAnyTree(method)) {
                            return JavaTemplate.builder("#{any(org.openrewrite.java.tree.J.Case)}.getCaseLabels().get(0)")
                                    .javaParser(JavaParser.fromJavaVersion().classpathFromResources(ctx, "rewrite-core", "rewrite-java"))
                                    .build()
                                    .apply(getCursor(), mi.getCoordinates().replace(), mi.getSelect());
                        }
                        if (ANY_MATCH.matches(mi) || NONE_MATCH.matches(mi)) {
                            return searchCaseLabels(mi);
                        }
                        return mi;
                    }

                    // A type pattern is a case label the deprecated `getPattern()` skips, but only where a case has
                    // no other labels would it otherwise have thrown, so code that takes any tree keeps its meaning
                    private boolean takesAnyTree(J.MethodInvocation getPattern) {
                        Object parent = getCursor().getParentTreeCursor().getValue();
                        if (parent instanceof J.InstanceOf) {
                            return ((J.InstanceOf) parent).getExpression() == getPattern;
                        }
                        if (parent instanceof J.TypeCast) {
                            return ((J.TypeCast) parent).getExpression() == getPattern;
                        }
                        if (parent instanceof MethodCall) {
                            MethodCall call = (MethodCall) parent;
                            JavaType.Method methodType = call.getMethodType();
                            int index = call.getArguments().indexOf(getPattern);
                            if (methodType == null || index < 0) {
                                return false;
                            }
                            List<JavaType> parameterTypes = methodType.getParameterTypes();
                            JavaType parameterType = parameterTypes.get(Math.min(index, parameterTypes.size() - 1));
                            if (methodType.hasFlags(Flag.Varargs) && index >= parameterTypes.size() - 1 && parameterType instanceof JavaType.Array) {
                                parameterType = ((JavaType.Array) parameterType).getElemType();
                            }
                            return TypeUtils.isObject(parameterType);
                        }
                        return false;
                    }
                });
    }

    // Each label the deprecated `getExpressions()` skips is a type pattern, which is never an `Expression`, so a search for
    // a type of `Expression` finds the same labels among all of them
    private static J.MethodInvocation searchCaseLabels(J.MethodInvocation match) {
        if (!(match.getSelect() instanceof J.MethodInvocation) || !(match.getArguments().get(0) instanceof J.Lambda)) {
            return match;
        }
        J.MethodInvocation stream = (J.MethodInvocation) match.getSelect();
        if (!STREAM.matches(stream) || !(stream.getSelect() instanceof J.MethodInvocation) || !GET_EXPRESSIONS.matches(stream.getSelect())) {
            return match;
        }
        J.MethodInvocation getExpressions = (J.MethodInvocation) stream.getSelect();
        J.Lambda lambda = (J.Lambda) match.getArguments().get(0);
        JavaType.Method getCaseLabels = caseLabelsMethod(getExpressions.getMethodType());
        JavaType expression = elementType(getExpressions.getMethodType());
        JavaType j = getCaseLabels == null ? null : elementType(getCaseLabels);
        if (j == null || expression == null || !searchesForExpressionType(lambda)) {
            return match;
        }
        J.MethodInvocation caseLabels = getExpressions
                .withName(getExpressions.getName().withSimpleName("getCaseLabels").withType(getCaseLabels))
                .withMethodType(getCaseLabels);
        JavaType.Method streamOfLabels = (JavaType.Method) retype(stream.getMethodType(), expression, j);
        JavaType.Method matchLabel = (JavaType.Method) retype(match.getMethodType(), expression, j);
        return match
                .withSelect(stream
                        .withSelect(caseLabels)
                        .withName(stream.getName().withType(streamOfLabels))
                        .withMethodType(streamOfLabels))
                .withArguments(singletonList(retypeParameter(lambda, expression, j)))
                .withName(match.getName().withType(matchLabel))
                .withMethodType(matchLabel);
    }

    private static JavaType.@Nullable Method caseLabelsMethod(JavaType.@Nullable Method getExpressions) {
        if (getExpressions != null) {
            for (JavaType.Method method : getExpressions.getDeclaringType().getMethods()) {
                if (GET_CASE_LABELS.matches(method)) {
                    return method;
                }
            }
        }
        return null;
    }

    private static @Nullable JavaType elementType(JavaType.@Nullable Method method) {
        JavaType.Parameterized list = method == null ? null : TypeUtils.asParameterized(method.getReturnType());
        return list == null || list.getTypeParameters().size() != 1 ? null : list.getTypeParameters().get(0);
    }

    // Matches `label -> label instanceof X && ..`, where `X` is a type of `Expression`, and the body otherwise only
    // uses `label` cast to some type, which compiles the same for any tree
    private static boolean searchesForExpressionType(J.Lambda lambda) {
        if (lambda.getParameters().getParameters().size() != 1 || !(lambda.getParameters().getParameters().get(0) instanceof J.VariableDeclarations)) {
            return false;
        }
        J.VariableDeclarations parameter = (J.VariableDeclarations) lambda.getParameters().getParameters().get(0);
        if (parameter.getTypeExpression() != null) {
            return false;
        }
        String name = parameter.getVariables().get(0).getSimpleName();
        J condition = lambda.getBody();
        while (condition instanceof J.Binary && ((J.Binary) condition).getOperator() == J.Binary.Type.And) {
            condition = ((J.Binary) condition).getLeft();
        }
        if (!(condition instanceof J.InstanceOf)) {
            return false;
        }
        J.InstanceOf instanceOf = (J.InstanceOf) condition;
        if (!isParameter(instanceOf.getExpression(), name) || !(instanceOf.getClazz() instanceof TypeTree) ||
            !TypeUtils.isAssignableTo(EXPRESSION, ((TypeTree) instanceOf.getClazz()).getType())) {
            return false;
        }
        return !new JavaIsoVisitor<AtomicBoolean>() {
            @Override
            public J.Identifier visitIdentifier(J.Identifier identifier, AtomicBoolean otherUse) {
                if (identifier != instanceOf.getExpression() && isParameter(identifier, name) && !isFieldName(getCursor())) {
                    Object parent = getCursor().getParentTreeCursor().getValue();
                    if (!(parent instanceof J.TypeCast) || ((J.TypeCast) parent).getExpression() != identifier) {
                        otherUse.set(true);
                    }
                }
                return identifier;
            }
        }.reduce(lambda.getBody(), new AtomicBoolean()).get();
    }

    private static boolean isParameter(J tree, String name) {
        return tree instanceof J.Identifier && name.equals(((J.Identifier) tree).getSimpleName()) &&
               ((J.Identifier) tree).getFieldType() != null;
    }

    private static boolean isFieldName(Cursor identifier) {
        Object parent = identifier.getParentTreeCursor().getValue();
        return parent instanceof J.FieldAccess && ((J.FieldAccess) parent).getName() == identifier.getValue();
    }

    private static J.Lambda retypeParameter(J.Lambda lambda, JavaType expression, JavaType j) {
        String name = ((J.VariableDeclarations) lambda.getParameters().getParameters().get(0)).getVariables().get(0).getSimpleName();
        return (J.Lambda) new JavaIsoVisitor<Integer>() {
            @Override
            public J.Identifier visitIdentifier(J.Identifier identifier, Integer p) {
                JavaType.Variable fieldType = identifier.getFieldType();
                if (fieldType != null && isParameter(identifier, name) && !isFieldName(getCursor())) {
                    return identifier.withType(j).withFieldType(fieldType.withType(j));
                }
                return identifier;
            }

            @Override
            public J.VariableDeclarations.NamedVariable visitVariable(J.VariableDeclarations.NamedVariable namedVariable, Integer p) {
                J.VariableDeclarations.NamedVariable v = super.visitVariable(namedVariable, p);
                JavaType.Variable variableType = v.getVariableType();
                return variableType != null && name.equals(v.getSimpleName()) ? v.withVariableType(variableType.withType(j)) : v;
            }

            @Override
            public J.Lambda visitLambda(J.Lambda l, Integer p) {
                J.Lambda visited = super.visitLambda(l, p);
                return l == lambda ? visited.withType(retype(visited.getType(), expression, j)) : visited;
            }
        }.visitNonNull(lambda, 0);
    }

    private static @Nullable JavaType retype(@Nullable JavaType type, JavaType from, JavaType to) {
        if (type == null) {
            return null;
        }
        if (TypeUtils.isOfType(type, from)) {
            return to;
        }
        if (type instanceof JavaType.Parameterized) {
            JavaType.Parameterized parameterized = (JavaType.Parameterized) type;
            return parameterized.withTypeParameters(ListUtils.map(parameterized.getTypeParameters(), t -> retype(t, from, to)));
        }
        if (type instanceof JavaType.GenericTypeVariable) {
            JavaType.GenericTypeVariable variable = (JavaType.GenericTypeVariable) type;
            return variable.withBounds(ListUtils.map(variable.getBounds(), t -> retype(t, from, to)));
        }
        if (type instanceof JavaType.Method) {
            JavaType.Method method = (JavaType.Method) type;
            return method
                    .withDeclaringType((JavaType.FullyQualified) retype(method.getDeclaringType(), from, to))
                    .withReturnType(retype(method.getReturnType(), from, to))
                    .withParameterTypes(ListUtils.map(method.getParameterTypes(), t -> retype(t, from, to)));
        }
        return type;
    }
}
