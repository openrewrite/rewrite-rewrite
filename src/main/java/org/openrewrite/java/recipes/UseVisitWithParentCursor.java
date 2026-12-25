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

import lombok.Getter;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Preconditions;
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaParser;
import org.openrewrite.java.JavaTemplate;
import org.openrewrite.java.JavaVisitor;
import org.openrewrite.java.TypeMatcher;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.tree.Expression;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;

public class UseVisitWithParentCursor extends Recipe {

    @Getter
    final String displayName = "Use `visit` with parent cursor when calling from another visitor";

    @Getter
    final String description = "When calling another visitor from within a visitor, use the generic " +
            "`visit(tree, ctx, getCursor().getParentTreeCursor())` method instead of a specific " +
            "`visit*` method like `visitMethodInvocation`. The specific visit methods bypass the " +
            "visitor lifecycle, including cursor setup, pre/post visit hooks, and observer notifications.";

    private static final TypeMatcher TREE_VISITOR_MATCHER =
            new TypeMatcher("org.openrewrite.TreeVisitor", true);

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return Preconditions.check(
                new UsesType<>("org.openrewrite.TreeVisitor", true),
                new JavaVisitor<ExecutionContext>() {
                    private static final String IN_TREE_VISITOR = "IN_TREE_VISITOR";

                    @Override
                    public J visitClassDeclaration(J.ClassDeclaration classDecl, ExecutionContext ctx) {
                        if (TypeUtils.isAssignableTo("org.openrewrite.TreeVisitor", classDecl.getType())) {
                            getCursor().putMessage(IN_TREE_VISITOR, true);
                        }
                        return super.visitClassDeclaration(classDecl, ctx);
                    }

                    @Override
                    public J visitNewClass(J.NewClass newClass, ExecutionContext ctx) {
                        if (newClass.getBody() != null &&
                                TypeUtils.isAssignableTo("org.openrewrite.TreeVisitor", newClass.getType())) {
                            getCursor().putMessage(IN_TREE_VISITOR, true);
                        }
                        return super.visitNewClass(newClass, ctx);
                    }

                    @Override
                    public J visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                        J.MethodInvocation mi = (J.MethodInvocation) super.visitMethodInvocation(method, ctx);

                        // Method name must match visit[A-Z]* (not just "visit" or "visitNonNull")
                        String methodName = mi.getSimpleName();
                        if (!methodName.startsWith("visit") || methodName.length() <= 5 ||
                                !Character.isUpperCase(methodName.charAt(5)) ||
                                "visitNonNull".equals(methodName)) {
                            return mi;
                        }

                        // Must have exactly 2 arguments
                        if (mi.getArguments().size() != 2) {
                            return mi;
                        }

                        // Must be declared on a TreeVisitor subclass
                        if (mi.getMethodType() == null ||
                                !TREE_VISITOR_MATCHER.matches(mi.getMethodType().getDeclaringType())) {
                            return mi;
                        }

                        // First parameter must be a Tree subtype (excludes visitLeftPadded,
                        // visitRightPadded, visitContainer, visitSpace, visitType, visitMarker, etc.)
                        JavaType firstParamType = mi.getMethodType().getParameterTypes().get(0);
                        if (!TypeUtils.isAssignableTo("org.openrewrite.Tree", firstParamType)) {
                            return mi;
                        }

                        // Exclude super.visitXxx() and this.visitXxx() - normal delegation
                        Expression select = mi.getSelect();
                        if (select == null) {
                            return mi; // Unqualified call = implicit this
                        }
                        String selectName = select instanceof J.Identifier ? ((J.Identifier) select).getSimpleName() :
                                select instanceof J.FieldAccess ? ((J.FieldAccess) select).getSimpleName() : null;
                        if ("super".equals(selectName) || "this".equals(selectName)) {
                            return mi;
                        }

                        // Must be inside a TreeVisitor so getCursor() is available
                        if (getCursor().getNearestMessage(IN_TREE_VISITOR) == null) {
                            return mi;
                        }

                        // Determine if the called method is iso-style (return type matches first param type)
                        // and needs a cast since visit() returns Tree. Skip the cast when the parent
                        // is already a cast, or when the invocation's return value is discarded (i.e. it
                        // is a standalone statement) - a cast expression would not be a valid
                        // Java statement in that position.
                        Object parent = getCursor().dropParentUntil(p -> p instanceof J && !(p instanceof J.Parentheses)).getValue();
                        JavaType returnType = mi.getMethodType().getReturnType();
                        boolean needsCast = TypeUtils.isOfType(returnType, firstParamType) &&
                                returnType instanceof JavaType.FullyQualified &&
                                !(parent instanceof J.TypeCast) &&
                                !isStatementPosition(parent, method);

                        String templateStr;
                        String castTypeImport = null;
                        if (needsCast) {
                            JavaType.FullyQualified castType = (JavaType.FullyQualified) returnType;
                            String castTypeName = castType.getClassName();
                            // A nested type's class name starts with its outermost class, which is the one to import
                            while (castType.getOwningClass() != null) {
                                castType = castType.getOwningClass();
                            }
                            castTypeImport = castType.getFullyQualifiedName();
                            templateStr = "(" + castTypeName + ") #{any()}.visit(#{any()}, #{any()}, getCursor().getParentTreeCursor())";
                        } else {
                            templateStr = "#{any()}.visit(#{any()}, #{any()}, getCursor().getParentTreeCursor())";
                        }

                        // Replace visitXxx(tree, ctx) with visit(tree, ctx, getCursor().getParentTreeCursor())
                        JavaTemplate.Builder template = JavaTemplate.builder(templateStr)
                                .contextSensitive()
                                .javaParser(JavaParser.fromJavaVersion().classpath("rewrite-core", "rewrite-java"));
                        if (castTypeImport != null) {
                            template.imports(castTypeImport);
                            maybeAddImport(castTypeImport);
                        }
                        J result = template
                                .build()
                                .apply(getCursor(), mi.getCoordinates().replace(),
                                        mi.getSelect(), mi.getArguments().get(0), mi.getArguments().get(1));

                        // Fix up method type when the template can't resolve it
                        // (e.g. when the select is a locally-defined visitor class)
                        JavaType.Method originalMt = mi.getMethodType();
                        if (originalMt != null) {
                            JavaType.FullyQualified cursorType = JavaType.ShallowClass.build("org.openrewrite.Cursor");
                            JavaType.Method visitMt = originalMt
                                    .withName("visit")
                                    .withParameterNames(ListUtils.concat(originalMt.getParameterNames(), "parent"))
                                    .withParameterTypes(ListUtils.concat(originalMt.getParameterTypes(), cursorType));
                            return withVisitMethodType(result, visitMt);
                        }
                        return result;
                    }
                }
        );
    }

    private static boolean isStatementPosition(Object parent, J.MethodInvocation method) {
        if (parent instanceof J.Case) {
            return ((J.Case) parent).getStatements().contains(method);
        }
        return parent instanceof J.Block ||
                parent instanceof J.If ||
                parent instanceof J.If.Else ||
                parent instanceof J.WhileLoop ||
                parent instanceof J.DoWhileLoop ||
                parent instanceof J.ForLoop ||
                parent instanceof J.ForLoop.Control ||
                parent instanceof J.ForEachLoop ||
                parent instanceof J.Label;
    }

    @SuppressWarnings("unchecked")
    private static J withVisitMethodType(J j, JavaType.Method visitMt) {
        if (j instanceof J.Parentheses) {
            J.Parentheses<J> parens = (J.Parentheses<J>) j;
            return parens.withTree(withVisitMethodType(parens.getTree(), visitMt));
        }
        if (j instanceof J.TypeCast) {
            J.TypeCast cast = (J.TypeCast) j;
            return cast.withExpression((Expression) withVisitMethodType(cast.getExpression(), visitMt));
        }
        if (j instanceof J.MethodInvocation) {
            J.MethodInvocation visitMi = (J.MethodInvocation) j;
            return visitMi.withMethodType(visitMt)
                    .withName(visitMi.getName().withType(visitMt));
        }
        return j;
    }
}
