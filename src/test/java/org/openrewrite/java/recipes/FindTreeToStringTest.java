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

import org.junit.jupiter.api.Test;
import org.openrewrite.DocumentExample;
import org.openrewrite.java.JavaParser;
import org.openrewrite.test.RecipeSpec;
import org.openrewrite.test.RewriteTest;
import org.openrewrite.test.SourceSpecs;

import static org.openrewrite.java.Assertions.java;
import static org.openrewrite.java.Assertions.srcTestJava;
import static org.openrewrite.javascript.Assertions.javascript;
import static org.openrewrite.javascript.Assertions.typescript;

class FindTreeToStringTest implements RewriteTest {

    @Override
    public void defaults(RecipeSpec spec) {
        spec
          .recipe(new FindTreeToString())
          .parser(JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath()));
    }

    @Test
    void typescriptTreeToString() {
        rewriteRun(
          rewriteTypes(),
          typescript(
            """
              import { J } from "@openrewrite/rewrite/java";
              import { JS } from "@openrewrite/rewrite/javascript";

              function matches(node: J.Identifier, jsNode: JS.Binary, name: string) {
                  return node.toString() === name && jsNode.toString() === name && name.toString() === "test";
              }
              """,
            """
              import { J } from "@openrewrite/rewrite/java";
              import { JS } from "@openrewrite/rewrite/javascript";

              function matches(node: J.Identifier, jsNode: JS.Binary, name: string) {
                  return /*~~(This converts an LST element to text. Match on the tree itself with properties such as `simpleName` and `J.Literal.value`, or with type utilities or a method matcher, and pass trees to a template as parameters. If you need the source text, use a printer with a cursor.)~~>*/node.toString() === name && /*~~(This converts an LST element to text. Match on the tree itself with properties such as `simpleName` and `J.Literal.value`, or with type utilities or a method matcher, and pass trees to a template as parameters. If you need the source text, use a printer with a cursor.)~~>*/jsNode.toString() === name && name.toString() === "test";
              }
              """
          )
        );
    }

    @Test
    void typescriptStringConversions() {
        rewriteRun(
          rewriteTypes(),
          typescript(
            """
              import { Tree } from "@openrewrite/rewrite";

              function text(tree: Tree, trees: Tree[], name: string) {
                  const a = String(tree);
                  const b = "Tree: " + tree;
                  let c = "";
                  c += tree;
                  const d = `Tree: ${tree}`;
                  const e = trees.toString();
                  const f = `${name}`;
                  const g = String(name);
              }
              """,
            """
              import { Tree } from "@openrewrite/rewrite";

              function text(tree: Tree, trees: Tree[], name: string) {
                  const a = String(/*~~(This converts an LST element to text. Match on the tree itself with properties such as `simpleName` and `J.Literal.value`, or with type utilities or a method matcher, and pass trees to a template as parameters. If you need the source text, use a printer with a cursor.)~~>*/tree);
                  const b = "Tree: " + /*~~(This converts an LST element to text. Match on the tree itself with properties such as `simpleName` and `J.Literal.value`, or with type utilities or a method matcher, and pass trees to a template as parameters. If you need the source text, use a printer with a cursor.)~~>*/tree;
                  let c = "";
                  c += /*~~(This converts an LST element to text. Match on the tree itself with properties such as `simpleName` and `J.Literal.value`, or with type utilities or a method matcher, and pass trees to a template as parameters. If you need the source text, use a printer with a cursor.)~~>*/tree;
                  const d = `Tree: ${/*~~(This converts an LST element to text. Match on the tree itself with properties such as `simpleName` and `J.Literal.value`, or with type utilities or a method matcher, and pass trees to a template as parameters. If you need the source text, use a printer with a cursor.)~~>*/tree}`;
                  const e = /*~~(This converts an LST element to text. Match on the tree itself with properties such as `simpleName` and `J.Literal.value`, or with type utilities or a method matcher, and pass trees to a template as parameters. If you need the source text, use a printer with a cursor.)~~>*/trees.toString();
                  const f = `${name}`;
                  const g = String(name);
              }
              """
          )
        );
    }

    @Test
    void typescriptNonConversions() {
        rewriteRun(
          rewriteTypes(),
          typescript(
            """
              import { Tree } from "@openrewrite/rewrite";

              declare function template(strings: TemplateStringsArray, ...trees: Tree[]): Tree;
              function preserveTree(tree: Tree) {
                  return template`${tree}`;
              }
              function unrelated(value: { toString(): string }, name: string) {
                  return value.toString() === name.toString();
              }
              """
          )
        );
    }

    @Test
    void typescriptTestSourcesAreIgnored() {
        rewriteRun(
          rewriteTypes(),
          typescript(
            """
              import { J } from "@openrewrite/rewrite/java";

              function matches(node: J.Identifier) {
                  return node.toString() === "test";
              }
              """,
            spec -> spec.path("src/recipe.test.ts")
          )
        );
    }

    @Test
    void javaScriptTreeToString() {
        rewriteRun(
          rewriteTypes(),
          javascript(
            """
              import { tree } from "@openrewrite/rewrite";

              function matches() {
                  return tree().toString() === "test";
              }
              """,
            """
              import { tree } from "@openrewrite/rewrite";

              function matches() {
                  return /*~~(This converts an LST element to text. Match on the tree itself with properties such as `simpleName` and `J.Literal.value`, or with type utilities or a method matcher, and pass trees to a template as parameters. If you need the source text, use a printer with a cursor.)~~>*/tree().toString() === "test";
              }
              """,
            spec -> spec.path("recipe.js")
          )
        );
    }

    @Test
    void printedTreeComparisons() {
        rewriteRun(
          rewriteTypes(),
          typescript(
            """
              import { Tree, printer, TreePrinters } from "@openrewrite/rewrite";

              async function matches(left: Tree, right: Tree) {
                  const p = printer("javascript");
                  const equal = await p.print(left) === await p.print(right);
                  const different = (await TreePrinters.print(left)) != (await p.print(right));
                  const prefix = (await p.print(left)).startsWith(await p.print(right));
                  const exports = /\\b(module\\.)?exports\\b/.test(await p.print(left));
                  return equal || different || prefix || exports;
              }
              """,
            """
              import { Tree, printer, TreePrinters } from "@openrewrite/rewrite";

              async function matches(left: Tree, right: Tree) {
                  const p = printer("javascript");
                  const equal = await /*~~(This matches on printed source code, so comments and formatting can change the result. Compare the structure and types of the tree instead.)~~>*/p.print(left) === await /*~~(This matches on printed source code, so comments and formatting can change the result. Compare the structure and types of the tree instead.)~~>*/p.print(right);
                  const different = (await /*~~(This matches on printed source code, so comments and formatting can change the result. Compare the structure and types of the tree instead.)~~>*/TreePrinters.print(left)) != (await /*~~(This matches on printed source code, so comments and formatting can change the result. Compare the structure and types of the tree instead.)~~>*/p.print(right));
                  const prefix = (await /*~~(This matches on printed source code, so comments and formatting can change the result. Compare the structure and types of the tree instead.)~~>*/p.print(left)).startsWith(await /*~~(This matches on printed source code, so comments and formatting can change the result. Compare the structure and types of the tree instead.)~~>*/p.print(right));
                  const exports = /\\b(module\\.)?exports\\b/.test(await /*~~(This matches on printed source code, so comments and formatting can change the result. Compare the structure and types of the tree instead.)~~>*/p.print(left));
                  return equal || different || prefix || exports;
              }
              """
          )
        );
    }

    @Test
    void printingForFormattingIsIgnored() {
        rewriteRun(
          rewriteTypes(),
          typescript(
            """
              import { Tree, printer } from "@openrewrite/rewrite";

              async function formatting(tree: Tree) {
                  const p = printer("javascript");
                  const text = await p.print(tree);
                  const first = (await p.print(tree)).trimStart().charAt(0);
                  const semi = (await p.print(tree)).trimEnd().endsWith(";");
                  const newline = (await p.print(tree)).includes("\\n");
                  const starts = (await p.print(tree)).startsWith("(");
                  const whitespace = /\\s/gim.test(await p.print(tree));
                  const identifier = /[a-zA-Z_$]/.test((await p.print(tree)).charAt(0));
                  const equal = await p.print(tree) === ";";
                  return text;
              }
              """
          )
        );
    }

    private static SourceSpecs rewriteTypes() {
        return typescript(
            """
              declare module "@openrewrite/rewrite" {
                  export interface Tree {
                      readonly id: string;
                  }
                  export function tree(): Tree;
                  export interface TreePrinter {
                      print(tree: Tree): Promise<string>;
                  }
                  export function printer(kind: string): TreePrinter;
                  export class TreePrinters {
                      static print(tree: Tree): Promise<string>;
                  }
              }
              declare module "@openrewrite/rewrite/javascript" {
                  import { J } from "@openrewrite/rewrite/java";
                  export namespace JS {
                      export interface Binary extends J {}
                  }
              }
              declare module "@openrewrite/rewrite/java" {
                  import { Tree } from "@openrewrite/rewrite";
                  export interface J extends Tree {}
                  export namespace J {
                      export interface Identifier extends J {
                          readonly simpleName: string;
                      }
                  }
              }
              """,
            spec -> spec.path("rewrite.d.ts")
          );
    }

    @DocumentExample
    @Test
    void toStringAndConcatenation() {
        rewriteRun(
          java(
            """
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.java.JavaIsoVisitor;
              import org.openrewrite.java.tree.J;
              import org.openrewrite.marker.SearchResult;

              class A extends JavaIsoVisitor<ExecutionContext> {
                  @Override
                  public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                      if (method.getSelect() != null && method.getSelect().toString().startsWith("Foo")) {
                          return SearchResult.found(method, "Called on " + method.getSelect());
                      }
                      return method;
                  }
              }
              """,
            """
              import org.openrewrite.ExecutionContext;
              import org.openrewrite.java.JavaIsoVisitor;
              import org.openrewrite.java.tree.J;
              import org.openrewrite.marker.SearchResult;

              class A extends JavaIsoVisitor<ExecutionContext> {
                  @Override
                  public J.MethodInvocation visitMethodInvocation(J.MethodInvocation method, ExecutionContext ctx) {
                      if (method.getSelect() != null && /*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/method.getSelect().toString().startsWith("Foo")) {
                          return SearchResult.found(method, "Called on " + /*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/method.getSelect());
                      }
                      return method;
                  }
              }
              """
          )
        );
    }

    @Test
    void convertingMethods() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;

              import java.util.Objects;

              class A {
                  void m(J.Identifier id, StringBuilder sb) {
                      String a = String.valueOf(id);
                      String b = Objects.toString(id, "");
                      String c = String.format("%s and %s", id, id.getSimpleName());
                      String d = "%s".formatted(id);
                      sb.append(id).append(id.getSimpleName());
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;

              import java.util.Objects;

              class A {
                  void m(J.Identifier id, StringBuilder sb) {
                      String a = String.valueOf(/*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/id);
                      String b = Objects.toString(/*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/id, "");
                      String c = String.format("%s and %s", /*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/id, id.getSimpleName());
                      String d = "%s".formatted(/*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/id);
                      sb.append(/*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/id).append(id.getSimpleName());
                  }
              }
              """
          )
        );
    }

    @Test
    void methodReferenceAndCompoundAssignment() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;

              import java.util.List;
              import java.util.stream.Collectors;

              class A {
                  String m(List<J.Identifier> ids, J.Literal literal) {
                      String s = ids.stream().map(J.Identifier::toString).collect(Collectors.joining());
                      s += literal;
                      return s;
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;

              import java.util.List;
              import java.util.stream.Collectors;

              class A {
                  String m(List<J.Identifier> ids, J.Literal literal) {
                      String s = ids.stream().map(/*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/J.Identifier::toString).collect(Collectors.joining());
                      s += /*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/literal;
                      return s;
                  }
              }
              """
          )
        );
    }

    @Test
    void printingAndInsertingMethods() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;

              import java.text.MessageFormat;

              class A {
                  String m(J.Identifier id, StringBuilder sb) {
                      System.out.println(id);
                      System.out.printf("%s%n", id);
                      sb.insert(0, id);
                      return MessageFormat.format("{0}", id);
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;

              import java.text.MessageFormat;

              class A {
                  String m(J.Identifier id, StringBuilder sb) {
                      System.out.println(/*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/id);
                      System.out.printf("%s%n", /*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/id);
                      sb.insert(0, /*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/id);
                      return MessageFormat.format("{0}", /*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/id);
                  }
              }
              """
          )
        );
    }

    @Test
    void conversionMethodReferencesOnTreeStreams() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;

              import java.util.List;
              import java.util.Objects;
              import java.util.stream.Collectors;

              class A {
                  String m(List<J.Identifier> ids, List<String> names) {
                      return ids.stream().map(Object::toString).collect(Collectors.joining()) +
                             ids.stream().map(String::valueOf).collect(Collectors.joining()) +
                             ids.stream().map(Objects::toString).collect(Collectors.joining()) +
                             names.stream().map(Object::toString).collect(Collectors.joining());
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;

              import java.util.List;
              import java.util.Objects;
              import java.util.stream.Collectors;

              class A {
                  String m(List<J.Identifier> ids, List<String> names) {
                      return ids.stream().map(/*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/Object::toString).collect(Collectors.joining()) +
                             ids.stream().map(/*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/String::valueOf).collect(Collectors.joining()) +
                             ids.stream().map(/*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/Objects::toString).collect(Collectors.joining()) +
                             names.stream().map(Object::toString).collect(Collectors.joining());
                  }
              }
              """
          )
        );
    }

    @Test
    void collectionsOfTrees() {
        rewriteRun(
          java(
            """
              import org.openrewrite.java.tree.J;

              import java.util.List;
              import java.util.Map;
              import java.util.Optional;

              class A {
                  String m(List<J.Identifier> ids, Map<String, ? extends J> byName, Optional<J> maybe, List<String> names, Map<String, Integer> counts) {
                      return ids.toString() + byName + String.valueOf(maybe) + names + counts.toString();
                  }
              }
              """,
            """
              import org.openrewrite.java.tree.J;

              import java.util.List;
              import java.util.Map;
              import java.util.Optional;

              class A {
                  String m(List<J.Identifier> ids, Map<String, ? extends J> byName, Optional<J> maybe, List<String> names, Map<String, Integer> counts) {
                      return /*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/ids.toString() + /*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/byName + String.valueOf(/*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/maybe) + names + counts.toString();
                  }
              }
              """
          )
        );
    }

    @Test
    void typeVariableBoundByTree() {
        rewriteRun(
          java(
            """
              import org.openrewrite.SourceFile;

              class A {
                  <T extends SourceFile> String m(T sourceFile) {
                      return sourceFile.toString();
                  }
              }
              """,
            """
              import org.openrewrite.SourceFile;

              class A {
                  <T extends SourceFile> String m(T sourceFile) {
                      return /*~~(This converts an LST element to text. Match on the tree itself with accessors such as `getSimpleName()` and `J.Literal.getValue()`, or with `TypeUtils`, `MethodMatcher` or `SemanticallyEqual`, and pass trees to a `JavaTemplate` as parameters. If you need the source text, call `print(Cursor)`.)~~>*/sourceFile.toString();
                  }
              }
              """
          )
        );
    }

    @Test
    void noTreeConvertedToString() {
        rewriteRun(
          java(
            """
              import org.openrewrite.Cursor;
              import org.openrewrite.java.tree.J;

              class A {
                  String m(J.MethodInvocation method, Cursor cursor, int count) {
                      String name = "Called " + method.getSimpleName() + " " + count + " times";
                      String type = "Of type " + method.getMethodType() + method.getMethodType().toString();
                      return name + type + method.print(cursor) + method.getPrefix().toString();
                  }
              }
              """
          )
        );
    }

    @Test
    void sourcesAreIgnored() {
        rewriteRun(
          srcTestJava(
            java(
              """
                import org.openrewrite.java.tree.J;

                class ATest {
                    String m(J.Identifier id) {
                        return id.toString() + id;
                    }
                }
                """
            )
          )
        );
    }
}
