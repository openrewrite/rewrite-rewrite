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
import lombok.Value;
import org.jspecify.annotations.Nullable;
import org.openrewrite.Cursor;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.search.SemanticallyEqual;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JRightPadded;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.Statement;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.Collections.singletonList;

public class RemoveRedundantWithMethodType extends Recipe {

    static final MethodMatcher INVOCATION_WITH_METHOD_TYPE = new MethodMatcher("org.openrewrite.java.tree.J$MethodInvocation withMethodType(org.openrewrite.java.tree.JavaType$Method)");
    static final MethodMatcher DECLARATION_WITH_METHOD_TYPE = new MethodMatcher("org.openrewrite.java.tree.J$MethodDeclaration withMethodType(org.openrewrite.java.tree.JavaType$Method)");
    static final MethodMatcher INVOCATION_WITH_NAME = new MethodMatcher("org.openrewrite.java.tree.J$MethodInvocation withName(org.openrewrite.java.tree.J$Identifier)");
    static final MethodMatcher DECLARATION_WITH_NAME = new MethodMatcher("org.openrewrite.java.tree.J$MethodDeclaration withName(org.openrewrite.java.tree.J$Identifier)");
    private static final MethodMatcher INVOCATION_WITH = new MethodMatcher("org.openrewrite.java.tree.J$MethodInvocation with*(..)");
    private static final MethodMatcher DECLARATION_WITH = new MethodMatcher("org.openrewrite.java.tree.J$MethodDeclaration with*(..)");
    private static final MethodMatcher IDENTIFIER_WITH = new MethodMatcher("org.openrewrite.java.tree.J$Identifier with*(..)");
    private static final MethodMatcher METHOD_TYPE_WITH = new MethodMatcher("org.openrewrite.java.tree.JavaType$Method with*(..)");
    private static final MethodMatcher METHOD_TYPE_WITH_NAME = new MethodMatcher("org.openrewrite.java.tree.JavaType$Method withName(String)");
    private static final MethodMatcher INVOCATION_GET_METHOD_TYPE = new MethodMatcher("org.openrewrite.java.tree.J$MethodInvocation getMethodType()");
    private static final MethodMatcher DECLARATION_GET_METHOD_TYPE = new MethodMatcher("org.openrewrite.java.tree.J$MethodDeclaration getMethodType()");

    @Getter
    final String displayName = "Remove `withMethodType` after a rename that sets it";

    @Getter
    final String description = "`J.MethodInvocation.withName(Identifier)` makes the method type the one the new name carries, " +
            "so `m.withName(name.withSimpleName(s).withType(t)).withMethodType(t)` sets the same type twice. This removes the trailing " +
            "`withMethodType(t)` where that is provably so on every rewrite 8, which a Moderne CLI may run the recipe on whatever rewrite " +
            "it was compiled against: `t` renames the receiver's own method type to `s`, directly, through a local variable whose every " +
            "assignment does, or null-safely, as `m.getMethodType() == null ? null : m.getMethodType().withName(s)` or under an " +
            "`if (t != null)` check before the rename. It leaves `J.MethodDeclaration` alone, whose `withName` keeps the method type " +
            "only since rewrite 8.134.0. `FindTypeUtilsAdoptionCandidates` reports the renames it cannot prove.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                new UsesMethod<>(INVOCATION_WITH_METHOD_TYPE),
                new JavaVisitor<ExecutionContext>() {
                    @Override
                    public J visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                        boolean redundant = isRedundant(method, getCursor());
                        J j = super.visitMethodInvocation(method, ctx);
                        if (redundant && j instanceof J.MethodInvocation && ((J.MethodInvocation) j).getSelect() != null) {
                            J.MethodInvocation m = (J.MethodInvocation) j;
                            //noinspection DataFlowIssue
                            return m.getSelect().withPrefix(m.getPrefix());
                        }
                        return j instanceof J.MethodInvocation ? keepSpaceBeforeRemovedCall(method, (J.MethodInvocation) j) : j;
                    }
                });
    }

    /**
     * When the call this one is chained on was removed, as in {@code r.withName(n)\n.withMethodType(t).withArguments(a)},
     * give this call the space that came before the removed call's dot, so the chain keeps its line break.
     */
    private static J.MethodInvocation keepSpaceBeforeRemovedCall(J.MethodInvocation original, J.MethodInvocation visited) {
        if (!(original.getSelect() instanceof J.MethodInvocation)) {
            return visited;
        }
        JRightPadded<Expression> removedSelect = ((J.MethodInvocation) original.getSelect()).getPadding().getSelect();
        JRightPadded<Expression> select = visited.getPadding().getSelect();
        if (removedSelect == null || select == null || select.getElement().getId() != removedSelect.getElement().getId() ||
            !select.getAfter().isEmpty()) {
            return visited;
        }
        return visited.getPadding().withSelect(select.withAfter(removedSelect.getAfter()));
    }

    /**
     * A rename followed by a retype, {@code R.withName(N).withMethodType(T)}, with calls in between that touch neither.
     */
    @Value
    static class RenameThenRetype {
        J.MethodInvocation withName;
        Expression receiver;
        Expression methodType;
        NameChain name;

        static @Nullable RenameThenRetype of(J.MethodInvocation withMethodType) {
            boolean invocation = INVOCATION_WITH_METHOD_TYPE.matches(withMethodType);
            if (!invocation && !DECLARATION_WITH_METHOD_TYPE.matches(withMethodType)) {
                return null;
            }
            Expression select = withMethodType.getSelect();
            while (select instanceof J.MethodInvocation && isUntyped((J.MethodInvocation) select, invocation)) {
                select = ((J.MethodInvocation) select).getSelect();
            }
            if (!(select instanceof J.MethodInvocation)) {
                return null;
            }
            J.MethodInvocation withName = (J.MethodInvocation) select;
            if (!(invocation ? INVOCATION_WITH_NAME : DECLARATION_WITH_NAME).matches(withName) || withName.getSelect() == null) {
                return null;
            }
            NameChain name = NameChain.of(withName.getArguments().get(0));
            return name == null ? null : new RenameThenRetype(withName, withName.getSelect(), withMethodType.getArguments().get(0), name);
        }

        private static boolean isUntyped(J.MethodInvocation call, boolean invocation) {
            if (!(invocation ? INVOCATION_WITH : DECLARATION_WITH).matches(call)) {
                return false;
            }
            String name = call.getSimpleName();
            return !"withName".equals(name) && !"withMethodType".equals(name) && !"withType".equals(name) &&
                   !"withDeclaringType".equals(name) && !"withId".equals(name);
        }
    }

    /**
     * A chain of {@code J.Identifier} withers, with the simple name and type it sets, if any.
     */
    @Value
    static class NameChain {
        Expression base;

        @Nullable
        Expression simpleName;

        @Nullable
        Expression type;

        static @Nullable NameChain of(Expression name) {
            Expression simpleName = null;
            Expression type = null;
            Expression e = name;
            while (e instanceof J.MethodInvocation && IDENTIFIER_WITH.matches((J.MethodInvocation) e)) {
                J.MethodInvocation call = (J.MethodInvocation) e;
                switch (call.getSimpleName()) {
                    case "withSimpleName":
                        if (simpleName != null) {
                            return null;
                        }
                        simpleName = call.getArguments().get(0);
                        break;
                    case "withType":
                        if (type != null) {
                            return null;
                        }
                        type = call.getArguments().get(0);
                        break;
                    case "withPrefix":
                    case "withMarkers":
                    case "withAnnotations":
                    case "withFieldType":
                        break;
                    default:
                        return null;
                }
                e = call.getSelect();
            }
            return e == null ? null : new NameChain(e, simpleName, type);
        }
    }

    /**
     * Whether {@code withMethodType} sets the type that the {@code withName} before it already set.
     */
    static boolean isRedundant(J.MethodInvocation withMethodType, Cursor cursor) {
        // J.MethodDeclaration.withName leaves the method type alone in rewrite before 8.134.0, which older CLIs run
        if (!INVOCATION_WITH_METHOD_TYPE.matches(withMethodType)) {
            return false;
        }
        RenameThenRetype rename = RenameThenRetype.of(withMethodType);
        if (rename == null || rename.getName().getSimpleName() == null || rename.getName().getType() == null) {
            return false;
        }
        Expression newName = rename.getName().getSimpleName();
        Expression type = rename.getMethodType();
        if (!isPure(newName) || !isPure(type) || !SemanticallyEqual.areEqual(rename.getName().getType(), type)) {
            return false;
        }
        J.MethodDeclaration enclosing = cursor.firstEnclosing(J.MethodDeclaration.class);
        // An inline expression or a local variable each of whose values renames the receiver's method type to the new
        // name. So it is never null, and it is the method type it renames only when that already has the new name.
        // Then withName(..) sets it as the method type, or keeps the method type when it already is that type.
        // The receiver's method type is not null either, which every rewrite 8 needs to set it: before 8.134.0,
        // withName(..) leaves a missing method type missing.
        if (renamesMethodTypeOfReceiver(type, rename.getReceiver(), newName, enclosing, cursor)) {
            return true;
        }
        if (!(type instanceof J.Identifier) || !isLocalVariable((J.Identifier) type)) {
            return false;
        }
        if (enclosing == null || enclosing.getBody() == null) {
            return false;
        }
        Assignments assignments = Assignments.of(enclosing, ((J.Identifier) type).getSimpleName());
        if (assignments.getValues().isEmpty() || assignments.isAssignedInLambda()) {
            return false;
        }
        boolean allRename = true;
        for (Expression value : assignments.getValues()) {
            allRename &= renamesMethodTypeOfReceiver(value, rename.getReceiver(), newName, enclosing, cursor);
        }
        if (allRename) {
            return true;
        }
        if (assignments.getReassignments().isEmpty() && assignments.getInitializer() != null &&
            isNullSafeRename(assignments.getInitializer(), rename.getReceiver(), newName) &&
            receiverIsUnchangedBefore(rename.getReceiver(), enclosing, cursor)) {
            return true;
        }
        return startsAsMethodTypeOfReceiver(assignments, rename.getReceiver(), (J.Identifier) type, newName, enclosing, cursor) ||
               ReachingValue.renames((J.Identifier) type, rename.getReceiver(), newName, cursor);
    }

    /**
     * The value a local variable holds at the rename, found by walking back from the statement that holds the rename
     * through the statements before it in each enclosing block, to the nearest declaration or assignment of the
     * variable. Java does not let one local variable shadow another, so the first declaration found is the one in scope.
     */
    static class ReachingValue {
        @Nullable
        Expression value;

        /**
         * A rename of the variable under {@code if (t != null)} between the value and the rename, if any.
         */
        @Nullable
        Expression renamedUnderNullCheck;

        boolean receiverAssigned;

        /**
         * Whether the variable holds, at the rename, a method type named {@code newName} that is never null, or the
         * receiver's method type renamed to {@code newName}, which is null exactly when that is.
         */
        static boolean renames(J.Identifier type, Expression receiver, Expression newName, Cursor rename) {
            ReachingValue reaching = of(type.getSimpleName(), receiver, rename);
            if (reaching == null || reaching.value == null) {
                return false;
            }
            if (reaching.renamedUnderNullCheck == null &&
                renamesMethodTypeOfReceiver(reaching.value, receiver, newName, rename.firstEnclosing(J.MethodDeclaration.class), rename)) {
                return true;
            }
            boolean receiverUnchanged = receiver instanceof J.Identifier && isLocalVariable((J.Identifier) receiver) &&
                                        !reaching.receiverAssigned;
            if (!receiverUnchanged) {
                return false;
            }
            if (reaching.renamedUnderNullCheck == null) {
                return isNullSafeRename(reaching.value, receiver, newName);
            }
            return isMethodTypeOf(reaching.value, receiver) &&
                   RemoveRedundantWithMethodType.renames(reaching.renamedUnderNullCheck, newName);
        }

        private static @Nullable ReachingValue of(String variable, Expression receiver, Cursor rename) {
            String receiverName = receiver instanceof J.Identifier ? ((J.Identifier) receiver).getSimpleName() : null;
            ReachingValue reaching = new ReachingValue();
            J renameTree = rename.getValue();
            J holding = null;
            for (Cursor c = rename; c != null; c = c.getParent()) {
                Object v = c.getValue();
                if (v instanceof J.MethodDeclaration || v instanceof J.ClassDeclaration || v instanceof J.Lambda) {
                    return null;
                }
                if (v instanceof J.Block && holding != null) {
                    J.Block block = (J.Block) v;
                    int index = block.getStatements().indexOf(holding);
                    if (index < 0) {
                        return null;
                    }
                    // The statement holding the rename, or holding the statements already walked, must not assign the
                    // variable, and may assign the receiver only with a value that holds the rename
                    if (assignsOutside(holding, variable, null)) {
                        return null;
                    }
                    if (receiverName != null && assignsOutside(holding, receiverName, renameTree)) {
                        reaching.receiverAssigned = true;
                    }
                    for (int i = index - 1; i >= 0; i--) {
                        Statement statement = block.getStatements().get(i);
                        if (statement instanceof J.VariableDeclarations) {
                            for (J.VariableDeclarations.NamedVariable named : ((J.VariableDeclarations) statement).getVariables()) {
                                if (named.getSimpleName().equals(variable)) {
                                    reaching.value = named.getInitializer();
                                    return reaching;
                                }
                            }
                        }
                        if (statement instanceof J.Assignment && isNamedVariable(((J.Assignment) statement).getVariable(), variable)) {
                            if (receiverName != null && assignsOutside(((J.Assignment) statement).getAssignment(), receiverName, null)) {
                                reaching.receiverAssigned = true;
                            }
                            reaching.value = ((J.Assignment) statement).getAssignment();
                            return reaching;
                        }
                        Expression renamed = renameUnderNullCheck(statement, variable);
                        if (renamed != null && reaching.renamedUnderNullCheck == null) {
                            reaching.renamedUnderNullCheck = renamed;
                        } else if (renamed != null || assignsOutside(statement, variable, null)) {
                            return null;
                        }
                        if (receiverName != null && assignsOutside(statement, receiverName, null)) {
                            reaching.receiverAssigned = true;
                        }
                    }
                    // Leaving a loop body: another iteration could have changed either since the value was set
                    Object parent = c.getParentTreeCursor().getValue();
                    if (parent instanceof J.WhileLoop || parent instanceof J.DoWhileLoop ||
                        parent instanceof J.ForLoop || parent instanceof J.ForEachLoop) {
                        if (assignsOutside((J) parent, variable, null) ||
                            receiverName != null && assignsOutside((J) parent, receiverName, renameTree)) {
                            return null;
                        }
                    }
                }
                if (v instanceof J) {
                    holding = (J) v;
                }
            }
            return null;
        }

        /**
         * The value of {@code t = v} when the statement is {@code if (t != null) { ...; t = v; ... }} with no else, the
         * assignment is a statement of its body, and nothing else in it assigns the variable.
         */
        private static @Nullable Expression renameUnderNullCheck(Statement statement, String variable) {
            if (!(statement instanceof J.If) || ((J.If) statement).getElsePart() != null) {
                return null;
            }
            J.If iff = (J.If) statement;
            Expression condition = iff.getIfCondition().getTree();
            if (!(condition instanceof J.Binary) || ((J.Binary) condition).getOperator() != J.Binary.Type.NotEqual) {
                return null;
            }
            J.Binary check = (J.Binary) condition;
            if (!(isNamedVariable(check.getLeft(), variable) && isNullLiteral(check.getRight()) ||
                  isNamedVariable(check.getRight(), variable) && isNullLiteral(check.getLeft()))) {
                return null;
            }
            List<Statement> body = iff.getThenPart() instanceof J.Block ?
                    ((J.Block) iff.getThenPart()).getStatements() : singletonList(iff.getThenPart());
            Expression value = null;
            for (Statement s : body) {
                if (s instanceof J.Assignment && isNamedVariable(((J.Assignment) s).getVariable(), variable)) {
                    if (value != null || assignsOutside(((J.Assignment) s).getAssignment(), variable, null)) {
                        return null;
                    }
                    value = ((J.Assignment) s).getAssignment();
                } else if (assignsOutside(s, variable, null)) {
                    return null;
                }
            }
            return value;
        }

        private static boolean isNamedVariable(Expression e, String variable) {
            return e instanceof J.Identifier && ((J.Identifier) e).getSimpleName().equals(variable);
        }

        /**
         * Whether the tree assigns the variable anywhere, other than with a value that holds {@code except}.
         */
        private static boolean assignsOutside(J tree, String variable, @Nullable J except) {
            AtomicBoolean assigns = new AtomicBoolean();
            new JavaIsoVisitor<Integer>() {
                @Override
                public J.Assignment visitAssignment(J.Assignment assignment, Integer p) {
                    if (isNamedVariable(assignment.getVariable(), variable) &&
                        (except == null || !contains(assignment.getAssignment(), except))) {
                        assigns.set(true);
                    }
                    return super.visitAssignment(assignment, p);
                }
            }.visit(tree, 0);
            return assigns.get();
        }

        private static boolean contains(J tree, J target) {
            AtomicBoolean found = new AtomicBoolean();
            new JavaIsoVisitor<Integer>() {
                @Override
                public @Nullable J preVisit(J t, Integer p) {
                    if (t == target) {
                        found.set(true);
                        stopAfterPreVisit();
                    }
                    return t;
                }
            }.visit(tree, 0);
            return found.get();
        }
    }

    /**
     * {@code T t = r.getMethodType(); if (t != null) { t = t.withName(s); } r.withName(..withType(t)).withMethodType(t)}.
     * The variable is null exactly when the receiver's method type is, and is renamed otherwise.
     */
    private static boolean startsAsMethodTypeOfReceiver(Assignments assignments, Expression receiver, J.Identifier type,
                                                        Expression newName, J.MethodDeclaration enclosing, Cursor cursor) {
        if (!(receiver instanceof J.Identifier) || assignments.getInitializer() == null ||
            assignments.getReassignments().isEmpty()) {
            return false;
        }
        Expression initializer = assignments.getInitializer();
        if (!(initializer instanceof J.MethodInvocation) || !isGetMethodType((J.MethodInvocation) initializer) ||
            !SemanticallyEqual.areEqual(((J.MethodInvocation) initializer).getSelect(), receiver)) {
            return false;
        }
        for (Cursor reassignment : assignments.getReassignments()) {
            J.Assignment assignment = reassignment.getValue();
            if (!renames(assignment.getAssignment(), newName) || !isUnderNullCheckBefore(reassignment, type, cursor)) {
                return false;
            }
        }
        return receiverIsUnchangedBefore(receiver, enclosing, cursor);
    }

    /**
     * The receiver must be the same tree whose method type the variable was computed from:
     * the only assignment to it, if any, is the one that holds the rename.
     */
    private static boolean receiverIsUnchangedBefore(Expression receiver, J.MethodDeclaration enclosing, Cursor cursor) {
        if (!(receiver instanceof J.Identifier)) {
            return false;
        }
        Assignments receiverAssignments = Assignments.of(enclosing, ((J.Identifier) receiver).getSimpleName());
        for (Cursor reassignment : receiverAssignments.getReassignments()) {
            if (!isAncestor(reassignment, cursor)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Whether the expression renames the receiver's own method type to {@code newName}: a chain of {@code JavaType.Method}
     * withers that includes {@code withName(newName)}, on {@code r.getMethodType()} or on a local variable whose only value
     * that is, with the receiver unchanged since.
     */
    private static boolean renamesMethodTypeOfReceiver(@Nullable Expression value, Expression receiver, Expression newName,
                                                       J.@Nullable MethodDeclaration enclosing, Cursor cursor) {
        if (!renames(value, newName)) {
            return false;
        }
        Expression root = value;
        while (root instanceof J.MethodInvocation && METHOD_TYPE_WITH.matches((J.MethodInvocation) root)) {
            root = ((J.MethodInvocation) root).getSelect();
        }
        Expression base = receiver;
        while (base instanceof J.MethodInvocation && RenameThenRetype.isUntyped((J.MethodInvocation) base, true)) {
            base = ((J.MethodInvocation) base).getSelect();
        }
        if (base == null) {
            return false;
        }
        if (isMethodTypeOf(root, base)) {
            return enclosing == null || !(base instanceof J.Identifier) || receiverIsUnchangedBefore(base, enclosing, cursor);
        }
        if (!(root instanceof J.Identifier) || !isLocalVariable((J.Identifier) root) || enclosing == null ||
            enclosing.getBody() == null) {
            return false;
        }
        // It starts as the receiver's method type and is only ever renamed or otherwise changed through its own withers,
        // so where a wither on it doesn't fail, the receiver's method type wasn't null either
        String rootName = ((J.Identifier) root).getSimpleName();
        Assignments rootAssignments = Assignments.of(enclosing, rootName);
        if (rootAssignments.isAssignedInLambda() || !isMethodTypeOf(rootAssignments.getInitializer(), base)) {
            return false;
        }
        for (Cursor reassignment : rootAssignments.getReassignments()) {
            Expression assigned = ((J.Assignment) reassignment.getValue()).getAssignment();
            if (!(assigned instanceof J.MethodInvocation) || !METHOD_TYPE_WITH.matches((J.MethodInvocation) assigned)) {
                return false;
            }
            while (assigned instanceof J.MethodInvocation && METHOD_TYPE_WITH.matches((J.MethodInvocation) assigned)) {
                assigned = ((J.MethodInvocation) assigned).getSelect();
            }
            if (!(assigned instanceof J.Identifier) || !rootName.equals(((J.Identifier) assigned).getSimpleName())) {
                return false;
            }
        }
        return receiverIsUnchangedBefore(base, enclosing, cursor);
    }

    /**
     * {@code r.getMethodType() == null ? null : r.getMethodType().withName(s)}: null exactly when the receiver's method
     * type is, and that type renamed otherwise.
     */
    private static boolean isNullSafeRename(Expression value, Expression receiver, Expression newName) {
        if (!(value instanceof J.Ternary)) {
            return false;
        }
        J.Ternary ternary = (J.Ternary) value;
        if (!(ternary.getCondition() instanceof J.Binary) || !isNullLiteral(ternary.getTruePart())) {
            return false;
        }
        J.Binary condition = (J.Binary) ternary.getCondition();
        Expression checked = isNullLiteral(condition.getRight()) ? condition.getLeft() : condition.getRight();
        if (condition.getOperator() != J.Binary.Type.Equal || !isMethodTypeOf(checked, receiver) ||
            !renames(ternary.getFalsePart(), newName)) {
            return false;
        }
        Expression root = ternary.getFalsePart();
        while (root instanceof J.MethodInvocation && METHOD_TYPE_WITH.matches((J.MethodInvocation) root)) {
            root = ((J.MethodInvocation) root).getSelect();
        }
        return isMethodTypeOf(root, receiver);
    }

    private static boolean isMethodTypeOf(@Nullable Expression e, Expression receiver) {
        return e instanceof J.MethodInvocation && isGetMethodType((J.MethodInvocation) e) &&
               SemanticallyEqual.areEqual(((J.MethodInvocation) e).getSelect(), receiver);
    }

    /**
     * Whether the reassignment is the only statement guarded by {@code if (t != null)}, and that {@code if} is a statement of
     * a block that encloses the rename and comes before the statement holding the rename.
     */
    private static boolean isUnderNullCheckBefore(Cursor reassignment, J.Identifier type, Cursor rename) {
        Cursor parent = reassignment.getParentTreeCursor();
        if (parent.getValue() instanceof J.Block) {
            if (((J.Block) parent.getValue()).getStatements().size() != 1) {
                return false;
            }
            parent = parent.getParentTreeCursor();
        }
        if (!(parent.getValue() instanceof J.If)) {
            return false;
        }
        J.If iff = parent.getValue();
        if (iff.getElsePart() != null || !isNotNullCheck(iff.getIfCondition().getTree(), type)) {
            return false;
        }
        Cursor block = parent.getParentTreeCursor();
        if (!(block.getValue() instanceof J.Block)) {
            return false;
        }
        List<Statement> statements = ((J.Block) block.getValue()).getStatements();
        // The statement of that block which holds the rename is the last tree on the way up to it
        Object statement = null;
        for (Cursor c = rename; c != null; c = c.getParent()) {
            if (c.getValue() == block.getValue()) {
                int ifIndex = statements.indexOf(iff);
                return statement instanceof Statement && ifIndex >= 0 && ifIndex < statements.indexOf((Statement) statement);
            }
            if (c.getValue() instanceof J) {
                statement = c.getValue();
            }
        }
        return false;
    }

    private static boolean isNotNullCheck(Expression condition, J.Identifier variable) {
        if (!(condition instanceof J.Binary) || ((J.Binary) condition).getOperator() != J.Binary.Type.NotEqual) {
            return false;
        }
        J.Binary b = (J.Binary) condition;
        return isNamed(b.getLeft(), variable) && isNullLiteral(b.getRight()) ||
               isNamed(b.getRight(), variable) && isNullLiteral(b.getLeft());
    }

    private static boolean isNamed(Expression e, J.Identifier variable) {
        return e instanceof J.Identifier && ((J.Identifier) e).getSimpleName().equals(variable.getSimpleName());
    }

    private static boolean isNullLiteral(Expression e) {
        return e instanceof J.Literal && ((J.Literal) e).getValue() == null;
    }

    private static boolean isAncestor(Cursor ancestor, Cursor of) {
        for (Cursor c = of; c != null; c = c.getParent()) {
            if (c.getValue() == ancestor.getValue()) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether the expression is a chain of {@code JavaType.Method} withers that includes {@code withName(newName)}.
     */
    static boolean renames(@Nullable Expression e, Expression newName) {
        boolean renames = false;
        while (e instanceof J.MethodInvocation && METHOD_TYPE_WITH.matches((J.MethodInvocation) e)) {
            J.MethodInvocation call = (J.MethodInvocation) e;
            if (METHOD_TYPE_WITH_NAME.matches(call)) {
                if (!SemanticallyEqual.areEqual(call.getArguments().get(0), newName)) {
                    return false;
                }
                renames = true;
            }
            e = call.getSelect();
        }
        return renames;
    }

    /**
     * Literals, names, field accesses and chains of getters and withers on them, whose evaluation has no side effects
     * that dropping one of two evaluations could change.
     */
    private static boolean isPure(@Nullable Expression e) {
        if (e == null || e instanceof J.Literal || e instanceof J.Identifier) {
            return true;
        }
        if (e instanceof J.FieldAccess) {
            return isPure(((J.FieldAccess) e).getTarget());
        }
        if (e instanceof J.MethodInvocation) {
            J.MethodInvocation call = (J.MethodInvocation) e;
            if (!METHOD_TYPE_WITH.matches(call) && !isGetMethodType(call)) {
                return false;
            }
            for (Expression argument : call.getArguments()) {
                if (!(argument instanceof J.Empty) && !(argument instanceof J.Literal) &&
                    !(argument instanceof J.Identifier) && !(argument instanceof J.FieldAccess)) {
                    return false;
                }
            }
            return isPure(call.getSelect());
        }
        return false;
    }

    private static boolean isLocalVariable(J.Identifier identifier) {
        JavaType.Variable variable = identifier.getFieldType();
        return variable != null && variable.getOwner() instanceof JavaType.Method;
    }

    /**
     * The initializer and the assignments of a local variable within a method.
     */
    @Value
    static class Assignments {
        @Nullable
        Expression initializer;

        List<Cursor> reassignments;
        List<Expression> values;
        boolean assignedInLambda;

        static Assignments of(J.MethodDeclaration method, String name) {
            List<Expression> values = new ArrayList<>();
            List<Cursor> reassignments = new ArrayList<>();
            Expression[] initializer = new Expression[1];
            boolean[] inLambda = new boolean[1];
            new JavaIsoVisitor<Integer>() {
                @Override
                public J.VariableDeclarations.NamedVariable visitVariable(J.VariableDeclarations.NamedVariable variable, Integer p) {
                    if (variable.getSimpleName().equals(name) && variable.getInitializer() != null) {
                        initializer[0] = variable.getInitializer();
                        values.add(variable.getInitializer());
                    }
                    return super.visitVariable(variable, p);
                }

                @Override
                public J.Assignment visitAssignment(J.Assignment assignment, Integer p) {
                    if (assignment.getVariable() instanceof J.Identifier &&
                        ((J.Identifier) assignment.getVariable()).getSimpleName().equals(name)) {
                        reassignments.add(getCursor());
                        values.add(assignment.getAssignment());
                        if (getCursor().firstEnclosing(J.Lambda.class) != null) {
                            inLambda[0] = true;
                        }
                    }
                    return super.visitAssignment(assignment, p);
                }
            }.visit(method.getBody(), 0, new Cursor(new Cursor(null, Cursor.ROOT_VALUE), method));
            return new Assignments(initializer[0], reassignments, values, inLambda[0]);
        }
    }

    private static boolean isGetMethodType(J.MethodInvocation call) {
        return INVOCATION_GET_METHOD_TYPE.matches(call) || DECLARATION_GET_METHOD_TYPE.matches(call);
    }
}
