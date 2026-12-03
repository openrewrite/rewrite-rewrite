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
import org.openrewrite.ScanningRecipe;
import org.openrewrite.Tree;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.MethodMatcher;
import org.openrewrite.java.internal.template.Substitutions;
import org.openrewrite.java.marker.JavaSourceSet;
import org.openrewrite.java.search.UsesMethod;
import org.openrewrite.java.search.UsesType;
import org.openrewrite.java.service.ImportService;
import org.openrewrite.java.tree.*;
import org.openrewrite.marker.Markers;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

import static java.util.Collections.*;
import static java.util.Objects.requireNonNull;
import static org.openrewrite.Tree.randomId;

@EqualsAndHashCode(callSuper = false)
@Value
public class UseDataTableRowsByClass extends ScanningRecipe<Set<String>> {

    private static final String DATA_TABLE = "org.openrewrite.DataTable";

    private static final MethodMatcher GET_ROWS_BY_NAME = new MethodMatcher("org.openrewrite.RecipeRun getDataTableRows(java.lang.String, ..)");
    private static final MethodMatcher GET_ROWS_BY_CLASS = new MethodMatcher("org.openrewrite.RecipeRun getDataTableRows(java.lang.Class)");
    private static final MethodMatcher GET_ROWS_BY_CLASS_AND_GROUP = new MethodMatcher("org.openrewrite.RecipeRun getDataTableRows(java.lang.Class, java.lang.String)");
    private static final MethodMatcher STORE_GET_ROWS_BY_NAME = new MethodMatcher("org.openrewrite.DataTableStore getRows(java.lang.String, java.lang.String)", true);
    private static final MethodMatcher STORE_GET_ROWS_BY_CLASS = new MethodMatcher("org.openrewrite.DataTableStore getRows(java.lang.Class)");
    private static final MethodMatcher STORE_GET_ROWS_BY_CLASS_AND_GROUP = new MethodMatcher("org.openrewrite.DataTableStore getRows(java.lang.Class, java.lang.String)");
    private static final MethodMatcher CLASS_GET_NAME = new MethodMatcher("java.lang.Class getName()");
    // Leaves out nested classes, named with a `$`, whose class literal would need their outer class
    private static final Pattern TOP_LEVEL_CLASS_NAME = Pattern.compile("(\\p{javaJavaIdentifierStart}\\p{javaJavaIdentifierPart}*\\.)+\\p{javaJavaIdentifierStart}[\\p{javaJavaIdentifierPart}&&[^$]]*");

    String displayName = "Get data table rows by class";

    String description = "Replace calls to the deprecated `RecipeRun.getDataTableRows(String)` and `RecipeRun.getDataTableRows(String, String)` " +
            "with their type-safe `getDataTableRows(Class)` and `getDataTableRows(Class, String)` counterparts, " +
            "and calls to the deprecated `DataTableStore.getRows(String, String)` with `getRows(Class)` and `getRows(Class, String)`, " +
            "where the data table name is a class name literal or the `getName()` of a data table class.";

    @Override
    public Set<String> getInitialValue(ExecutionContext ctx) {
        return new HashSet<>();
    }

    // Data tables declared in the repository, which a class name literal may name without the class being in use
    @Override
    public TreeVisitor<?, ExecutionContext> getScanner(Set<String> dataTables) {
        return Preconditions.check(new UsesType<>(DATA_TABLE, false), new TreeVisitor<Tree, ExecutionContext>() {
            @Override
            public Tree preVisit(Tree tree, ExecutionContext ctx) {
                stopAfterPreVisit();
                if (tree instanceof JavaSourceFile) {
                    for (J.ClassDeclaration classDeclaration : ((JavaSourceFile) tree).getClasses()) {
                        JavaType.FullyQualified type = classDeclaration.getType();
                        if (type != null && TypeUtils.isAssignableTo(DATA_TABLE, type)) {
                            dataTables.add(type.getFullyQualifiedName());
                        }
                    }
                }
                return tree;
            }
        });
    }

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor(Set<String> dataTables) {
        return Preconditions.check(Preconditions.or(new UsesMethod<>(GET_ROWS_BY_NAME), new UsesMethod<>(STORE_GET_ROWS_BY_NAME)), new JavaIsoVisitor<ExecutionContext>() {
            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                J.MethodInvocation mi = super.visitMethodInvocation(method, ctx);
                boolean store = STORE_GET_ROWS_BY_NAME.matches(mi);
                if (!store && !GET_ROWS_BY_NAME.matches(mi)) {
                    return mi;
                }
                JavaType.Method byName = requireNonNull(mi.getMethodType());
                List<Expression> arguments = mi.getArguments();
                boolean defaultGroup = arguments.size() == 2 && J.Literal.isLiteralValue(arguments.get(1), null);
                boolean byClassOnly = defaultGroup || arguments.size() == 1;
                JavaType.Method generic = overloadTakingClass(byName.getDeclaringType(), store ?
                        (byClassOnly ? STORE_GET_ROWS_BY_CLASS : STORE_GET_ROWS_BY_CLASS_AND_GROUP) :
                        (byClassOnly ? GET_ROWS_BY_CLASS : GET_ROWS_BY_CLASS_AND_GROUP));
                if (generic == null) {
                    return mi;
                }
                JavaType.FullyQualified classType = ((JavaType.Parameterized) generic.getParameterTypes().get(0)).getType();
                Expression dataTableClass = dataTableClass(arguments.get(0), classType);
                if (dataTableClass == null) {
                    return mi;
                }
                JavaType row = rowType(dataTableClass.getType(), byName.getReturnType(), store && takesTypedRows());
                JavaType.Method byClass = row == null ? null : instantiate(generic, row);
                if (byClass == null) {
                    return mi;
                }

                doAfterVisit(service(ImportService.class).shortenFullyQualifiedTypeReferencesIn(dataTableClass));
                return mi
                        .withArguments(defaultGroup ?
                                singletonList(dataTableClass) :
                                ListUtils.mapFirst(arguments, name -> dataTableClass))
                        .withMethodType(byClass);
            }

            // `getRows(String, String)` gives a `Stream<?>`, which only takes the typed rows where it isn't assigned or
            // cast to a stream of another type
            private boolean takesTypedRows() {
                Object parent = getCursor().getParentTreeCursor().getValue();
                if (parent instanceof J.MethodInvocation) {
                    return ((J.MethodInvocation) parent).getSelect() == getCursor().getValue();
                }
                if (parent instanceof J.VariableDeclarations.NamedVariable) {
                    J.VariableDeclarations declarations = getCursor().getParentTreeCursor().getParentTreeCursor().getValue();
                    TypeTree typeExpression = declarations.getTypeExpression();
                    if (typeExpression instanceof J.ParameterizedType) {
                        List<Expression> typeParameters = ((J.ParameterizedType) typeExpression).getTypeParameters();
                        return typeParameters != null && typeParameters.size() == 1 &&
                                typeParameters.get(0) instanceof J.Wildcard &&
                                ((J.Wildcard) typeParameters.get(0)).getBound() == null;
                    }
                }
                return false;
            }

            private @Nullable Expression dataTableClass(Expression name, JavaType.FullyQualified classType) {
                if (CLASS_GET_NAME.matches(name)) {
                    return requireNonNull(((J.MethodInvocation) name).getSelect()).withPrefix(name.getPrefix());
                } else if (name instanceof J.Literal && ((J.Literal) name).getValue() instanceof String) {
                    String fqn = (String) ((J.Literal) name).getValue();
                    JavaType.FullyQualified dataTable = TOP_LEVEL_CLASS_NAME.matcher(fqn).matches() ? knownType(fqn) : null;
                    if (dataTable != null) {
                        JavaType.Parameterized classOfDataTable = new JavaType.Parameterized(null, classType, singletonList(dataTable));
                        J.FieldAccess qualifiedName = TypeTree.build(fqn);
                        return new J.FieldAccess(
                                randomId(),
                                name.getPrefix(),
                                name.getMarkers(),
                                qualifiedName.withType(dataTable).withName(qualifiedName.getName().withType(dataTable)),
                                JLeftPadded.build(new J.Identifier(randomId(), Space.EMPTY, Markers.EMPTY, emptyList(), "class", classOfDataTable, null)),
                                classOfDataTable);
                    }
                }
                return null;
            }

            // Null for a name no class has, which a class literal wouldn't compile with
            private JavaType.@Nullable FullyQualified knownType(String fqn) {
                JavaSourceFile sourceFile = getCursor().firstEnclosingOrThrow(JavaSourceFile.class);
                for (JavaType type : sourceFile.getTypesInUse().getTypesInUse()) {
                    if (type instanceof JavaType.Class && fqn.equals(((JavaType.Class) type).getFullyQualifiedName())) {
                        return (JavaType.Class) type;
                    }
                }
                if (dataTables.contains(fqn) || onClasspath(sourceFile, fqn)) {
                    return JavaType.ShallowClass.build(fqn);
                }
                return null;
            }

            private boolean onClasspath(JavaSourceFile sourceFile, String fqn) {
                for (JavaType.FullyQualified type : sourceFile.getMarkers().findFirst(JavaSourceSet.class)
                        .map(JavaSourceSet::getClasspath).orElse(emptyList())) {
                    if (fqn.equals(type.getFullyQualifiedName())) {
                        return true;
                    }
                }
                return false;
            }
        });
    }

    // A store implementation inherits the overloads taking a class from `DataTableStore`
    private static JavaType.@Nullable Method overloadTakingClass(JavaType.@Nullable FullyQualified type, MethodMatcher overload) {
        if (type == null) {
            return null;
        }
        for (JavaType.Method method : type.getMethods()) {
            if (overload.matches(method)) {
                return method;
            }
        }
        for (JavaType.FullyQualified anInterface : type.getInterfaces()) {
            JavaType.Method method = overloadTakingClass(anInterface, overload);
            if (method != null) {
                return method;
            }
        }
        return overloadTakingClass(type.getSupertype(), overload);
    }

    // Null when the class isn't known to be of a data table, or the rows go to a list or stream of another type than
    // the data table's, either of which the call by class wouldn't compile with
    private static @Nullable JavaType rowType(@Nullable JavaType classOfDataTable, @Nullable JavaType rowsByName, boolean takesAnyRows) {
        JavaType.Parameterized classOf = TypeUtils.asParameterized(classOfDataTable);
        if (classOf == null) {
            return null;
        }
        JavaType dataTable = classOf.getTypeParameters().get(0);
        if (dataTable instanceof JavaType.GenericTypeVariable) {
            List<JavaType> bounds = ((JavaType.GenericTypeVariable) dataTable).getBounds();
            dataTable = bounds.size() == 1 ? bounds.get(0) : null;
        }
        JavaType.Parameterized rows = TypeUtils.asParameterized(rowsByName);
        JavaType inferred = rows == null ? null : rows.getTypeParameters().get(0);
        boolean anyRows = isUnboundedWildcard(inferred);
        if (anyRows && !takesAnyRows) {
            return null;
        }
        JavaType.Parameterized dataTableOfRow = Substitutions.asSupertype(dataTable, DATA_TABLE);
        if (dataTableOfRow == null) {
            // A class named only in a string isn't among the types of the source file to give its supertypes
            return dataTable instanceof JavaType.ShallowClass ? inferred : null;
        }
        JavaType declared = dataTableOfRow.getTypeParameters().get(0);
        return inferred == null || anyRows || TypeUtils.isObject(inferred) || TypeUtils.isOfType(inferred, declared) ? declared : null;
    }

    private static boolean isUnboundedWildcard(@Nullable JavaType type) {
        return type instanceof JavaType.GenericTypeVariable && "?".equals(((JavaType.GenericTypeVariable) type).getName()) &&
                ((JavaType.GenericTypeVariable) type).getBounds().isEmpty();
    }

    // The parser gives the call the method type with the row type substituted for `E`
    private static JavaType.@Nullable Method instantiate(JavaType.Method generic, JavaType row) {
        Map<String, JavaType> rowForE = singletonMap(generic.getDeclaredFormalTypeNames().get(0), row);
        JavaType classOfDataTable = Substitutions.withArguments(generic.getParameterTypes().get(0), rowForE);
        JavaType rows = Substitutions.withArguments(requireNonNull(generic.getReturnType()), rowForE);
        if (classOfDataTable == null || rows == null) {
            return null;
        }
        return generic
                .withDeclaredFormalTypeNames(new String[0])
                .withParameterTypes(ListUtils.mapFirst(generic.getParameterTypes(), p -> classOfDataTable))
                .withReturnType(rows);
    }
}
