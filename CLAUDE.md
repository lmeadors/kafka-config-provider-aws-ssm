# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

A Kafka `ConfigProvider` plugin: it resolves `${ssm:<path>}` / `${ssm:<path>:<key>}` placeholders in any Kafka `AbstractConfig` (Connect workers, connectors, clients) from the AWS SSM Parameter Store. Single class: `AwsSsmConfigProvider`, registered through `src/main/resources/META-INF/services/org.apache.kafka.common.config.provider.ConfigProvider`.

## Build and test

JDK: builds on 17, 21 and 25. `maven-compiler-plugin` uses `<release>17</release>` (the floor for Confluent Platform 8.x), so the output is Java 17 bytecode. `connect-api` 4.x and JUnit 6 both need 17. `slf4j-api` (2.0.x) and Lombok are `provided`, so neither ends up in the plugin zip. Kafka workers ship slf4j **1.7.x**; the code is compiled against 2.0.x only so logback can run in tests, so stick to the 1.x-compatible API (no fluent `log.atDebug()` calls, which would throw `NoSuchMethodError` on a real worker). Test logging is configured in `src/test/resources/logback-test.xml`. Keep `-proc:full` in the compiler args: since JDK 23, javac doesn't run Lombok's annotation processor without it.

Use the Maven wrapper; it pins Maven 3.9.16 (with a SHA-256 check) in `.mvn/wrapper/maven-wrapper.properties`. `maven-enforcer-plugin` fails the build on JDK < 17 or Maven < 3.6.3.

```shell
./mvnw test
./mvnw test -Dtest=AwsSsmConfigProviderTest#should_get_value
./mvnw clean package   # zip in target/components/packages/, unpacked deps in target/kafka-connect-target
```

No linter or formatter configured. `.editorconfig` says 4-space indent, but the main class mixes 2- and 4-space; match the surrounding code.

## How lookups work

- `configure(map)` reads `region`, `ttl` (ms, default 1h), `addEnvironmentPrefix` (default `true`) and `environment`. In a worker config these are set as `config.providers.<name>.param.<key>`. The `SsmClient` is built only when `ssmClient` is null, so tests inject a mock through the Lombok `@Data` setter before calling `configure`.
- `get(path)` with `addEnvironmentPrefix=true` queries `/<env>/` and then `/<env>/<path>/`. With `false` it queries only `/<path>/`. Each query is non-recursive, decrypted and paginated by `nextToken`.
- Results are merged into one map keyed by the **last segment** of the parameter name. Later paths overwrite earlier ones, so path-specific values beat env-level values, and same-named params in different paths collide silently.
- `get(path, keys)` fetches everything for the path and then filters. Missing keys map to `null`; nothing throws.
- If `addEnvironmentPrefix` is true (the default), `configure()` throws `ConfigException` when `environment` is missing or blank. That way a worker fails at startup instead of silently querying `/null/...`.

## Known state

- In the pom, `componentTypes` is set to `converter` even though this is a config provider.

## Memory & error tracking

This repo tracks its own memory and error log in-repo instead of the global `~/.claude/.../memory/` auto-memory system:
- `.claude/memory/MEMORY.md` — durable facts about the user, feedback on working style, project context, and references. Write here instead of the home-directory memory store when working in this repo.
- `.claude/memory/ERRORS.md` — defects found in skills/code and notable runtime failures, so they aren't silently rediscovered.

@.claude/memory/MEMORY.md
