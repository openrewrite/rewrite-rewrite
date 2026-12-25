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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class CompiledAgainstTypeUtilsHelpersTest {

    @ParameterizedTest
    @CsvSource({
            "8.125.2, false",
            "8.133.0, false",
            "8.133.9-SNAPSHOT, false",
            "7.999.999, false",
            "8.134.0-SNAPSHOT, true",
            "8.134.0, true",
            "8.134.1, true",
            "8.140, true",
            "9.0.0, true",
            "latest.integration, true"
    })
    void comparesRewriteVersions(String version, boolean atLeast) {
        assertThat(CompiledAgainstTypeUtilsHelpers.atLeastFirstVersion(version)).isEqualTo(atLeast);
    }
}
