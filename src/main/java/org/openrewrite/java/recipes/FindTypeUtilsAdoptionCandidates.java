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
import org.openrewrite.*;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.IsLikelyNotTest;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.*;
import org.openrewrite.marker.SearchResult;

import java.util.concurrent.atomic.AtomicBoolean;

import static org.openrewrite.java.recipes.RemoveRedundantWithMethodType.*;

public class FindTypeUtilsAdoptionCandidates extends Recipe {

    private static final MethodMatcher TYPE_COMPARISON = new MethodMatcher("org.openrewrite.java.tree.TypeUtils is*(..)");
    private static final MethodMatcher AS_FULLY_QUALIFIED = new MethodMatcher("org.openrewrite.java.tree.TypeUtils asFullyQualified(..)");
    private static final MethodMatcher FIND_OVERRIDDEN_METHOD = new MethodMatcher("org.openrewrite.java.tree.TypeUtils findOverriddenMethod(..)");
    private static final MethodMatcher FIND_DECLARED_METHOD = new MethodMatcher("org.openrewrite.java.tree.TypeUtils findDeclaredMethod(..)");
    private static final MethodMatcher GET_SUPERTYPE = new MethodMatcher("org.openrewrite.java.tree.JavaType$FullyQualified getSupertype()", true);
    private static final MethodMatcher GET_INTERFACES = new MethodMatcher("org.openrewrite.java.tree.JavaType$FullyQualified getInterfaces()", true);
    private static final MethodMatcher GET_METHODS = new MethodMatcher("org.openrewrite.java.tree.JavaType$FullyQualified getMethods()", true);

    transient TypeUtilsAdoptionCandidates candidates = new TypeUtilsAdoptionCandidates(this);

    @Getter
    final String displayName = "Find hand-written type checks that `TypeUtils` helpers replace";

    @Getter
    final String description = "Find recipe code that re-implements a `TypeUtils` helper or a type-keeping wither, " +
            "where no recipe can prove a replacement equivalent: checks of a variable's owner that `TypeUtils.isFieldDeclaredBy` makes, " +
            "loops that call `TypeUtils.findOverriddenMethod` to climb a hierarchy and walks over supertypes that look up methods, " +
            "which `TypeUtils.findOverriddenMethods` makes, and renames whose method type a `withMethodType` sets apart from `withName`. " +
            "`UseTypeUtilsIsFieldDeclaredBy` and `RemoveRedundantWithMethodType` change the cases they can prove, and this leaves those out.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                Preconditions.and(new IsLikelyNotTest().getVisitor(), new UsesType<>("org.openrewrite.java.tree..*", true)),
                new JavaIsoVisitor<ExecutionContext>() {
                    @Override
                    public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                        J.MethodInvocation m = super.visitMethodInvocation(method, ctx);
                        if (isFieldOwnerCheck(method) && UseTypeUtilsIsFieldDeclaredBy.provableField(method, getCursor()) == null) {
                            return found(m, "Field owner check", "TypeUtils.isFieldDeclaredBy(variable or expression, fqn)",
                                    "`isFieldDeclaredBy` is false for local variables and parameters, whose owner is a method, and matches the class exactly. " +
                                    "Confirm the variable is a field and the check means \"declared by exactly this class\".",
                                    "This checks by hand which class owns a field. Use `TypeUtils.isFieldDeclaredBy` instead, " +
                                    "as long as the variable is a field and the class has to match exactly.", ctx);
                        }
                        if (FIND_OVERRIDDEN_METHOD.matches(method) && isClimbing(method, getCursor())) {
                            return found(m, "Climbing findOverriddenMethod", "TypeUtils.findOverriddenMethods(method)",
                                    "`findOverriddenMethods` returns every overridden method across superclasses and interfaces, nearest first, " +
                                    "where one call at a time follows a single path. Confirm the loop wants all of them.",
                                    "This loop climbs to one overridden method at a time. If it needs all of them, use " +
                                    "`TypeUtils.findOverriddenMethods`, which also covers interfaces.", ctx);
                        }
                        RenameThenRetype rename = RenameThenRetype.of(method);
                        if (rename != null && !isRedundant(method, getCursor())) {
                            return found(m, "Rename then retype", "withName(name.withSimpleName(s).withType(t)) alone",
                                    "`withName` sets the method type that the name carries, or renames the current one. " +
                                    "Drop `withMethodType` where the type is the renamed method type, never null.",
                                    "`withName` already updates the method type. Drop `withMethodType` if its argument is " +
                                    "the renamed method type and never `null`.", ctx);
                        }
                        if (isRetypeThenStaleRename(method)) {
                            return found(m, "Retype then rename", "withName(..).withMethodType(t), or a name that carries t",
                                    "The name still carries the old method type, which `withName` takes in place of the one just set.",
                                    "The name still carries the old method type, so `withName` undoes `withMethodType`. " +
                                    "Call `withMethodType` last, or give the name the new type.", ctx);
                        }
                        return m;
                    }

                    @Override
                    public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, ExecutionContext ctx) {
                        J.MethodDeclaration md = super.visitMethodDeclaration(method, ctx);
                        if (method.getBody() != null && walksSupertypesLookingUpMethods(method)) {
                            return found(md, "Supertype walk that looks up methods", "TypeUtils.findOverriddenMethods(method)",
                                    "Only a walk that collects the methods a method overrides is replaceable. " +
                                    "`findOverriddenMethods` visits each supertype once and applies `findOverriddenMethod`'s visibility rules.",
                                    "This walks supertypes to look up methods. If it collects the methods that a method " +
                                    "overrides, use `TypeUtils.findOverriddenMethods` instead.", ctx);
                        }
                        return md;
                    }

                    private <J2 extends J> J2 found(J2 j, String pattern, String useInstead, String whatToCheck, String message, ExecutionContext ctx) {
                        JavaSourceFile cu = getCursor().firstEnclosingOrThrow(JavaSourceFile.class);
                        J.ClassDeclaration classDecl = getCursor().firstEnclosing(J.ClassDeclaration.class);
                        J.MethodDeclaration enclosing = j instanceof J.MethodDeclaration ? (J.MethodDeclaration) j :
                                getCursor().firstEnclosing(J.MethodDeclaration.class);
                        String code = j instanceof J.MethodDeclaration ?
                                ((J.MethodDeclaration) j).withBody(null).printTrimmed(getCursor().getParentOrThrow()) :
                                j.printTrimmed(getCursor().getParentOrThrow());
                        candidates.insertRow(ctx, new TypeUtilsAdoptionCandidates.Row(
                                cu.getSourcePath().toString(),
                                (classDecl == null ? "" : classDecl.getSimpleName()) + "#" + (enclosing == null ? "" : enclosing.getSimpleName()),
                                pattern,
                                useInstead,
                                whatToCheck,
                                code.length() > 300 ? code.substring(0, 300) : code));
                        return SearchResult.found(j, message);
                    }
                });
    }

    private static boolean isFieldOwnerCheck(J.MethodInvocation method) {
        if (!TYPE_COMPARISON.matches(method)) {
            return false;
        }
        for (Expression argument : method.getArguments()) {
            Expression e = Expression.unwrap(argument);
            if (e instanceof J.MethodInvocation && AS_FULLY_QUALIFIED.matches((J.MethodInvocation) e)) {
                e = Expression.unwrap(((J.MethodInvocation) e).getArguments().get(0));
            }
            if (e instanceof J.MethodInvocation && UseTypeUtilsIsFieldDeclaredBy.GET_OWNER.matches((J.MethodInvocation) e)) {
                return true;
            }
        }
        return false;
    }

    /**
     * A call in a loop whose argument names a variable that the loop assigns, so each call climbs from the last result.
     */
    private static boolean isClimbing(J.MethodInvocation findOverriddenMethod, Cursor cursor) {
        Expression argument = findOverriddenMethod.getArguments().get(0);
        while (argument instanceof J.MethodInvocation && ((J.MethodInvocation) argument).getSelect() != null) {
            argument = ((J.MethodInvocation) argument).getSelect();
        }
        if (!(argument instanceof J.Identifier)) {
            return false;
        }
        String name = ((J.Identifier) argument).getSimpleName();
        for (Cursor c = cursor.getParent(); c != null; c = c.getParent()) {
            Object value = c.getValue();
            if (value instanceof Loop) {
                return assigns((J) value, name);
            }
            if (value instanceof J.MethodDeclaration || value instanceof J.Lambda || value instanceof J.ClassDeclaration) {
                return false;
            }
        }
        return false;
    }

    private static boolean assigns(J tree, String name) {
        return new JavaIsoVisitor<AtomicBoolean>() {
            @Override
            public J.Assignment visitAssignment(J.Assignment assignment, AtomicBoolean found) {
                if (assignment.getVariable() instanceof J.Identifier &&
                    name.equals(((J.Identifier) assignment.getVariable()).getSimpleName())) {
                    found.set(true);
                }
                return super.visitAssignment(assignment, found);
            }
        }.reduce(tree, new AtomicBoolean()).get();
    }

    /**
     * {@code m.withMethodType(t).withName(m.getName().withSimpleName(s))}: a rename whose name has no new type.
     */
    private static boolean isRetypeThenStaleRename(J.MethodInvocation method) {
        if (!INVOCATION_WITH_NAME.matches(method) && !DECLARATION_WITH_NAME.matches(method)) {
            return false;
        }
        NameChain name = NameChain.of(method.getArguments().get(0));
        if (name == null || name.getType() != null) {
            return false;
        }
        Expression select = method.getSelect();
        return select instanceof J.MethodInvocation &&
               (INVOCATION_WITH_METHOD_TYPE.matches((J.MethodInvocation) select) ||
                DECLARATION_WITH_METHOD_TYPE.matches((J.MethodInvocation) select));
    }

    /**
     * A method that looks up methods and walks supertypes: it calls itself with a supertype, or loops over supertypes.
     */
    private static boolean walksSupertypesLookingUpMethods(J.MethodDeclaration declaration) {
        J.Block body = declaration.getBody();
        JavaType.Method self = declaration.getMethodType();
        AtomicBoolean walks = new AtomicBoolean();
        AtomicBoolean looksUp = new AtomicBoolean();
        new JavaIsoVisitor<Integer>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, Integer p) {
                if ((GET_SUPERTYPE.matches(method) || GET_INTERFACES.matches(method)) && isWalk(method, getCursor(), self)) {
                    walks.set(true);
                } else if (GET_METHODS.matches(method) || FIND_DECLARED_METHOD.matches(method)) {
                    looksUp.set(true);
                }
                return super.visitMethodInvocation(method, p);
            }

            @Override
            public J.MethodDeclaration visitMethodDeclaration(J.MethodDeclaration method, Integer p) {
                // A method of a nested class is reported on its own
                return method;
            }
        }.visit(body, 0, new Cursor(new Cursor(null, Cursor.ROOT_VALUE), declaration));
        return walks.get() && looksUp.get();
    }

    /**
     * A supertype passed to a recursive call of the method, iterated over, or assigned to a variable in a loop.
     */
    private static boolean isWalk(J.MethodInvocation getSupertypes, Cursor cursor, JavaType.@Nullable Method self) {
        for (Cursor c = cursor.getParent(); c != null; c = c.getParent()) {
            Object value = c.getValue();
            if (value instanceof J.MethodInvocation && self != null &&
                TypeUtils.isOfType(((J.MethodInvocation) value).getMethodType(), self)) {
                return true;
            }
            if (value instanceof J.ForEachLoop.Control ||
                value instanceof J.Assignment && cursor.firstEnclosing(Loop.class) != null) {
                return true;
            }
            if (value instanceof Statement && !(value instanceof J.MethodInvocation) && !(value instanceof J.Assignment)) {
                return false;
            }
        }
        return false;
    }
}
