---
name: deprecation-recipes
description: Find the deprecated API of openrewrite/* repositories that recipe code across the Moderne + OpenRewrite organization still uses, write a recipe here that moves those callers to the replacement, and open one PR per recipe. Use when asked to migrate callers off deprecated OpenRewrite API, find the most-used deprecated API, or for the periodic deprecation run.
---

# Write recipes for the deprecated OpenRewrite API that is still in use

OpenRewrite deprecates API all the time, and the recipe repositories keep calling it until someone moves them. Recipes in this repository move them. Each one joins a best-practices composite, which then rolls it out to every recipe repository. Run this periodically. Each run picks the most-used deprecated API that no recipe here covers yet, and opens one PR per new recipe.

"Deprecated API" here means `@Deprecated` methods, constructors, fields and types declared in main code of an `openrewrite/*` repository. "Use" means any caller in the Moderne + OpenRewrite organization, outside the repository that declares the API. Moderne's code search answers both. Use `mod search` with the organization `moderne://ALL/Moderne/Moderne + OpenRewrite`.

## 1. Branch from a fresh `main`

If the working tree has uncommitted changes, stop and ask the user what to do with them instead of stashing them.

```bash
git fetch origin main
git switch -c "deprecations/$(date -u +%Y-%m-%d)" origin/main
```

Each recipe gets its own branch off `origin/main` later. This branch is only for exploring.

## 2. Rank the deprecated API by use

This query lists deprecated methods and constructors by how many other repositories call them:

```bash
mod search "moderne://ALL/Moderne/Moderne + OpenRewrite" --syntax=sql -m 50 "WITH deprecated AS (
  SELECT DISTINCT path AS repo,
    CASE WHEN regexp_extract(enclosing_method_id, '[^.]+\$') = regexp_extract(enclosing_class_id, '[^.\$]+\$')
         THEN enclosing_class_id || '.<init>' ELSE enclosing_method_id END AS member
  FROM search_matches('annotated:java.lang.Deprecated file:src/main lang:java')
  WHERE path LIKE 'openrewrite/%' AND path <> 'openrewrite/jgit' AND file NOT LIKE '%/grammar/%'
    AND enclosing_method_id IS NOT NULL
)
SELECT d.repo, d.member, count(DISTINCT c.match_id) AS calls, count(DISTINCT c.path) AS repos
FROM deprecated d JOIN search_matches('call:org.openrewrite..*') c ON c.symbol_id = d.member
WHERE c.path <> d.repo
GROUP BY ALL ORDER BY repos DESC, calls DESC"
```

The query leaves out generated ANTLR parsers (`/grammar/`) and the vendored jgit fork, whose deprecations aren't ours to migrate. Read its counts only as a ranking:
- **Overloads share one symbol.** `RecipeRun.getDataTableRows` counts the calls of every overload, of which only a few were deprecated.
- **The broad `call:org.openrewrite..*` search stops at 100 matches per file,** so it undercounts busy files.
- **Fields and types aren't in this query.**

Before writing a recipe, confirm each candidate with a search for that member alone:

| Kind | Query |
|---|---|
| One overload of a method | `call:org.openrewrite.java.tree.J.printTrimmed()`, `call:org.openrewrite.RecipeRun.getDataTableRows(String)` |
| A constructor | `call:org.openrewrite.CsvDataTableStore.<init>(..)` |
| A field | `ref.field:org.openrewrite.java.MethodMatcher.METHOD_PATTERN_DESCRIPTION`; a bare `ref:` finds nothing for a field |
| A type | `ref:org.openrewrite.config.CategoryTree` |

Run each with `--output=repositories` to see where the uses are. Code search reflects each repository's last LST build, so callers migrated in the last few days may still show up. Check for PRs that already moved them: `gh search prs --owner openrewrite --owner moderneinc "<method name>" --merged-at ">=<two weeks ago, as YYYY-MM-DD>"`.

## 3. Pick at most five, and skip what is already covered

Work down the ranking, and skip an API when:
- **It's a single-call delegation,** a deprecated method whose body only calls its replacement. `InlineMethods` covers those, and `./gradlew updateInlineRewriteMethods` adds new ones to `inline-rewrite-methods.yml`.
- **A recipe here already covers it.** Search `src/main` and `src/main/resources/META-INF/rewrite/` for the method name. When a recipe already makes the same kind of replacement on a sibling API, extend it rather than adding a second recipe. For example, `UseDataTableRowsByClass` handles rows by name on both `RecipeRun` and `DataTableStore`.
- **An open PR here already handles it:** `gh pr list --search "<method name>"`.
- **Its replacement has no call-for-call mapping,** so a person has to decide at each call site. Report it, with the repositories that use it, instead of writing a recipe.

Take at most five per run. Later runs take the rest.

## 4. Write the recipe

Write YAML when the replacement is fixed, such as a `ChangeMethodName` or `ChangeType` entry in a composite. Write Java when it depends on context: a cursor in scope, a type argument the caller must be able to take, or a default set elsewhere in the class. Follow the recipes already in `src/main/java/org/openrewrite/java/recipes/`:
- **Name and fields:** a verb-first name such as `UseRecipeQualityValidation`, with `@Getter final String displayName` and `description` fields.
- **Matchers and preconditions:** `MethodMatcher` constants, and a `UsesMethod` precondition rather than overriding `isAcceptable`. When the replacement needs `getCursor()` or a context-sensitive template, add `new FindSourceFiles("**/*.java")`, because the template fails on Kotlin and Groovy.
- **Templates:**
  - `classpath("rewrite-core", "rewrite-java")` works at runtime, as those are this module's dependencies.
  - For other types, add the artifact to `parserClasspath` in `build.gradle.kts` and run `./gradlew createTypeTable`. Then splice only that artifact's rows into `classpath.tsv.gz` on top of `main`'s copy, so the existing rows keep their pinned versions:

    ```bash
    (gzcat main-copy.tsv.gz; gzcat new.tsv.gz | awk -F'\t' '$2 == "<artifact>"') | gzip -9 > src/main/resources/META-INF/rewrite/classpath.tsv.gz
    ```
- **Leave alone what you can't move safely,** and say so in the description:
  - calls outside a visitor when the replacement needs a cursor;
  - a test's own coverage of the deprecated option;
  - code where the replacement's type would narrow a declaration (`var`);
  - a `defaults` a subclass may override.
- **Tests:** `RewriteTest` with `JavaParser.fromJavaVersion().classpath(JavaParser.runtimeClasspath())`, with no-change cases grouped in a `@Nested class NoChange`. This build fails a test whose output has other types than a fresh parse would give. Fix the recipe rather than opting the test out: build method types the way `UseDataTableRowsByClass` does.

Place the recipe in the composite its callers live in:
- `JavaRecipeBestPractices` for visitor and LST API;
- `RecipeTestingBestPractices` for `rewrite-test` API;
- next to the related recipe in `OpenRewriteRecipeBestPractices` otherwise.

Run `./gradlew licenseFormat` once the files exist.

## 5. Run it across the organization

```bash
./gradlew test --tests '<RecipeTest>'
mod config recipes bundle push .   # prints the bundle id
mod run "moderne://ALL/Moderne/Moderne + OpenRewrite" --recipe <recipe id> --bundle <bundle id>
```

Only a Moderne administrator can push a bundle, and only whoever pushed it can run it. Moderne keeps it for a day. `mod run` prints the changeset id and each repository's diff. Read every diff. A change that drops comments or formatting, touches tests of the deprecated API itself, or changes what code means is a bug: add a test that reproduces it, fix the recipe, push a new bundle and run again. Keep the id of the last changeset for the PR.

When the replacement goes through `service(..)` or `getCursor()`, check how each changed visitor is run. Those calls throw when no source file encloses the cursor. Look for `.visit(cu, ..)`, `visitNonNull(sourceFile, ..)`, a parent cursor passed in, or the recipe's own visitor or scanner.

## 6. Open one PR per recipe

Give each recipe its own branch off `origin/main`, holding only its files, its composite entry, any type table rows, and its `recipes.csv` changes. Run `./gradlew recipeCsvGenerate` separately from `licenseFormat`. Then keep only this recipe's row and add one to the counts of each composite that now includes it, because SNAPSHOT dependencies change unrelated rows. PRs from the same run each bump `OpenRewriteRecipeBestPractices`, so say in each body that its count needs another look after the second one merges.

```bash
./gradlew test
git commit -m "Add \`<Recipe>\` to replace the deprecated \`<api>\`"
git push -u origin HEAD
gh pr create --base main --title "Add \`<Recipe>\` to replace the deprecated \`<api>\`" --body-file <file>
```

Write each body to a file:
- Lead with the deprecated API, its replacement, and how many calls and repositories still use it.
- Then say what the recipe leaves alone and why, and which composite it joins.
- End with the tests you ran and a link to the changeset, `https://dev.moderne.io/results/ALL%2FModerne%2FModerne%20%2B%20OpenRewrite/<changeset id>`, with its file and repository counts.

The 7 JavaScript tests in `FindTreeToStringTest` fail locally when the npm package for the current snapshot doesn't resolve. Name them if they're your only failures. Don't enable auto-merge: a person reviews each recipe before the best-practices composites roll it out.

## 7. Report

List each PR URL. Then list the deprecated APIs you skipped, and why, so the next run doesn't redo the work. Also list any deprecated API with no uses outside its own repository. Those are deletion candidates for their own repository, not for this skill. Before proposing one, rule out:
- **Serialized code:** markers and model fields in stored LSTs.
- **Code reached by name rather than a call:** recipes and recipe options named in YAML, command-line options, endpoints.
- **Overridden or implementing code.**
- **API still called by other deprecated code,** such as `J.print()` for `J.printTrimmed()`.
