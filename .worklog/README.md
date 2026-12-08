# Work log

Record the decisions that shaped your solution, and why you made them. Pick real choices you had to weigh, not every small step. Judges and reviewers read this alongside your code, demo and agent files.

Keep it short: a few lines per field is enough. Don't put your name or other personal details in this file.

## Linking decisions to your git history

Every decision must be traceable in your commits. Follow these three rules:

1. **Give each decision an ID**: `D1`, `D2`, `D3`, and so on, in the order you make them.
2. **Log it when you make it.** Add the entry to this file in the same commit as the first code that carries the decision out, or in an earlier commit. Don't write the log at the end.
3. **Tag every commit that carries the decision out** with a trailer on the last line of the commit message:

   ```
   Add retry wrapper for outbound HTTP calls

   Decision: D4
   ```

   A commit that carries out more than one decision gets one trailer line per decision.

Don't squash, rebase or force-push your history, because that removes the link between this log and your code.

Check your links before you submit:

```
git log --grep="Decision: D4" --oneline
git log --oneline -- .worklog/README.md
```

The first command should list the commits for that decision. The second should show this file growing over the five days, not appearing in one commit at the end.

## About your build

| | |
|---|---|
| Stack you built in | Java 21, Spring Boot 4.2, Maven |
| Interface (API, CLI, UI, other) | REST API, plus a Thymeleaf and htmx web UI |
| Coding agent(s) and model(s) | Claude Code (Claude Opus 5.5), in cloud sessions coordinated as a Claude project |
| LLM used in the agent feature | Claude Haiku 5.5 (Anthropic) through Spring AI 2.1, with Claude Haiku 4.5 and Gemini 3.5 Flash-Lite as backup tiers |
| Extensions built, if any | What you can skip; where to learn each skill; minutes a day before standup; six more AI coach tasks (step order, today's bite, skip explanations, check-in quiz, missed-week recovery, Ask the coach); AI coach health page; API catalog |

## Decisions

### D1. Build in Java rather than C# (.NET)

- **When:** day 1
- **Area:** architecture
- **Context:** my home stack is Kotlin at the Close tier, so the allowed stacks are Java and C# (.NET). Judges score how idiomatic the code is and how well the LLM feature holds up when a call fails.
- **Options considered:** Java with Spring Boot; C# with ASP.NET Core and Microsoft.Extensions.AI.
- **Choice:** Java.
- **Why:** with three and a half days, I'd rather spend the time on the five capabilities and the LLM fallback than on a new runtime and toolchain. Spring AI covers the LLM side. Trade-off: Java is close to Kotlin, so the risk moves to Kotlin habits leaking in. I counter that with modern Java on purpose: records, sealed interfaces with pattern-matching `switch`, constructor injection, `@ConfigurationProperties`, Bean Validation, and no Kotlin-style null or extension helpers.
- **Agent's role:** the agent compared both stacks against the kit and the scoring. It leaned towards C# as the bigger stretch; I chose Java and asked it to hold the code to idiomatic Java, now written into CLAUDE.md.
- **Commits:** `0489b67`, `6a58417`, `c83d13a`
- **Looking back:** same choice. Being close to Kotlin let me spend the days on the five capabilities and the coach, not on a toolchain. The real work was unlearning Kotlin reflexes, so writing the Java rules into CLAUDE.md on day 1 paid off. With more time I'd try C# for the bigger stretch.

### D2. REST API first, with a Thymeleaf and htmx demo UI on top

- **When:** day 1
- **Area:** interface
- **Context:** the video has to show all five capabilities on screen, and judges score how idiomatic the Java is.
- **Options considered:** REST API only, shown with curl; a React or TypeScript single-page app over the API; server-rendered Thymeleaf pages with htmx and custom CSS.
- **Choice:** a JSON REST API under `/api` for every capability, plus a modern, animated demo UI built with Thymeleaf, htmx and hand-written CSS.
- **Why:** the API keeps the domain testable and demoable on its own, and Thymeleaf with htmx keeps the UI inside the Java codebase instead of adding a second stack to judge. Trade-off: fewer ready-made UI components than React, so the polish has to come from CSS.
- **Agent's role:** I set the bar for the UI (fully styled and animated, not a minimal page) and picked Thymeleaf with htmx to stay Java-first; the agent builds the API first so the UI can follow.
- **Commits:** `acf0c41`, `004ae38`, `a64cd2a`, `507a850`, `1f7a42f`
- **Looking back:** same choice. htmx held up as the UI grew (a Ctrl+K coach palette, retry cards, undo toasts) without a second stack.

### D3. Our own levels, hours and prerequisites, layered on the kit's skill graph

- **When:** day 1
- **Area:** data
- **Context:** `skills.json` has only ids, names and a `parent_id` that is a category, not a prerequisite. Gap analysis and time estimates need levels, prerequisites and hours.
- **Options considered:** treat `parent_id` as the prerequisite; ask an LLM for prerequisites and hours at runtime; keep a hand-curated catalog file next to the graph.
- **Choice:** a catalog file (`catalog/skill-catalog.json`) with base hours and prerequisites for all 100 skills, read together with the untouched `skills.json` into one immutable `SkillGraph`, checked for unknown ids and cycles at startup. Five levels, `NONE` to `EXPERT`, with cumulative effort of 0, 1, 3, 6 and 10 times a skill's base hours. Working towards `ADVANCED` or `EXPERT` needs prerequisites at `INTERMEDIATE`, lower levels need them at `BEGINNER`. Estimates shrink by 10% from 2 years of experience and 20% from 5.
- **Why:** deterministic data makes the four core capabilities testable and keeps working when the LLM is down. Categories as prerequisites would give nonsense such as "learn Android before Kotlin". Trade-off: the hours are my estimates, not measured, and the catalog has to be kept in step with the graph.
- **Agent's role:** the agent drafted hours and prerequisites for every skill and the loader's startup checks; the numbers are open for my review.
- **Commits:** `3b605d8`, `d894f8a`
- **Looking back:** same choice. The hand-set hours held up in use, and the graph checks at startup caught every catalog slip.

### D4. Goals as a sealed type, resolved through hand-made role templates

- **When:** day 1
- **Area:** architecture
- **Context:** a goal can be a role, a new stack or a project, and the graph has no roles in it.
- **Options considered:** one goal class with a type string and optional fields; a sealed `Goal` interface with one record per kind; map every goal through an LLM.
- **Choice:** `sealed interface Goal permits RoleGoal, StackGoal, ProjectGoal`, read from JSON by a `type` field and resolved with a pattern-matching `switch`. Nine role templates (`catalog/role-templates.json`) list the skills and levels each role needs.
- **Why:** the compiler checks every `switch` covers all goal kinds, with no nullable fields. The templates make goals work without an LLM and become the fallback when the LLM step maps free text to skills. Trade-off: nine roles only cover the common cases; the project goal lets people list skills by hand for the rest.
- **Agent's role:** the agent drafted the role templates and the sealed hierarchy.
- **Commits:** `315041c`
- **Looking back:** same choice. The sealed type stayed at three kinds, and the compiler flagged every `switch` I had to touch. Nine templates is still all there is, so vague goals outside them lean on the coach or on picking skills by hand.

### D5. Progress raises the profile, and every profile change replans the path

- **When:** day 1
- **Area:** architecture
- **Context:** the progress check must say when a step is done, what comes next and what happens when the path changes.
- **Options considered:** keep progress as a checklist separate from the profile; treat a finished step as a new skill level and rebuild the remaining path from the profile each time.
- **Choice:** finishing a step raises that skill on the profile. Any profile change publishes a `ProfileChangedEvent`; the path service replans, keeps done steps, and records a `PathChange` (steps added, dropped or retargeted, hours and weeks before and after). Steps can't be finished before their prerequisites (409).
- **Why:** the profile stays the single source of truth, so the gap, the path and the progress never disagree. The event keeps the profile package free of path code. Trade-off: a step done out of order has to wait; the person can raise the skill on the profile instead.
- **Agent's role:** the agent proposed the event-based replan to avoid a dependency cycle between the two services.
- **Commits:** `bac1065`
- **Looking back:** same choice. The replan summary after each change (`PathChange`: steps added, dropped or retargeted, hours and weeks before and after) is how the app answers "what happens if the path changes".

### D6. Persist with Spring Data JDBC in an H2 file

- **When:** day 1
- **Area:** data
- **Context:** with the first in-memory stores every restart wiped profiles and progress, which gets in the way of a demo.
- **Options considered:** Spring Data JDBC with an H2 file; Spring Data JDBC with PostgreSQL in Docker and Testcontainers; JPA; stay in memory.
- **Choice:** Spring Data JDBC repositories (`ListCrudRepository`) on the existing records, stored in an H2 file under `./data`. Profiles and plans are aggregates with child tables for skills, steps and prerequisites; small nested values (goal, adjustments, last change) are JSON columns. Ids are set in a `BeforeConvertCallback`. Tests use in-memory H2.
- **Why:** real persistence with nothing to install. Spring Data JDBC maps records without the entity proxies and lazy loading JPA brings. Trade-off: H2 needs `CASE_INSENSITIVE_IDENTIFIERS` to match lower-case mapped names; moving to PostgreSQL later means a new URL and driver, not new code.
- **Agent's role:** the agent offered the three storage options and recommended this one; I chose it.
- **Commits:** `acf0c41`, `f932440`
- **Looking back:** same choice for a demo, since records mapped cleanly and nothing needs installing. The schema is a hand-kept `schema.sql` with `CREATE TABLE IF NOT EXISTS`, so a column change means deleting `./data`. With more time I'd add Flyway and run PostgreSQL in Testcontainers.

### D7. The LLM maps a free-text goal to skills, with keyword matching as the fallback

- **When:** day 1
- **Area:** agent feature
- **Context:** the fifth capability needs an LLM doing real work, scored on how it behaves when the call fails. Plain code can't turn "backend dev at a fintech, coming from Kotlin" into skill ids; it can do everything after that.
- **Options considered:** LLM writes the whole path; LLM explains or reorders steps; LLM maps a free-text goal to graph skills that the existing gap and path code then use. Provider: Anthropic, OpenAI or a local Ollama.
- **Choice:** `POST /api/goals/interpret` (and `/api/profiles/{id}/goal/from-text`, which sets it and replans). Claude Haiku via Spring AI gets the 100-skill catalog and answers JSON for a record; we check every id and level against the graph, drop and report bad ones, and cap tokens (700), time (15 s) and skills (10). A malformed answer gets one retry with the reason; rate limits and 5xx get one retry; a timeout or a rejected key does not. Otherwise keyword matching on role templates and skill names answers, and the response says `FALLBACK` with notices saying why. No key: straight to the fallback.
- **Why:** the LLM only does the fuzzy part, and the graph stays the authority, so a bad answer can't invent skills or break prerequisites. The demo works offline. Trade-off: keyword matching is crude, so a vague goal gets a role template rather than a tailored list.
- **Agent's role:** the agent proposed this job for the LLM and the failure handling; I picked Anthropic Claude Haiku as provider. It found the SDK retries and the newest API's lack of `temperature`, and turned both off.
- **Commits:** `ee87578`, `6e9cb10`, `7edbaa9`, `cfc15c9`, `8d5b842`, `f9d2ddf`, `04c0a5d`, `be48cba`
- **Looking back:** same job for the LLM, but one task wasn't enough: one guarded gateway (`LlmGateway`) now runs seven coach tasks, each with its own answer checks and its own rules fallback (`f22924d`). The 700-token cap was a mistake with Haiku 5.5, whose thinking counts toward it and cut answers off; low effort under a 2,000-token cap fixed it (`c0f3d4a`).

### D8. Harden the LLM step: circuit breaker, failure drills, tagged prompt, reasons and metrics

- **When:** day 1
- **Area:** agent feature
- **Context:** D7 handles one failed call well, but an outage still costs every request a full timeout, the reason for a fallback is buried in notices, typed text sits loose in the prompt, and a failure can only be shown by breaking the key.
- **Options considered:** Resilience4j or a small hand-written circuit breaker; a Spring profile that breaks the real client, or drills that replace only the provider call; free-text notices or a typed fallback reason.
- **Choice:** a hand-written breaker (3 goals in a row that fail to reach the model pause it for 60 s, then one trial call). A `FailureDrill` (timeout, 401, 529, prose, invented skills) replaces the provider call when `pathwise.agent.drills` is on (demo profile), so the real timeout, retry, validation, breaker and fallback run on it. A `FallbackReason` enum gives one plain sentence for the UI and API. The goal goes between `<goal>` tags it cannot close, and model text is capped. Micrometer counts goals by source and reason, times each call, and gauges the breaker.
- **Why:** an outage now costs three slow requests, not all of them; the video can show each failure on purpose without touching keys. Trade-off: the breaker is per instance and in memory, enough for one demo server; a bad answer does not trip it, because the model is up.
- **Agent's role:** the agent picked these from a list of hardening ideas, wrote them with tests for each failure path, and kept the UI change to the coach card.
- **Commits:** `de1fef4`, `bd2e671`, `615b3f4`, `be7d1f6`, `b3829ef`
- **Looking back:** same choice, kept as the limits grew. The breaker is now one per model, and the per-profile rate limiter, answer caches and daily token ledger are hand-written too, with Spring 7's `@ConcurrencyLimit` for calls at once. Resilience4j or Bucket4j would add a dependency for about 100 lines each, and Caffeine holds a lock while it computes, which a 30-second LLM call must not do (`cd11f19`, `f40c7c4`, `56d5754`). Drills showed one failure at a time, so I added evals: scripted ones in every `verify`, and live ones against Claude on request, since a key in CI would cost money and flake (`8279f29`, `b77b5a1`).

### D9. Head starts: curated rules for what a known skill lets you skip

- **When:** day 1
- **Area:** extension
- **Context:** a Kotlin developer learning Java should not be quoted beginner hours. The extension "what you can skip because you know X" needs to cut hours and say why.
- **Options considered:** ask the LLM per profile; treat related skills as already known; a hand-curated rule file of pairs.
- **Choice:** `catalog/head-starts.json`, 43 rules: known skill and minimum level, target skill, the level it counts as (`startsAt`), the share of the remaining effort it saves (capped at 90%), plus why, what to skim and what to focus on. The gap analysis applies the rule that saves the most; a head start that reaches the target skips the step. Gaps report `headStarts` and `hoursSaved`; path steps keep their head start in a JSON column.
- **Why:** deterministic, explainable and testable, and it works offline like the rest of the core. Trade-off: the percentages are my estimates, and pairs outside the file get nothing.
- **Agent's role:** the agent drafted the rules and the "skim" and "focus" lists for my review.
- **Commits:** `3fca3ea`, `af91926`
- **Looking back:** same choice. Fixed rules keep the hours explainable and testable offline, and the AI coach later explains a skip in plain words on top of them rather than replacing them. The 43 pairs and percentages are still my estimates, not measured.

### D12. Check every change in GitHub Actions: tests, Error Prone, CodeQL and OWASP

- **When:** day 1
- **Area:** tooling
- **Context:** 128 tests ran only on my machine, nothing checked code quality, and nobody watched the dependencies for known CVEs.
- **Options considered:** for lint, Checkstyle or Spotless with a Java style guide, or Error Prone in the compiler; for CVEs, OWASP dependency-check, GitHub dependency review, CodeQL, or several of them.
- **Choice:** GitHub Actions on every pull request and push to `main`: `./mvnw verify` on Java 21 with the Maven cache; Error Prone in `javac` on every compile; CodeQL for the code; OWASP dependency-check against the NVD (fails at CVSS 7, weekly too); dependency review on pull requests. Tests need no Anthropic key, since the LLM step falls back without one.
- **Why:** Error Prone finds bugs instead of reformatting 140 files, and runs locally as part of the build. The CVE checks overlap on purpose: CodeQL reads my code, OWASP and dependency review read the libraries. Trade-off: OWASP needs an NVD API key secret and skips itself without one; Error Prone's `AlreadyChecked` is off because it crashes on record patterns with `var`.
- **Agent's role:** I asked for tests, lint and CVE checks in CI; the agent picked the tools, wired them up and fixed its own first OWASP job, which broke on an empty key.
- **Commits:** `e2e3cfe`, `b8d6569`, `aa52906`, `5a6ccfb`, `a7f269c`, `7f64e08`, `e24ec61`
- **Looking back:** same choice. Later I added JaCoCo floors to `verify` (90% lines, 75% branches); the suite grew from 128 to about 2,240 tests.

### D13. Fall back across models and providers before the built-in rules

- **When:** day 1
- **Area:** agent feature
- **Context:** D8 fell straight from one model to the rules. An outage or a rejected key at Anthropic would turn every coach answer into plain rules, which is what judges test.
- **Options considered:** rules right after the main model; a second Claude model; a second provider (Gemini or OpenAI); a switch that lets the person pick the provider.
- **Choice:** four tiers in `LlmGateway`: Claude Haiku 5.5, then Claude Haiku 4.5 (`pathwise.agent.backup-model`), then Gemini 3.5 Flash-Lite only when `GEMINI_API_KEY` is set, then the rules. Each model has its own breaker. A key failure skips that provider's other models, not the next provider. Every tier's answer goes through the same checks, and `provenance` says which tier answered.
- **Why:** a second model covers an overloaded or misbehaving model; a second provider covers Anthropic being down or the key being refused. Trade-off: Haiku 4.5 costs about ten times Haiku 5.5 per token, and Gemini adds a second SDK, built only when its key is set.
- **Agent's role:** the agent proposed the tiers and found that Haiku 4.5 rejects the effort setting. I chose Gemini over OpenAI, as a fallback only, with no switch for the person.
- **Commits:** `a28695c`, `b5473d2`, `90ace60`, logged after the fact, so only the commit adding this entry carries the trailer
- **Looking back:** same choice. Drills and evals show each tier taking over when the one above fails. The cost is two more SDK paths to keep working. I'd log a decision like this when I make it next time, not after the fact.

## Anything else

Optional: known limitations, shortcuts you took because of the five-day window, or what you'd build next.

**History rewrites.** `main` was force-pushed twice, each time with my go-ahead: on day 1 to renumber the decisions, and on day 3 to drop a merge that had brought back the pre-renumbering copies of the D1 to D8 commits, and the trailers of two extension decisions I later removed from this log (where to learn, minutes a day). Code, authors and dates did not change.
