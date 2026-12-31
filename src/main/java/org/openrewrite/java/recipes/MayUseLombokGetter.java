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
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.marker.SearchResult;

import java.util.List;

/// Marks sources whose classpath has Lombok, and those whose classpath isn't known.
class MayUseLombokGetter extends TreeVisitor<Tree, ExecutionContext> {

    @Override
    public @Nullable Tree visit(@Nullable Tree tree, ExecutionContext ctx) {
        if (tree == null) {
            return null;
        }
        List<JavaType.FullyQualified> classpath = tree.getMarkers().findFirst(JavaSourceSet.class)
                .map(JavaSourceSet::getClasspath)
                .orElse(null);
        if (classpath == null || classpath.isEmpty() ||
                classpath.stream().anyMatch(type -> "lombok.Getter".equals(type.getFullyQualifiedName()))) {
            return SearchResult.found(tree);
        }
        return tree;
    }
}
