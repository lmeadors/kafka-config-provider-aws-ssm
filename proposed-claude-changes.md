# Proposed Claude Code changes

These are proposals only and have not been implemented. Sections are sorted by value (benefit relative to effort), highest first.

- **Permission allowlist for Maven and gh read commands:** stops prompts on routine `mvn test`, `mvn verify` and `gh run` calls.
- **context7 MCP server:** live docs for the Kafka `ConfigProvider` API, AWS SDK v2 SSM and `kafka-connect-maven-plugin`.
- **PostToolUse hook that runs tests after Java edits:** immediate feedback in a codebase with one class and one test class.
- **`/release` skill (user-only):** checks, tags, pushes, watches the release workflow and drafts the Confluent Hub submission.
- **Not recommended:** subagents, GitHub MCP, AWS MCP and extra plugins, for the reasons at the end.

Codebase profile: Java (source JDK 17+, `--release 11`), Maven, Lombok, Kafka `connect-api` 3.3.1 (provided), AWS SDK v2 `ssm`, JUnit 5 + Mockito, GitHub Actions (`ci.yml`, `release.yml`). Git remote: not set yet.

---

## 1. Permission allowlist for Maven and gh read commands

- **Effort:** very low (a few lines of JSON)
- **Benefit:** medium (every build and test run currently prompts)

Add to `.claude/settings.json`, which is committed and shared with the team:

```json
{
  "permissions": {
    "allow": [
      "Bash(mvn test:*)",
      "Bash(mvn -q test:*)",
      "Bash(mvn verify:*)",
      "Bash(mvn -B verify:*)",
      "Bash(mvn clean package:*)",
      "Bash(gh run list:*)",
      "Bash(gh run view:*)",
      "Bash(gh release view:*)"
    ]
  }
}
```

Alternative: run `/fewer-permission-prompts` after a few sessions to generate the list from real usage. Don't allowlist `mvn deploy`, `git push` or `gh release create`; those have side effects.

## 2. context7 MCP server

- **Effort:** low (one command)
- **Benefit:** medium

**Why:** the code depends on APIs that are easy to get wrong from memory:
- `ConfigProvider` / `ConfigData` semantics such as TTL and `get(path, keys)`.
- AWS SDK v2 `GetParametersByPath` pagination and recursion.
- The `kafka-connect-maven-plugin` mojo parameters (`componentTypes`, `ownerUsername` and so on), which matter for the Confluent Hub work.

**Install:** `claude mcp add context7 -- npx -y @upstash/context7-mcp` (check current install instructions first), or add it to a committed `.mcp.json` so collaborators get it too.

## 3. PostToolUse hook: run tests after Java edits

- **Effort:** low
- **Benefit:** medium. The full suite runs in about 1s plus Maven startup, so it's cheap to run on every edit.
- **Status:** all 4 tests pass (2026-12-18), so the hook can be enabled now.

In `.claude/settings.json`:

```json
{
  "hooks": {
    "PostToolUse": [
      {
        "matcher": "Edit|Write",
        "hooks": [
          {
            "type": "command",
            "command": "f=$(jq -r '.tool_input.file_path // empty'); case \"$f\" in *.java|*/pom.xml) cd \"$CLAUDE_PROJECT_DIR\" && mvn -q -o test >&2 || exit 2;; esac"
          }
        ]
      }
    ]
  }
}
```

- `-o` (offline) keeps it fast and avoids network calls. Drop it if dependencies change often.
- Exit code `2` feeds the failure back to Claude so it fixes the test before moving on.

## 4. `/release` skill (user-only)

- **Effort:** medium
- **Benefit:** medium–high. Releases are infrequent, and that's exactly when steps get forgotten: tag format, green CI, zip contents, the Hub submission.

Create `.claude/skills/release/SKILL.md`:

```yaml
---
name: release
description: Cut a release of the AWS SSM config provider. Tags X.Y.Z, pushes the tag, watches the release workflow, verifies the GitHub release zip, and optionally drafts the Confluent Hub submission email.
disable-model-invocation: true
argument-hint: <version, e.g. 1.2.0>
---
```

Steps the skill should encode:
1. Preconditions: on `main`, clean tree, up to date with `origin`, latest `ci` run on `main` green (`gh run list --workflow ci.yml --branch main -L 1`).
2. Validate the version argument against `^[0-9]+\.[0-9]+\.[0-9]+$` (no `v` prefix). Refuse if the tag already exists.
3. Build locally with `mvn -B versions:set -DnewVersion=<v> -DgenerateBackupPoms=false && mvn -B verify`, then revert the pom (`git checkout pom.xml`). Check `target/components/packages/*.zip` contains `manifest.json` and the provider jar.
4. Ask for confirmation, then `git tag <v> && git push origin <v>`.
5. `gh run watch` the `release` run and confirm the zip is attached with `gh release view <v>`.
6. Optionally bump the pom to the next `-SNAPSHOT` in a PR.
7. Optionally draft (never send) the Confluent Hub submission email with the release zip URL. See the Hub plan.

## 5. Not recommended (and why)

- **Subagents:** the codebase is one class and one test class. Built-in `/code-review` and `/security-review` cover review, and a custom reviewer or test-writer agent would cost more context than it saves.
- **GitHub MCP:** `gh` is installed and authenticated, and Claude already uses it for runs, releases and PRs.
- **AWS MCP:** the tests mock `SsmClient`. Only useful if you add integration tests against real SSM; revisit then.
- **More plugins:** `code-review`, `simplify`, `security-review` and `/ship` are already available.
