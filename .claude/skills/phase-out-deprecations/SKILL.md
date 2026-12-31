---
name: phase-out-deprecations
description: Phase out the deprecated API of openrewrite/* repositories across the Moderne + OpenRewrite organization. Rank it by use, write a recipe here that moves callers to the replacement, roll that recipe out as a PR to each repository that calls it, follow up on what remains, and draft the deletion once nothing uses it. Use when asked to migrate callers off deprecated OpenRewrite API, find the most-used deprecated API, remove deprecated API, or for the periodic deprecation run.
---

# Phase out the deprecated OpenRewrite API that is still in use

OpenRewrite deprecates API regularly, and the repositories in the Moderne + OpenRewrite organization keep calling it until someone moves them. This skill phases it out:
1. write a recipe here that moves callers to the replacement;
2. roll that recipe out as a PR to every repository that calls the API;
3. follow up on what the recipe couldn't move;
4. draft the deletion once nothing uses the API.

Each recipe also joins a best-practices composite, which catches new uses later. Run this periodically. Each run first follows up on earlier runs, then takes on the most-used deprecated API that no recipe here covers yet.

Deprecated methods and constructors that only delegate to their replacement don't need a recipe of their own. `org.openrewrite.recipes.rewrite.InlineMethods` replaces calls to them, with one step per method in `src/main/resources/META-INF/rewrite/inline-rewrite-methods.yml`. `./gradlew updateInlineRewriteMethods` generates that file, in a PR of its own. It only updates the recipe: rolling the recipe out to the callers is part of this skill. Every run rolls it out (step 8), leaves such methods to it (step 4), and finds the ones that can be deleted (step 2).

"Deprecated API" here means `@Deprecated` methods, constructors, fields and types declared in main code of an `openrewrite/*` repository. "Use" means any caller in the Moderne + OpenRewrite organization. Moderne's code search answers both. Use `mod search` with the organization `moderne://ALL/Moderne/Moderne + OpenRewrite`.

## 1. Branch from a fresh `main`

If the working tree has uncommitted changes, stop and ask the user what to do with them instead of stashing them.

```bash
git fetch origin main
git switch -c "deprecations/$(date -u +%Y-%m-%d)" origin/main
```

Each recipe gets its own branch off `origin/main` later. This branch is only for exploring.

## 2. Follow up on earlier runs

Find the recipe PRs earlier runs opened, `gh pr list --state all --search "replace the deprecated in:title"`, and the downstream PRs that reference each one. Cross-references also include PRs in this repository and deletion drafts, so keep the PRs in other repositories:

```bash
gh api repos/openrewrite/rewrite-rewrite/issues/<n>/timeline --paginate \
  --jq '.[] | select(.event == "cross-referenced") | .source.issue
        | select(.pull_request and .repository.full_name != "openrewrite/rewrite-rewrite")
        | [.repository.full_name, .number, .state, .pull_request.merged_at] | @tsv'
```

Then, for each recipe:
- **Approved, but not rolled out yet:** roll it out, from step 8.
- **Downstream PRs still open:** list them in the report.
- **Rolled out:** search for the member again, with its query from step 3, and tell stale results from real ones. Each code search row carries the `commit` its repository's LST was built from. Compare it with the merge commit of that repository's downstream PR:

  ```bash
  gh api "repos/<owner>/<repo>/compare/$(gh api repos/<owner>/<repo>/pulls/<pr> --jq .merge_commit_sha)...<lst commit>" --jq .status
  ```

  `behind` means the LST predates the merge, so its results say nothing yet; check again in a later run. With `ahead` or `identical`, what remains is real: what the recipe leaves alone, or callers added since. List those per repository, with the reason, as manual follow-ups. So are uses in repositories that had no downstream PR.
- **No uses left anywhere in the organization:** draft its deletion, from step 9.

Then roll out `InlineMethods`, as the end of step 8 describes, whether or not this run writes a recipe: the file may have new entries since the last run, and callers of the older ones keep turning up. Also count the remaining calls to each method it covers:

```bash
sed -nE "s/^ *methodPattern: '(.*)'$/\1/p" src/main/resources/META-INF/rewrite/inline-rewrite-methods.yml |
  sed -E 's/^([^ ]+) <constructor>\(/\1.<init>(/; s/^([^ ]+) ([^ (]+)\(/\1.\2(/' |
  while IFS= read -r method; do
    result=$(mod search "moderne://ALL/Moderne/Moderne + OpenRewrite" --output=repositories "call:$method" 2>/dev/null </dev/null) || { echo "failed $method"; continue; }
    echo "$(grep -cE '^ *[0-9]+ +[0-9]+ +github\.com/' <<< "$result") $method"
  done | sort -n
```

The number is how many repositories call that overload. At `0`, check that the method is still declared on its repository's `main`, since the file keeps entries for methods that are already gone. If it is, it's a candidate for step 9. Draft at most two of these deletions per run, for the API deprecated longest ago. Leave the entry in the file after a deletion, because callers outside the organization still need it when they upgrade.

## 3. Rank the deprecated API by use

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
SELECT d.repo, d.member, count(DISTINCT c.match_id) AS calls, count(DISTINCT c.path) AS repos,
  string_agg(DISTINCT json_extract_string(c.notes, '\$[0].parameters'), ' ') AS called_overloads
FROM deprecated d JOIN search_matches('call:org.openrewrite..*') c ON c.symbol_id = d.member
WHERE c.path <> d.repo
GROUP BY ALL ORDER BY repos DESC, calls DESC"
```

The query leaves out generated ANTLR parsers (`/grammar/`) and the vendored jgit fork, whose deprecations aren't ours to migrate. It ranks by uses outside the declaring repository, but the rollout covers that repository too. Read its counts only as a ranking:
- **Overloads share one symbol.** `RecipeRun.getDataTableRows` counts the calls of every overload, of which only a few were deprecated. `called_overloads` lists the parameter types of the overloads actually called. When none of them is the deprecated one, as for `VersionComparator.compare`, the constructors of `CsvDataTableStore`, `RecipeDescriptor`, `MavenArtifactDownloader` and `RemoveUnusedLocalVariables`, and `PythonRewriteRpc.parseProject`, the API isn't in use, and a deprecated overload with no calls at all is a deletion candidate for step 9.
- **The broad `call:org.openrewrite..*` search caps matches per file,** so it undercounts busy files.
- **Fields and types aren't in this query.**
- **API that a recipe here already covers ranks high** until the LSTs are rebuilt after its rollout.

Before writing a recipe, confirm each candidate with a search for that member alone:

| Kind | Query |
|---|---|
| One overload of a method | `call:org.openrewrite.java.tree.J.printTrimmed()`, `call:org.openrewrite.RecipeRun.getDataTableRows(String)` |
| A constructor | `call:org.openrewrite.CsvDataTableStore.<init>(..)` |
| A field | `ref.field:org.openrewrite.java.MethodMatcher.METHOD_PATTERN_DESCRIPTION`; a bare `ref:` finds nothing for a field |
| A type | `ref:org.openrewrite.config.CategoryTree` |

Run each with `--output=repositories` to see where the uses are. Code search reflects each repository's last LST build, so callers migrated in the last few days may still show up. Check for PRs that already moved them: `gh search prs --owner openrewrite --owner moderneinc "<method name>" --merged-at ">=<two weeks ago, as YYYY-MM-DD>"`.

## 4. Pick at most two, and skip what is already covered

Work down the ranking, and skip an API when:
- **A recipe here already covers it.** Search `src/main` and `src/main/resources/META-INF/rewrite/` for the method name. When a recipe already makes the same kind of replacement on a sibling API, extend it rather than adding a second recipe. For example, `UseDataTableRowsByClass` handles rows by name on both `RecipeRun` and `DataTableStore`. Read that recipe's PR description first, for the siblings it left out on purpose. #150 left out `J.VariableDeclarations.getAllAnnotations()`, because `AnnotationService` returns a different list for it.
- **`InlineMethods` covers it, or will.** Search `inline-rewrite-methods.yml` for the method, and compare the parameter types, since another overload may be the one listed. A method that isn't listed yet still belongs there when `FindDeprecatedMethodDelegations` finds it: its body is a single call to another member of the same class, which callers in other packages could make themselves. Report it as waiting for the next `updateInlineRewriteMethods` run. When the body is more than that, or delegates to another class, write a recipe.
- **An open PR here already handles it:** `gh pr list --search "<method name>"`.
- **Its replacement has no call-for-call mapping,** so a person has to decide at each call site. That includes a replacement that returns something different, and callers that share one instance across calls, such as the build plugins passing one `JavaTypeCache` to several parser builders. Read the replacement's code, not only the `@deprecated` note. Report it, with the repositories that use it, instead of writing a recipe.

Take at most two per run. Later runs take the rest.

## 5. Write the recipe

Write YAML when the replacement is fixed, such as a `ChangeMethodName` or `ChangeType` entry in a composite. Write Java when it depends on context: a cursor in scope, a type argument the caller must be able to take, or a default set elsewhere in the class. Follow the recipes already in `src/main/java/org/openrewrite/java/recipes/`, and self-review with the `review-recipe-pr` skill before opening the PR. Beyond what that review checks:
- **Kotlin and Groovy:** when the replacement needs `getCursor()` or a context-sensitive template, add `new FindSourceFiles("**/*.java")` as a precondition, because the template fails on Kotlin and Groovy.
- **No hand-written `InlineMethodCalls` step for API that Maven visitors call:** its template is context-sensitive, so inside an anonymous `MavenIsoVisitor` it doesn't compile without `rewrite-xml`, and the new imports go missing. Write a Java recipe with a context-free template, as `UseVersionSelector` does, and test a call inside an anonymous visitor.
- **Template types outside `rewrite-core` and `rewrite-java`:** add the artifact to `parserClasspath` in `build.gradle.kts` and run `./gradlew createTypeTable`. Then splice only that artifact's rows into `classpath.tsv.gz` on top of `main`'s copy, so the existing rows keep their pinned versions:

    ```bash
    (gzcat main-copy.tsv.gz; gzcat new.tsv.gz | awk -F'\t' '$2 == "<artifact>"') | gzip -9 > src/main/resources/META-INF/rewrite/classpath.tsv.gz
    ```
- **Leave alone what you can't move safely,** and say so in the description:
  - calls outside a visitor when the replacement needs a cursor;
  - a test's own coverage of the deprecated option;
  - code where the replacement's type would narrow a declaration (`var`);
  - a `defaults` a subclass may override.
- **Types in the output:** this build fails a test whose output has other types than a fresh parse would give. Fix the recipe rather than opting the test out: build method types the way `UseDataTableRowsByClass` does.

Place the recipe in the composite its callers live in:
- `JavaRecipeBestPractices` for visitor and LST API;
- `RecipeTestingBestPractices` for `rewrite-test` API;
- next to the related recipe in `OpenRewriteRecipeBestPractices` otherwise.

## 6. Run it across the organization

```bash
./gradlew test --tests '<RecipeTest>'
mod config recipes bundle push .   # prints the bundle id
mod run "moderne://ALL/Moderne/Moderne + OpenRewrite" --recipe <recipe id> --bundle <bundle id> --patches
```

`mod run` prints the changeset id and each repository's diff, and `--patches` writes each repository's patch under `.moderne/run/<changeset id>` for the rollout. Read every diff. A change that drops comments or formatting, touches tests of the deprecated API itself, or changes what code means is a bug: add a test that reproduces it, fix the recipe, push a new bundle and run again. Keep the id of the last changeset. When you extended a recipe, the changeset also redoes its earlier change in repositories whose LST predates that rollout; step 8 drops those hunks.

When the replacement goes through `service(..)` or `getCursor()`, check how each changed visitor is run. Those calls throw when no source file encloses the cursor. Look for `.visit(cu, ..)`, `visitNonNull(sourceFile, ..)`, a parent cursor passed in, or the recipe's own visitor or scanner.

## 7. Open one PR per recipe

Give each recipe its own branch off `origin/main`, holding only its files, its composite entry, any type table rows, and its `recipes.csv` changes, handled as `review-recipe-pr` describes. PRs from the same run each bump `OpenRewriteRecipeBestPractices`, so say in each body that its count needs another look after the other one merges.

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

Then enable auto-merge with `gh pr merge <url> --auto --squash`, so the recipe merges once its required checks pass.

## 8. Roll it out to each repository that uses the API

Wait until the recipe PR has merged, so that what its checks or a review find doesn't spread to every repository. If it hasn't merged yet, stop here. A later run picks it up in step 2. If the recipe changed after the changeset was made, push a new bundle and run it again, so the patches match the recipe that merged.

Roll out to every repository in the changeset, including the one that declares the API: the API can't be deleted while its own repository still calls it. Leave out repositories where an open PR already makes the change. List the repositories, with the files each patch changes, and ask the user before opening any PR. Then, for each repository:

```bash
gh repo clone <owner>/<repo> "$tmp/<repo>"
cd "$tmp/<repo>"
git switch -c "<recipe-name-in-kebab-case>"
git apply --3way <patch under .moderne/run/<changeset id>>
git commit -m "Use \`<replacement>\` instead of the deprecated \`<api>\`"
git push -u origin HEAD
gh pr create --title "Use \`<replacement>\` instead of the deprecated \`<api>\`" --body-file <file>
```

The patch is against the commit the LST was built from, so clone the whole history: `--3way` needs that commit's blobs. It then drops hunks that are already on `main`, such as those an earlier rollout merged. When nothing is left to commit, the repository is done. A conflict where `main` already moved off the deprecated API resolves to `main`'s side. Skip a repository with any other conflict, and list it in the report. Write each body like openrewrite/rewrite-spring#1346:
- why the API is deprecated, and what replaces it;
- that the change comes from `<Recipe>` in openrewrite/rewrite-rewrite#<n>, with the changeset link;
- anything you checked by hand, such as how a visitor that now calls `getCursor()` is run.

The repository's CI runs its tests. Enable auto-merge with `gh pr merge <url> --auto`, plus the merge method the repository allows, `--squash` where it can. Where no check is required, that merges the PR at once, so wait for its checks to pass first. Where auto-merge isn't allowed, leave the PR open and list it in the report.

### `InlineMethods`

Roll this recipe out on every run, from a fresh `origin/main` so that it has the latest entries:

```bash
git switch --detach origin/main
mod config recipes bundle push .   # prints the bundle id
mod run "moderne://ALL/Moderne/Moderne + OpenRewrite" --recipe org.openrewrite.recipes.rewrite.InlineMethods --bundle <bundle id> --patches
```

With no results, there's nothing to roll out. Otherwise, read every patch, and leave out:
- a repository where an earlier rollout's PR is still open: `gh search prs --owner openrewrite --owner moderneinc --state open "Inline calls to deprecated OpenRewrite methods in:title"`;
- a patch that does more than replace calls to methods in `inline-rewrite-methods.yml` and fix their imports;
- a change to a test that calls the deprecated method on purpose, usually in the repository that declares it. Inlined, it no longer tests that method;
- a change that no longer compiles, such as `run.<Row>getDataTableRows(name)`, which loses its type argument when inlined;
- a change that only moves to another deprecated method, when a recipe here moves the call to the real replacement. `UseDataTableRowsByClass` does that for `RecipeRun.getDataTableRows(String)`.

Then open the PRs as above, asking the user first, on a branch named `inline-methods/<yyyy-mm-dd>` and titled `Inline calls to deprecated OpenRewrite methods`. List what you left out in the report, with the reason.

## 9. Draft the deletion of API nothing uses any more

An API with no uses left anywhere in the organization, its own repository included, can go. Before drafting its deletion, rule out:
- **Serialized code:** markers and model fields in stored LSTs.
- **Code reached by name rather than a call:** recipes and recipe options named in YAML, command-line options, endpoints.
- **Overridden or implementing code.**
- **API still called by other deprecated code,** such as `J.print()` for `J.printTrimmed()`. Delete those together.
- **Calls that code search can't attribute:** Kotlin, Groovy and YAML, and source fixtures compiled at test time, such as the `.java.txt` probes in moderneinc/recipes-csharp, which call `RecipeRun.getDataTableRows(..)`. Search the method name as plain text too, outside Java, with a query like `/getDataTableRows\(/ -lang:java`, and read each match's arguments.
- **Test sources in this repository:** code search doesn't see calls inside text blocks. `InlineMethodsTest` calls the two-argument `RemoveUnusedLocalVariables` constructor that way, so a release without it breaks that test. Name such a test in the drafted body as a follow-up.

An earlier deletion draft may still be open, such as openrewrite/rewrite#10288: `gh pr list -R <owner>/<repo> --search "deprecated in:title"`. When the API's other callers are deprecated code that draft removes, branch from the draft's head and say in the body that it builds on it.

Find the first release that deprecated it: `git blame -L <line>,<line> <file>` on the `@Deprecated` line, then `git tag --contains <commit> --sort=creatordate | head -1`. Callers outside the organization can't be seen, so whether it has been deprecated long enough is for a person to decide. Remove it on a branch in a clone of the declaring repository, run that repository's tests, and push the branch without opening a PR. Draft the body as openrewrite/rewrite#10288 does, and put it in the report with the branch's compare link.

## 10. Report

- Each recipe PR and downstream PR URL, those of `InlineMethods` included, and the patches that didn't apply.
- The deprecated APIs you skipped, and why, so the next run doesn't redo the work.
- The manual follow-ups from step 2, per repository.
- The methods waiting for the next `updateInlineRewriteMethods` run, and the ones `InlineMethods` covers that nothing calls any more but that you left for a later run.
- Each drafted deletion: its compare link, the release that deprecated it, and the drafted body.
- The PR that improves this skill, when the run showed a step to be wrong, stale or missing. Edit this file directly, on its own branch off `origin/main`, and open a separate PR that says what happened in the run, so reviewers see the skill change apart from the recipes.
