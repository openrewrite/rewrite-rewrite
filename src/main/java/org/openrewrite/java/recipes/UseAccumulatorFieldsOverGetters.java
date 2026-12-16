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
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.StringUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.*;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.openrewrite.Tree.randomId;

@EqualsAndHashCode(callSuper = false)
@Value
public class UseAccumulatorFieldsOverGetters extends Recipe {

    private static final String SCANNING_RECIPE = "org.openrewrite.ScanningRecipe";
    private static final String GETTERS_BY_ACCUMULATOR = "GETTERS_BY_ACCUMULATOR";

    String displayName = "Use accumulator fields over Lombok getters";

    String description = "Within a `ScanningRecipe` that declares its own accumulator class, read the accumulator's fields " +
            "directly rather than through the getters Lombok's `@Value`, `@Data` or `@Getter` generate for them, as the " +
            "recipe class can read these fields even when they are private. Calls to getters written out by hand, overridden " +
            "in a subclass, or configured through `@Getter` arguments such as `lazy`, are left as they are.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(Preconditions.and(new UsesType<>(SCANNING_RECIPE, false), new UsesType<>("lombok.*", false)), new JavaVisitor<ExecutionContext>() {
            @Override
            public J visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                if (getCursor().getParentTreeCursor().getValue() instanceof JavaSourceFile) {
                    Map<String, Map<String, JavaType.Variable>> gettersByAccumulator = gettersByAccumulator(classDecl);
                    if (gettersByAccumulator.isEmpty()) {
                        return classDecl;
                    }
                    getCursor().putMessage(GETTERS_BY_ACCUMULATOR, gettersByAccumulator);
                }
                return super.visitClassDeclaration(classDecl, ctx);
            }

            @Override
            public J visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation m = (J.MethodInvocation) super.visitMethodInvocation(method, ctx);
                Expression select = m.getSelect();
                JavaType.Method methodType = m.getMethodType();
                Map<String, Map<String, JavaType.Variable>> gettersByAccumulator = getCursor().getNearestMessage(GETTERS_BY_ACCUMULATOR);
                if (gettersByAccumulator == null || select == null || methodType == null ||
                    !(select.getType() instanceof JavaType.FullyQualified)) {
                    return m;
                }
                // Private fields are not inherited, so the target has to be of the accumulator class itself
                String accumulator = ((JavaType.FullyQualified) select.getType()).getFullyQualifiedName();
                Map<String, JavaType.Variable> getters = gettersByAccumulator.get(accumulator);
                if (getters == null || !TypeUtils.isOfClassType(methodType.getDeclaringType(), accumulator)) {
                    return m;
                }
                JavaType.Variable field = getters.get(m.getSimpleName());
                if (field == null) {
                    return m;
                }
                return new J.FieldAccess(
                        randomId(),
                        m.getPrefix(),
                        m.getMarkers(),
                        select,
                        JLeftPadded.build(m.getName().withSimpleName(field.getName()).withType(m.getType()).withFieldType(field))
                                .withBefore(m.getPadding().getSelect().getAfter()),
                        m.getType());
            }

            private Map<String, Map<String, JavaType.Variable>> gettersByAccumulator(J.ClassDeclaration outermost) {
                Map<String, J.ClassDeclaration> classes = new JavaIsoVisitor<Map<String, J.ClassDeclaration>>() {
                    @Override
                    public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, Map<String, J.ClassDeclaration> classes) {
                        if (classDecl.getType() != null) {
                            classes.put(classDecl.getType().getFullyQualifiedName(), classDecl);
                        }
                        return super.visitClassDeclaration(classDecl, classes);
                    }
                }.reduce(outermost, new HashMap<>());

                Map<String, Map<String, JavaType.Variable>> gettersByAccumulator = new HashMap<>();
                for (J.ClassDeclaration classDecl : classes.values()) {
                    String accumulator = accumulatorType(classDecl.getType());
                    if (accumulator != null && classes.containsKey(accumulator)) {
                        Map<String, JavaType.Variable> getters = lombokGetters(classes.get(accumulator));
                        for (J.ClassDeclaration subclass : classes.values()) {
                            if (subclass != classes.get(accumulator) && TypeUtils.isAssignableTo(accumulator, subclass.getType())) {
                                getters.keySet().removeAll(declaredMethods(subclass));
                            }
                        }
                        if (!getters.isEmpty()) {
                            gettersByAccumulator.put(accumulator, getters);
                        }
                    }
                }
                return gettersByAccumulator;
            }

            // No need to look for Lombok annotations: a getter the accumulator declares, but not in its source, is generated
            private Map<String, JavaType.Variable> lombokGetters(J.ClassDeclaration accumulator) {
                Set<String> declaredMethods = declaredMethods(accumulator);
                Map<String, JavaType.Variable> getters = new HashMap<>();
                for (Statement statement : accumulator.getBody().getStatements()) {
                    if (!(statement instanceof J.VariableDeclarations)) {
                        continue;
                    }
                    J.VariableDeclarations field = (J.VariableDeclarations) statement;
                    if (field.hasModifier(J.Modifier.Type.Static)) {
                        continue;
                    }
                    // Arguments may make the getter lazy, wrapping the value it computes once, or suppress it, where the type
                    // attribution may still credit the accumulator with an inherited getter of that name
                    if (field.getLeadingAnnotations().stream().anyMatch(UseAccumulatorFieldsOverGetters::configuresGetter)) {
                        continue;
                    }
                    for (J.VariableDeclarations.NamedVariable variable : field.getVariables()) {
                        String getter = getterName(variable.getSimpleName(), field.getType() == JavaType.Primitive.Boolean);
                        if (variable.getVariableType() != null && !declaredMethods.contains(getter)) {
                            getters.put(getter, variable.getVariableType());
                        }
                    }
                }
                return getters;
            }
        });
    }

    private static Set<String> declaredMethods(J.ClassDeclaration classDecl) {
        Set<String> declaredMethods = new HashSet<>();
        for (Statement statement : classDecl.getBody().getStatements()) {
            if (statement instanceof J.MethodDeclaration) {
                declaredMethods.add(((J.MethodDeclaration) statement).getSimpleName());
            }
        }
        return declaredMethods;
    }

    private static @Nullable String accumulatorType(JavaType.@Nullable FullyQualified type) {
        for (JavaType.FullyQualified t = type; t != null; t = t.getSupertype()) {
            if (t instanceof JavaType.Parameterized && SCANNING_RECIPE.equals(t.getFullyQualifiedName())) {
                JavaType accumulator = ((JavaType.Parameterized) t).getTypeParameters().get(0);
                return accumulator instanceof JavaType.FullyQualified ? ((JavaType.FullyQualified) accumulator).getFullyQualifiedName() : null;
            }
        }
        return null;
    }

    private static boolean configuresGetter(J.Annotation annotation) {
        return TypeUtils.isOfClassType(annotation.getType(), "lombok.Getter") &&
               annotation.getArguments() != null && !(annotation.getArguments().get(0) instanceof J.Empty);
    }

    private static String getterName(String fieldName, boolean primitiveBoolean) {
        if (!primitiveBoolean) {
            return "get" + StringUtils.capitalize(fieldName);
        }
        if (fieldName.length() > 2 && fieldName.startsWith("is") && Character.isUpperCase(fieldName.charAt(2))) {
            return fieldName;
        }
        return "is" + StringUtils.capitalize(fieldName);
    }
}
