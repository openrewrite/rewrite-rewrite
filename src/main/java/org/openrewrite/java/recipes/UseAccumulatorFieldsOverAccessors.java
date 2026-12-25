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
import org.openrewrite.marker.Markers;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.openrewrite.Tree.randomId;

@EqualsAndHashCode(callSuper = false)
@Value
public class UseAccumulatorFieldsOverAccessors extends Recipe {

    private static final String SCANNING_RECIPE = "org.openrewrite.ScanningRecipe";
    private static final String ACCESSORS_BY_ACCUMULATOR = "ACCESSORS_BY_ACCUMULATOR";

    String displayName = "Use accumulator fields over Lombok getters and setters";

    String description = "Within a `ScanningRecipe` that declares its own accumulator class, read and assign the accumulator's " +
            "fields directly rather than through the getters and setters Lombok's `@Value`, `@Data`, `@Getter` or `@Setter` " +
            "generate for them, as the recipe class can reach these fields even when they are private. Calls to accessors " +
            "written out by hand, overridden in a subclass, or configured through annotation arguments such as `lazy`, and " +
            "setter calls whose result is used, are left as they are.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(Preconditions.and(new UsesType<>(SCANNING_RECIPE, false), new UsesType<>("lombok.*", false)), new JavaVisitor<ExecutionContext>() {
            @Override
            public J visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                if (getCursor().getParentTreeCursor().getValue() instanceof JavaSourceFile) {
                    Map<String, Map<String, JavaType.Variable>> accessorsByAccumulator = accessorsByAccumulator(classDecl);
                    if (accessorsByAccumulator.isEmpty()) {
                        return classDecl;
                    }
                    getCursor().putMessage(ACCESSORS_BY_ACCUMULATOR, accessorsByAccumulator);
                }
                return super.visitClassDeclaration(classDecl, ctx);
            }

            @Override
            public J visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation m = (J.MethodInvocation) super.visitMethodInvocation(method, ctx);
                Expression select = m.getSelect();
                JavaType.Method methodType = m.getMethodType();
                JavaType.FullyQualified selectType = select == null ? null : TypeUtils.asFullyQualified(select.getType());
                if (selectType == null || methodType == null) {
                    return m;
                }
                Map<String, Map<String, JavaType.Variable>> accessorsByAccumulator = getCursor().getNearestMessage(ACCESSORS_BY_ACCUMULATOR);
                if (accessorsByAccumulator == null) {
                    return m;
                }
                // Private fields are not inherited, so the target has to be of the accumulator class itself
                String accumulator = selectType.getFullyQualifiedName();
                Map<String, JavaType.Variable> accessors = accessorsByAccumulator.get(accumulator);
                if (accessors == null || !TypeUtils.isOfClassType(methodType.getDeclaringType(), accumulator)) {
                    return m;
                }
                JavaType.Variable field = accessors.get(m.getSimpleName());
                if (field == null) {
                    return m;
                }
                if (!m.getSimpleName().startsWith("set")) {
                    return fieldAccess(m, select, field, m.getType()).withPrefix(m.getPrefix()).withMarkers(m.getMarkers());
                }
                // An assignment has the value, not the accumulator a chained setter returns, so only replace a setter call
                // whose result is not used
                if (!(getCursor().getParentTreeCursor().getValue() instanceof J.Block)) {
                    return m;
                }
                JavaType type = methodType.getParameterTypes().get(0);
                return new J.Assignment(
                        randomId(),
                        m.getPrefix(),
                        m.getMarkers(),
                        fieldAccess(m, select, field, type),
                        JLeftPadded.<Expression>build(m.getArguments().get(0).withPrefix(Space.SINGLE_SPACE)).withBefore(Space.SINGLE_SPACE),
                        type);
            }

            private J.FieldAccess fieldAccess(J.MethodInvocation m, Expression select, JavaType.Variable field, @Nullable JavaType type) {
                return new J.FieldAccess(
                        randomId(),
                        Space.EMPTY,
                        Markers.EMPTY,
                        select,
                        JLeftPadded.build(m.getName().withSimpleName(field.getName()).withType(type).withFieldType(field))
                                .withBefore(m.getPadding().getSelect().getAfter()),
                        type);
            }
        });
    }

    private static Map<String, Map<String, JavaType.Variable>> accessorsByAccumulator(J.ClassDeclaration outermost) {
        Map<String, J.ClassDeclaration> classes = new JavaIsoVisitor<Map<String, J.ClassDeclaration>>() {
            @Override
            public J.ClassDeclaration visitClassDeclaration(J.ClassDeclaration classDecl, Map<String, J.ClassDeclaration> classes) {
                if (classDecl.getType() != null) {
                    classes.put(classDecl.getType().getFullyQualifiedName(), classDecl);
                }
                return super.visitClassDeclaration(classDecl, classes);
            }
        }.reduce(outermost, new HashMap<>());

        Map<String, Map<String, JavaType.Variable>> accessorsByAccumulator = new HashMap<>();
        for (J.ClassDeclaration classDecl : classes.values()) {
            String accumulator = accumulatorType(classDecl.getType());
            J.ClassDeclaration accumulatorDecl = accumulator == null ? null : classes.get(accumulator);
            if (accumulatorDecl == null) {
                continue;
            }
            Map<String, JavaType.Variable> accessors = lombokAccessors(accumulatorDecl);
            // Accessors written out by hand, in the accumulator or a subclass overriding a generated one, may do more than
            // read or assign the field
            for (J.ClassDeclaration subclass : classes.values()) {
                if (TypeUtils.isAssignableTo(accumulator, subclass.getType())) {
                    accessors.keySet().removeAll(declaredMethods(subclass));
                }
            }
            if (!accessors.isEmpty()) {
                accessorsByAccumulator.put(accumulator, accessors);
            }
        }
        return accessorsByAccumulator;
    }

    // No need to look for Lombok annotations: an accessor the accumulator declares, but not in its source, is generated
    private static Map<String, JavaType.Variable> lombokAccessors(J.ClassDeclaration accumulator) {
        Map<String, JavaType.Variable> accessors = new HashMap<>();
        for (Statement statement : accumulator.getBody().getStatements()) {
            if (!(statement instanceof J.VariableDeclarations)) {
                continue;
            }
            J.VariableDeclarations field = (J.VariableDeclarations) statement;
            if (field.hasModifier(J.Modifier.Type.Static)) {
                continue;
            }
            // Arguments may make a getter lazy, wrapping the value it computes once, or suppress an accessor, where the
            // type attribution may still credit the accumulator with an inherited accessor of that name
            boolean getter = !configures(field, "lombok.Getter");
            boolean setter = !configures(field, "lombok.Setter");
            for (J.VariableDeclarations.NamedVariable variable : field.getVariables()) {
                JavaType.Variable type = variable.getVariableType();
                if (type == null) {
                    continue;
                }
                String property = property(variable.getSimpleName(), field.getType() == JavaType.Primitive.Boolean);
                if (getter) {
                    accessors.put((field.getType() == JavaType.Primitive.Boolean ? "is" : "get") + property, type);
                }
                if (setter) {
                    accessors.put("set" + property, type);
                }
            }
        }
        return accessors;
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

    private static boolean configures(J.VariableDeclarations field, String accessorAnnotation) {
        for (J.Annotation annotation : field.getLeadingAnnotations()) {
            if (TypeUtils.isOfClassType(annotation.getType(), accessorAnnotation) &&
                    annotation.getArguments() != null && !(annotation.getArguments().get(0) instanceof J.Empty)) {
                return true;
            }
        }
        return false;
    }

    // The capitalized name Lombok gives the accessors of a field, without the `is` of a primitive `boolean` field like `isRoot`
    private static String property(String fieldName, boolean primitiveBoolean) {
        if (primitiveBoolean && fieldName.length() > 2 && fieldName.startsWith("is") && Character.isUpperCase(fieldName.charAt(2))) {
            return fieldName.substring(2);
        }
        return StringUtils.capitalize(fieldName);
    }
}
