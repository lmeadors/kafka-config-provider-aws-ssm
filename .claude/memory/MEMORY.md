# MEMORY.md

Project-local memory for this repo. This replaces the global `~/.claude/.../memory/` store for work done here — write durable facts, feedback, and context to this file (not the home-directory memory system) so they travel with the repo.

Keep entries short. Group under the headings below; add a heading if a new category is needed. For feedback/project entries, include a brief **Why:** so future readers can judge whether it still applies.

## User

## Feedback

## Project

- Repo: `https://github.com/lmeadors/kafka-config-provider-aws-ssm`. Package/groupId `com.elmsoftware`, Confluent Hub `ownerUsername` `lmeadors`.
  **Why:** this is the project's only home; don't add other remotes or reference previous hosting/owners in committed files.
- Build targets `<release>11</release>` but needs JDK 17+ to build; `-proc:full` is required for Lombok on JDK 23+.
  **Why:** the README used to say "Java 11 only", which was stale; verified 2026-12-18 on JDK 17/21/25.

## Reference
