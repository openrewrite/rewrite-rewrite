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

import com.fasterxml.jackson.annotation.JsonIgnoreType;
import lombok.Value;
import org.openrewrite.Column;
import org.openrewrite.DataTable;
import org.openrewrite.Recipe;

@JsonIgnoreType
public class TypeUtilsAdoptionCandidates extends DataTable<TypeUtilsAdoptionCandidates.Row> {

    public TypeUtilsAdoptionCandidates(Recipe recipe) {
        super(recipe,
                "TypeUtils adoption candidates",
                "Recipe code that re-implements a `TypeUtils` helper or a type-keeping wither by hand, " +
                        "where no recipe can prove a replacement equivalent, for a person or agent to rewrite.");
    }

    @Value
    public static class Row {
        @Column(displayName = "Source path",
                description = "The source file that holds the code.")
        String sourcePath;

        @Column(displayName = "Enclosing method",
                description = "The class and method that hold the code, as `Class#method`.")
        String enclosingMethod;

        @Column(displayName = "Pattern",
                description = "What the code does by hand: `Field owner check`, `Rename then retype`, `Retype then rename`, " +
                        "`Climbing findOverriddenMethod` or `Supertype walk that looks up methods`.")
        String pattern;

        @Column(displayName = "Use instead",
                description = "The helper that does the same, such as `TypeUtils.isFieldDeclaredBy` or `TypeUtils.findOverriddenMethods`.")
        String useInstead;

        @Column(displayName = "What to check",
                description = "Why no recipe rewrote it, so what a person has to confirm before rewriting it.")
        String whatToCheck;

        @Column(displayName = "Code",
                description = "The code, shortened to its first 300 characters.")
        String code;
    }
}
