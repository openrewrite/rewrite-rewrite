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

import org.jspecify.annotations.Nullable;
import org.openrewrite.ExecutionContext;
import org.openrewrite.Tree;
import org.openrewrite.TreeVisitor;
import org.openrewrite.java.marker.JavaSourceSet;
import org.openrewrite.java.tree.JavaSourceFile;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.marker.SearchResult;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds source files compiled against a rewrite whose {@code withName} keeps the method type in sync and whose
 * {@code TypeUtils} has {@code isFieldDeclaredBy}, as since 8.134.0. Code compiled against an older rewrite, which some recipe
 * modules pin, needs its {@code withMethodType} calls and can't call {@code isFieldDeclaredBy}.
 * <p>
 * The types the file uses say so directly: {@code J.MethodDeclaration} declares {@code methodTypeForName} and
 * {@code TypeUtils} declares {@code isFieldDeclaredBy} since then. Otherwise the version of {@code rewrite-java} on the source
 * set's classpath does. A file with neither, such as one parsed without its build, counts as compiled against one.
 */
class CompiledAgainstTypeUtilsHelpers extends TreeVisitor<Tree, ExecutionContext> {
    private static final int[] FIRST_VERSION = {8, 134, 0};
    private static final Pattern VERSION = Pattern.compile("^(\\d{1,9})(?:\\.(\\d{1,9}))?(?:\\.(\\d{1,9}))?");

    @Override
    public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
        if (tree instanceof JavaSourceFile && hasHelpers((JavaSourceFile) tree)) {
            return SearchResult.found(tree);
        }
        return tree;
    }

    static boolean hasHelpers(JavaSourceFile sourceFile) {
        boolean fromTypes = false;
        for (JavaType type : sourceFile.getTypesInUse().getTypesInUse()) {
            if (type instanceof JavaType.FullyQualified) {
                String member = memberSince((JavaType.FullyQualified) type);
                // A type without its members, as a shallow one, says nothing either way
                if (member != null && !((JavaType.FullyQualified) type).getMethods().isEmpty()) {
                    if (!declares((JavaType.FullyQualified) type, member)) {
                        return false;
                    }
                    fromTypes = true;
                }
            }
        }
        if (fromTypes) {
            return true;
        }
        JavaSourceSet sourceSet = sourceFile.getMarkers().findFirst(JavaSourceSet.class).orElse(null);
        if (sourceSet != null) {
            for (String gav : sourceSet.getGavToTypes().keySet()) {
                if (gav.startsWith("org.openrewrite:rewrite-java:")) {
                    return atLeastFirstVersion(gav.substring("org.openrewrite:rewrite-java:".length()));
                }
            }
        }
        return true;
    }

    private static @Nullable String memberSince(JavaType.FullyQualified type) {
        switch (type.getFullyQualifiedName()) {
            case "org.openrewrite.java.tree.J$MethodDeclaration":
                return "methodTypeForName";
            case "org.openrewrite.java.tree.TypeUtils":
                return "isFieldDeclaredBy";
            default:
                return null;
        }
    }

    private static boolean declares(JavaType.FullyQualified type, String method) {
        for (JavaType.Method m : type.getMethods()) {
            if (method.equals(m.getName())) {
                return true;
            }
        }
        return false;
    }

    static boolean atLeastFirstVersion(String version) {
        Matcher m = VERSION.matcher(version);
        if (!m.find()) {
            return true;
        }
        for (int i = 0; i < FIRST_VERSION.length; i++) {
            String group = m.group(i + 1);
            int part = group == null ? 0 : Integer.parseInt(group);
            if (part != FIRST_VERSION[i]) {
                return part > FIRST_VERSION[i];
            }
        }
        return true;
    }
}
