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
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;

import java.util.Arrays;

import static org.openrewrite.java.recipes.RemoveRedundantWithMethodType.Assignments;

public class UseTypeUtilsIsFieldDeclaredBy extends Recipe {

    static final MethodMatcher IS_OF_CLASS_TYPE = new MethodMatcher("org.openrewrite.java.tree.TypeUtils isOfClassType(org.openrewrite.java.tree.JavaType, java.lang.String)");
    static final MethodMatcher GET_OWNER = new MethodMatcher("org.openrewrite.java.tree.JavaType$Variable getOwner()");
    private static final MethodMatcher GET_FIELD_TYPE = new MethodMatcher("org.openrewrite.java.tree.J$Identifier getFieldType()");
    private static final MethodMatcher FIELD_ACCESS_GET_NAME = new MethodMatcher("org.openrewrite.java.tree.J$FieldAccess getName()");
    private static final String TYPE_UTILS = "org.openrewrite.java.tree.TypeUtils";
    private static final String EXPRESSION = "org.openrewrite.java.tree.Expression";
    private static final String VARIABLE = "org.openrewrite.java.tree.JavaType$Variable";

    @Getter
    final String displayName = "Use `TypeUtils.isFieldDeclaredBy`";

    @Getter
    final String description = "Replace `TypeUtils.isOfClassType(fieldAccess.getName().getFieldType().getOwner(), fqn)` with " +
            "`TypeUtils.isFieldDeclaredBy(fieldAccess, fqn)`, also where a local variable holds that field type. " +
            "A field access records the class declaring the field as its owner, so the two agree on it; only a static import " +
            "records a subtype it names, where `isFieldDeclaredBy` still answers by the declaring class. " +
            "They differ on local variables and parameters, whose owner is a method: `isOfClassType` compares the method's " +
            "return type, and `isFieldDeclaredBy` says they are no field. So this only replaces checks whose variable is the " +
            "name of a field access, which is always a field. `FindTypeUtilsAdoptionCandidates` reports the other owner " +
            "checks, for a person to judge. A Moderne CLI runs recipes on the rewrite it bundles, so run this only on recipe modules " +
            "whose users have a CLI that bundles rewrite 8.134.0 or later: on an older one the call fails with `NoSuchMethodError`.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(Preconditions.and(new CompiledAgainstTypeUtilsHelpers(), new UsesMethod<>(IS_OF_CLASS_TYPE)), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation m = super.visitMethodInvocation(method, ctx);
                Expression field = provableField(method, getCursor());
                if (field == null || m.getMethodType() == null) {
                    return m;
                }
                boolean variable = TypeUtils.isOfClassType(field.getType(), VARIABLE);
                JavaType.Method isFieldDeclaredBy = isFieldDeclaredBy(m.getMethodType(), variable);
                return m.withName(m.getName().withSimpleName("isFieldDeclaredBy").withType(isFieldDeclaredBy))
                        .withArguments(Arrays.asList(field.withPrefix(m.getArguments().get(0).getPrefix()), m.getArguments().get(1)));
            }
        });
    }

    /**
     * For {@code isOfClassType(v.getOwner(), fqn)} whose {@code v} is provably a field, the argument for {@code isFieldDeclaredBy}:
     * the field access whose name {@code v} is, or the local variable holding it.
     */
    static @Nullable Expression provableField(J.MethodInvocation isOfClassType, Cursor cursor) {
        if (!IS_OF_CLASS_TYPE.matches(isOfClassType)) {
            return null;
        }
        Expression owner = isOfClassType.getArguments().get(0);
        if (!(owner instanceof J.MethodInvocation) || !GET_OWNER.matches((J.MethodInvocation) owner)) {
            return null;
        }
        Expression variable = ((J.MethodInvocation) owner).getSelect();
        Expression fieldAccess = fieldAccessOfName(variable);
        if (fieldAccess != null) {
            return fieldAccess;
        }
        // A local variable whose only value is the field type of a field access's name
        if (variable instanceof J.Identifier && ((J.Identifier) variable).getFieldType() != null &&
            ((J.Identifier) variable).getFieldType().getOwner() instanceof JavaType.Method) {
            J.MethodDeclaration enclosing = cursor.firstEnclosing(J.MethodDeclaration.class);
            if (enclosing != null && enclosing.getBody() != null) {
                Assignments assignments = Assignments.of(enclosing, ((J.Identifier) variable).getSimpleName());
                if (assignments.getReassignments().isEmpty() && assignments.getValues().size() == 1 &&
                    fieldAccessOfName(assignments.getInitializer()) != null) {
                    return variable;
                }
            }
        }
        return null;
    }

    /**
     * For {@code fa.getName().getFieldType()}, where {@code fa} is a {@code J.FieldAccess}, that {@code fa}.
     * The name of a field access is always a field.
     */
    private static @Nullable Expression fieldAccessOfName(@Nullable Expression e) {
        if (e instanceof J.MethodInvocation && GET_FIELD_TYPE.matches((J.MethodInvocation) e)) {
            Expression name = ((J.MethodInvocation) e).getSelect();
            if (name instanceof J.MethodInvocation && FIELD_ACCESS_GET_NAME.matches((J.MethodInvocation) name)) {
                return ((J.MethodInvocation) name).getSelect();
            }
        }
        return null;
    }

    /**
     * The type of the {@code isFieldDeclaredBy} overload, as {@code TypeUtils} declares it where the classpath has it.
     */
    private static JavaType.Method isFieldDeclaredBy(JavaType.Method isOfClassType, boolean variable) {
        String parameter = variable ? VARIABLE : EXPRESSION;
        JavaType.FullyQualified typeUtils = isOfClassType.getDeclaringType();
        for (JavaType.Method m : typeUtils.getMethods()) {
            if ("isFieldDeclaredBy".equals(m.getName()) && m.getParameterTypes().size() == 2 &&
                TypeUtils.isOfClassType(m.getParameterTypes().get(0), parameter)) {
                return m;
            }
        }
        // Compiled against a rewrite without `isFieldDeclaredBy`, the call has the type it will have once it has one
        return isOfClassType.withName("isFieldDeclaredBy")
                .withParameterNames(Arrays.asList(variable ? "variable" : "expression", "fqn"))
                .withParameterTypes(Arrays.asList(JavaType.ShallowClass.build(parameter), isOfClassType.getParameterTypes().get(1)));
    }
}
