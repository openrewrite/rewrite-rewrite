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
import org.openrewrite.Recipe;
import org.openrewrite.TreeVisitor;
import org.openrewrite.internal.ListUtils;
import org.openrewrite.java.JavaIsoVisitor;
import org.openrewrite.java.tree.J;
import org.openrewrite.java.tree.JavaType;
import org.openrewrite.java.tree.TypeUtils;

import java.util.Arrays;
import java.util.StringJoiner;
import java.util.regex.Pattern;

public class SourceSpecTextBlockIndentation extends Recipe {
    @Getter
    final String displayName = "Minimal indentation for `SourceSpecs` text blocks";

    @Getter
    final String description = "Text blocks that assert before and after source code should have minimal indentation, " +
            "except for fixed-format languages such as COBOL, assembler and JCL, where the column a line starts in carries meaning.";

    @Override
    public TreeVisitor<?, ExecutionContext> getVisitor() {
        return new JavaIsoVisitor<ExecutionContext>() {
            final Pattern endTextBlockOnOwnLine = Pattern.compile("\\s+\"\"\"\\s*$");

            @Override
            public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                if (method.getMethodType() != null && TypeUtils.isOfClassType(method.getMethodType().getReturnType(),
                        "org.openrewrite.test.SourceSpecs") && !isFixedFormat(method.getMethodType().getDeclaringType())) {
                    return method.withArguments(ListUtils.map(method.getArguments(), argument -> {
                        if (TypeUtils.isString(argument.getType()) && argument instanceof J.Literal) {
                            J.Literal source = (J.Literal) argument;
                            if (source.getValueSource() != null && source.getValueSource().startsWith("\"\"\"") &&
                                    endTextBlockOnOwnLine.matcher(source.getValueSource()).find()) {

                                String[] lines = source.getValueSource().split("\n");
                                int[] indentations = new int[lines.length - 1];
                                boolean[] nonSpaceCharacter = new boolean[lines.length - 1];
                                Arrays.fill(indentations, 0);
                                Arrays.fill(nonSpaceCharacter, false);

                                nextLine:
                                for (int i = 1; i < lines.length; i++) {
                                    String line = lines[i];
                                    for (int j = 0; j < line.length(); j++) {
                                        if (line.charAt(j) == ' ') {
                                            indentations[i - 1]++;
                                        } else {
                                            nonSpaceCharacter[i - 1] = true;
                                            continue nextLine;
                                        }
                                    }
                                }

                                int expectedIndent = indentations[indentations.length - 1];
                                if (indentations.length >= 2 &&
                                        nonSpaceCharacter[0] &&
                                        nonSpaceCharacter[indentations.length - 2] &&
                                        indentations[0] == indentations[indentations.length - 2] &&
                                        indentations[0] >= expectedIndent) {

                                    for (int i = 0; i < indentations.length - 1; i++) {
                                        if (nonSpaceCharacter[i] && indentations[i] < indentations[0]) {
                                            // the first and last lines of the source code are further
                                            // right that some other block of code in the middle
                                            return argument;
                                        }
                                    }

                                    int marginTrim = indentations[0] - expectedIndent;
                                    StringJoiner fixedSource = new StringJoiner("\n");
                                    for (int i = 0; i < lines.length; i++) {
                                        String line = lines[i];
                                        if (i == 0 || i == lines.length - 1 || indentations[i - 1] < expectedIndent) {
                                            fixedSource.add(line);
                                        } else {
                                            fixedSource.add(line.substring(marginTrim));
                                        }
                                    }

                                    String fixed = fixedSource.toString();
                                    if (fixed.equals(source.getValueSource())) {
                                        // Nothing to trim (e.g. margin already minimal); avoid a no-op change
                                        return argument;
                                    }
                                    // the closing delimiter stays, so each line of the value loses the margin its source line lost
                                    return source.withValueSource(fixed).withValue(source.getValue() instanceof String ?
                                            trimMargin((String) source.getValue(), marginTrim) : source.getValue());
                                }

                            }
                        }
                        return argument;
                    }));
                }
                return super.visitMethodInvocation(method, ctx);
            }
        };
    }

    // In fixed-format languages such as COBOL, assembler and JCL, the column a line starts in carries meaning
    private static boolean isFixedFormat(JavaType.FullyQualified declaringType) {
        String packageName = declaringType.getPackageName();
        return packageName.startsWith("org.openrewrite.cobol") || packageName.startsWith("org.openrewrite.mainframe");
    }

    private static String trimMargin(String value, int margin) {
        StringJoiner trimmed = new StringJoiner("\n");
        for (String line : value.split("\n", -1)) {
            int start = 0;
            while (start < margin && start < line.length() && line.charAt(start) == ' ') {
                start++;
            }
            trimmed.add(line.substring(start));
        }
        return trimmed.toString();
    }
}
