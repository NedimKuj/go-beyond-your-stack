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
| Coding agent(s) and model(s) | |
| LLM used in the agent feature | |
| Extensions built, if any | |

## Decisions

Copy the block below once per decision.

### D1. Build in Java rather than C# (.NET)

- **When:** day 1
- **Area:** architecture
- **Context:** my home stack is Kotlin at the Close tier, so the allowed stacks are Java and C# (.NET). Judges score how idiomatic the code is and how well the LLM feature holds up when a call fails.
- **Options considered:** Java with Spring Boot; C# with ASP.NET Core and Microsoft.Extensions.AI.
- **Choice:** Java.
- **Why:** with three and a half days, I'd rather spend the time on the five capabilities and the LLM fallback than on a new runtime and toolchain. Spring AI covers the LLM side. Trade-off: Java is close to Kotlin, so the risk moves to Kotlin habits leaking in. I counter that with modern Java on purpose: records, sealed interfaces with pattern-matching `switch`, constructor injection, `@ConfigurationProperties`, Bean Validation, and no Kotlin-style null or extension helpers.
- **Agent's role:** the agent compared both stacks against the kit and the scoring. It leaned towards C# as the bigger stretch; I chose Java and asked it to hold the code to idiomatic Java, now written into CLAUDE.md.
- **Commits:** `0489b67`, `d902f0a`
- **Looking back:** _to fill in at the end_

### D2. Spring Boot 4.2 on Java 21, built with Maven

- **When:** day 1
- **Area:** tooling
- **Context:** the skeleton needs a Java version, a framework version and a build tool before any feature code.
- **Options considered:** Java 21 or Java 25 (both LTS); Maven or Gradle (Groovy or Kotlin DSL); Spring Boot 4.2 or the older 3.5 line.
- **Choice:** Java 21, Spring Boot 4.2 (current release), Maven with the wrapper committed.
- **Why:** Java 21 already has records, sealed types, pattern matching and virtual threads, which is all the language I need, and every tool supports it. Maven is the most common Java build and keeps Kotlin out of the repo, which a Gradle Kotlin DSL would bring back in. Boot 4.2 is current and lines up with Spring AI 2.x for the LLM step. Trade-off: Maven XML is verbose, and Boot 4 is new enough that some older examples online no longer apply.
- **Agent's role:** the agent proposed the versions and build tool and generated the skeleton. Its first test injected `RestClient.Builder`, which Boot 4 no longer auto-configures without the restclient starter; it switched to Boot 4's `MockMvcTester` with AssertJ, which reads more idiomatically anyway.
- **Commits:** `d902f0a`
- **Looking back:** _to fill in at the end_

### D3. Name the project Pathwise

- **When:** day 1
- **Area:** architecture
- **Context:** the skeleton used a placeholder name and package; the name shows up in the package, the README and the demo video.
- **Options considered:** LvlUp; SkillPath; Pathwise.
- **Choice:** Pathwise, package `com.nedkuj.pathwise`.
- **Why:** it says what the service does (a path, chosen wisely) without the gamified tone of LvlUp, and it reads well as a video title. Trade-off: none worth noting.
- **Agent's role:** the agent suggested SkillPath and Pathwise as alternatives to my LvlUp idea; I picked Pathwise and the package, and it renamed the skeleton.
- **Commits:** `0a266e9`
- **Looking back:** _to fill in at the end_

### D4. REST API first, with a Thymeleaf and htmx demo UI on top

- **When:** day 1
- **Area:** interface
- **Context:** the video has to show all five capabilities on screen, and judges score how idiomatic the Java is.
- **Options considered:** REST API only, shown with curl; a React or TypeScript single-page app over the API; server-rendered Thymeleaf pages with htmx and custom CSS.
- **Choice:** a JSON REST API under `/api` for every capability, plus a modern, animated demo UI built with Thymeleaf, htmx and hand-written CSS.
- **Why:** the API keeps the domain testable and demoable on its own, and Thymeleaf with htmx keeps the UI inside the Java codebase instead of adding a second stack to judge. Trade-off: fewer ready-made UI components than React, so the polish has to come from CSS.
- **Agent's role:** I set the bar for the UI (fully styled and animated, not a minimal page) and picked Thymeleaf with htmx to stay Java-first; the agent builds the API first so the UI can follow.
- **Commits:** `27e6cf6`
- **Looking back:** _to fill in at the end_

### D5. Our own levels, hours and prerequisites, layered on the kit's skill graph

- **When:** day 1
- **Area:** data
- **Context:** `skills.json` has only ids, names and a `parent_id` that is a category, not a prerequisite. Gap analysis and time estimates need levels, prerequisites and hours.
- **Options considered:** treat `parent_id` as the prerequisite; ask an LLM for prerequisites and hours at runtime; keep a hand-curated catalog file next to the graph.
- **Choice:** a catalog file (`catalog/skill-catalog.json`) with base hours and prerequisites for all 100 skills, read together with the untouched `skills.json` into one immutable `SkillGraph`, checked for unknown ids and cycles at startup. Five levels, `NONE` to `EXPERT`, with cumulative effort of 0, 1, 3, 6 and 10 times a skill's base hours. Working towards `ADVANCED` or `EXPERT` needs prerequisites at `INTERMEDIATE`, lower levels need them at `BEGINNER`. Estimates shrink by 10% from 2 years of experience and 20% from 5.
- **Why:** deterministic data makes the four core capabilities testable and keeps working when the LLM is down. Categories as prerequisites would give nonsense such as "learn Android before Kotlin". Trade-off: the hours are my estimates, not measured, and the catalog has to be kept in step with the graph.
- **Agent's role:** the agent drafted hours and prerequisites for every skill and the loader's startup checks; the numbers are open for my review.
- **Commits:** `e5564c7`, `c54e665`
- **Looking back:** _to fill in at the end_

### D6. Goals as a sealed type, resolved through hand-made role templates

- **When:** day 1
- **Area:** architecture
- **Context:** a goal can be a role, a new stack or a project, and the graph has no roles in it.
- **Options considered:** one goal class with a type string and optional fields; a sealed `Goal` interface with one record per kind; map every goal through an LLM.
- **Choice:** `sealed interface Goal permits RoleGoal, StackGoal, ProjectGoal`, read from JSON by a `type` field and resolved with a pattern-matching `switch`. Nine role templates (`catalog/role-templates.json`) list the skills and levels each role needs.
- **Why:** the compiler checks every `switch` covers all goal kinds, with no nullable fields. The templates make goals work without an LLM and become the fallback when the LLM step maps free text to skills. Trade-off: nine roles only cover the common cases; the project goal lets people list skills by hand for the rest.
- **Agent's role:** the agent drafted the role templates and the sealed hierarchy.
- **Commits:** `0610856`
- **Looking back:** _to fill in at the end_

### D7. Keep profiles and paths in memory behind repository interfaces

- **When:** day 1
- **Area:** data
- **Context:** profiles and paths need storing; the spec makes keeping progress across restarts optional.
- **Options considered:** Spring Data JPA with H2 or PostgreSQL; Spring Data JDBC; `ConcurrentHashMap` stores behind repository interfaces.
- **Choice:** in-memory stores behind `ProfileRepository`-style interfaces named like Spring Data's (`save`, `findById`, `findAll`).
- **Why:** the domain stays plain records with no entity mapping, tests run fast, and the demo has nothing to set up. Trade-off: data is gone on restart; a JDBC store can replace the interface later without touching the services.
- **Agent's role:** the agent proposed this to keep day 1 on the capabilities; it is the first thing to revisit if time allows.
- **Commits:** `27e6cf6`
- **Looking back:** replaced the same day by D9, once the capabilities worked and data loss on restart got in the way of the demo.

### D8. Progress raises the profile, and every profile change replans the path

- **When:** day 1
- **Area:** architecture
- **Context:** the progress check must say when a step is done, what comes next and what happens when the path changes.
- **Options considered:** keep progress as a checklist separate from the profile; treat a finished step as a new skill level and rebuild the remaining path from the profile each time.
- **Choice:** finishing a step raises that skill on the profile. Any profile change publishes a `ProfileChangedEvent`; the path service replans, keeps done steps, and records a `PathChange` (steps added, dropped or retargeted, hours and weeks before and after). Steps can't be finished before their prerequisites (409).
- **Why:** the profile stays the single source of truth, so the gap, the path and the progress never disagree. The event keeps the profile package free of path code. Trade-off: a step done out of order has to wait; the person can raise the skill on the profile instead.
- **Agent's role:** the agent proposed the event-based replan to avoid a dependency cycle between the two services.
- **Commits:** `3a45207`
- **Looking back:** _to fill in at the end_

### D9. Persist with Spring Data JDBC in an H2 file

- **When:** day 1
- **Area:** data
- **Context:** with D7's in-memory stores every restart wiped profiles and progress, which gets in the way of a demo.
- **Options considered:** Spring Data JDBC with an H2 file; Spring Data JDBC with PostgreSQL in Docker and Testcontainers; JPA; stay in memory.
- **Choice:** Spring Data JDBC repositories (`ListCrudRepository`) on the existing records, stored in an H2 file under `./data`. Profiles and plans are aggregates with child tables for skills, steps and prerequisites; small nested values (goal, adjustments, last change) are JSON columns. Ids are set in a `BeforeConvertCallback`. Tests use in-memory H2.
- **Why:** real persistence with nothing to install. Spring Data JDBC maps records without the entity proxies and lazy loading JPA brings. Trade-off: H2 needs `CASE_INSENSITIVE_IDENTIFIERS` to match lower-case mapped names; moving to PostgreSQL later means a new URL and driver, not new code.
- **Agent's role:** the agent offered the three storage options and recommended this one; I chose it.
- **Commits:** `8670b40`
- **Looking back:** _to fill in at the end_

### D10. Server-rendered UI pages that htmx slices, with htmx as a webjar

- **When:** day 1
- **Area:** interface
- **Context:** D4 picked Thymeleaf and htmx; the pages still needed a way to load htmx and to update after each action (mark a step done, change hours, edit the goal) without a JavaScript build.
- **Options considered:** htmx from a CDN, a copied `htmx.min.js`, or the htmx webjar; small fragment endpoints per widget, or full pages that htmx cuts the changed part out of.
- **Choice:** htmx 2 as a Maven webjar. A `ui` package of `@Controller`s calls the same services as the API. Every action posts, redirects back to a full page, and htmx swaps in the changed parts (`hx-select`) with view transitions; notices travel as flash attributes. Hand-written CSS, no framework.
- **Why:** the webjar keeps htmx versioned in the pom and works offline for the demo. Full pages mean one template per page, no fragment API to keep in step, and every page works without JavaScript. Trade-off: each action renders a whole page on the server, which is fine at demo scale.
- **Agent's role:** the agent built the pages and styles to my brief (modern, animated, fully styled) and left a marked slot for the AI coach.
- **Commits:** `3707492`, `ded26b7`, `c05ba29`
- **Looking back:** _to fill in at the end_

---

### Example

*Delete this example before you submit.*

### D1. Use one shared formatter config instead of editor defaults

- **When:** day 1
- **Area:** tooling
- **Context:** files written by the agent and by me were formatted differently, which made diffs noisy.
- **Options considered:** rely on editor defaults; add a formatter with a config file in the repo.
- **Choice:** a formatter with a config file, run before every commit.
- **Why:** clean diffs make the agent's changes easier to review. Trade-off: one extra setup step.
- **Agent's role:** I asked the agent to add the config and reformat the repo, then checked that only whitespace changed.
- **Commits:** `a1b2c3d`, `e4f5a6b`
- **Looking back:** same choice. I'd set it up before the first commit next time.

## Anything else

Optional: known limitations, shortcuts you took because of the five-day window, or what you'd build next.
