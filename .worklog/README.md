# Work log

Each decision gets an ID (`D1`, `D2`, ...), is logged in the same commit as the first code that carries it out (or earlier), and every commit that carries it out ends with a `Decision: Dn` trailer. `git log --grep="Decision: D4" --oneline` lists a decision's commits; `git log --oneline -- .worklog/README.md` shows this file growing over the days.

## About your build

| | |
|---|---|
| Stack you built in | Java 21, Spring Boot 4.2, Maven |
| Interface (API, CLI, UI, other) | REST API, plus a Thymeleaf and htmx web UI |
| Coding agent(s) and model(s) | Claude Code (Claude Opus 5.5), in cloud sessions coordinated as a Claude project |
| LLM used in the agent feature | Claude Haiku 5.5 (Anthropic), through Spring AI 2.1 |
| Extensions built, if any | What you can skip; where to learn each skill; minutes a day before standup |

## Decisions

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
- **Choice:** htmx 2 as a Maven webjar. A `ui` package of `@Controller`s calls the same services as the API. Every action posts, redirects back to a full page, and htmx swaps in the changed parts (`hx-select`) with view transitions; notices travel as flash attributes. Hand-written CSS, no framework; selects become a searchable custom dropdown in plain JavaScript, with the native select kept for the form and for pages without JavaScript.
- **Why:** the webjar keeps htmx versioned in the pom and works offline for the demo. Full pages mean one template per page, no fragment API to keep in step, and every page works without JavaScript. Trade-off: each action renders a whole page on the server, which is fine at demo scale.
- **Agent's role:** the agent built the pages and styles to my brief (modern, animated, fully styled) and left a marked slot for the AI coach.
- **Commits:** `d391e70`, `7c39b78`, `d3ddfbc`, `b71b244`
- **Looking back:** _to fill in at the end_

### D11. The LLM maps a free-text goal to skills, with keyword matching as the fallback

- **When:** day 1
- **Area:** agent feature
- **Context:** the fifth capability needs an LLM doing real work, scored on how it behaves when the call fails. Plain code can't turn "backend dev at a fintech, coming from Kotlin" into skill ids; it can do everything after that.
- **Options considered:** LLM writes the whole path; LLM explains or reorders steps; LLM maps a free-text goal to graph skills that the existing gap and path code then use. Provider: Anthropic, OpenAI or a local Ollama.
- **Choice:** `POST /api/goals/interpret` (and `/api/profiles/{id}/goal/from-text`, which sets it and replans). Claude Haiku via Spring AI gets the 100-skill catalog and answers JSON for a record; we check every id and level against the graph, drop and report bad ones, and cap tokens (700), time (15 s) and skills (10). A malformed answer gets one retry with the reason; rate limits and 5xx get one retry; a timeout or a rejected key does not. Otherwise keyword matching on role templates and skill names answers, and the response says `FALLBACK` with notices saying why. No key: straight to the fallback.
- **Why:** the LLM only does the fuzzy part, and the graph stays the authority, so a bad answer can't invent skills or break prerequisites. The demo works offline. Trade-off: keyword matching is crude, so a vague goal gets a role template rather than a tailored list.
- **Agent's role:** the agent proposed this job for the LLM and the failure handling; I picked Anthropic Claude Haiku as provider. It found the SDK retries and the newest API's lack of `temperature`, and turned both off.
- **Commits:** `f3c7509`, `d0de2ef`, `7e056ee`, `1c59bb7`, `1cfe808`, `9c35bcc`, `fa71985`, `691548f`
- **Looking back:** _to fill in at the end_

### D12. Harden the LLM step: circuit breaker, failure drills, tagged prompt, reasons and metrics

- **When:** day 1
- **Area:** agent feature
- **Context:** D11 handles one failed call well, but an outage still costs every request a full timeout, the reason for a fallback is buried in notices, typed text sits loose in the prompt, and a failure can only be shown by breaking the key.
- **Options considered:** Resilience4j or a small hand-written circuit breaker; a Spring profile that breaks the real client, or drills that replace only the provider call; free-text notices or a typed fallback reason.
- **Choice:** a hand-written breaker (3 goals in a row that fail to reach the model pause it for 60 s, then one trial call). A `FailureDrill` (timeout, 401, 529, prose, invented skills) replaces the provider call when `pathwise.agent.drills` is on (demo profile), so the real timeout, retry, validation, breaker and fallback run on it. A `FallbackReason` enum gives one plain sentence for the UI and API. The goal goes between `<goal>` tags it cannot close, and model text is capped. Micrometer counts goals by source and reason, times each call, and gauges the breaker.
- **Why:** an outage now costs three slow requests, not all of them; the video can show each failure on purpose without touching keys. Trade-off: the breaker is per instance and in memory, enough for one demo server; a bad answer does not trip it, because the model is up.
- **Agent's role:** the agent picked these from a list of hardening ideas, wrote them with tests for each failure path, and kept the UI change to the coach card.
- **Commits:** `3fd5fa5`, `1ce9a34`, `aa61db9`, `1d1bbdc`, `a87437a`
- **Looking back:** _to fill in at the end_

### D13. Head starts: curated rules for what a known skill lets you skip

- **When:** day 1
- **Area:** extension
- **Context:** a Kotlin developer learning Java should not be quoted beginner hours. The extension "what you can skip because you know X" needs to cut hours and say why.
- **Options considered:** ask the LLM per profile; treat related skills as already known; a hand-curated rule file of pairs.
- **Choice:** `catalog/head-starts.json`, 43 rules: known skill and minimum level, target skill, the level it counts as (`startsAt`), the share of the remaining effort it saves (capped at 90%), plus why, what to skim and what to focus on. The gap analysis applies the rule that saves the most; a head start that reaches the target skips the step. Gaps report `headStarts` and `hoursSaved`; path steps keep their head start in a JSON column.
- **Why:** deterministic, explainable and testable, and it works offline like the rest of the core. Trade-off: the percentages are my estimates, and pairs outside the file get nothing.
- **Agent's role:** the agent drafted the rules and the "skim" and "focus" lists for my review.
- **Commits:** `2ac6f32`, `7767c04`
- **Looking back:** _to fill in at the end_

### D14. Where to learn: a curated, link-checked resource catalog

- **When:** day 1
- **Area:** extension
- **Context:** a path says what to learn, not where. Learners need a trustworthy next click for every step.
- **Options considered:** let the LLM suggest links at runtime; search an API; a hand-curated catalog.
- **Choice:** `catalog/resources.json`: per skill, one to three resources (official docs first, then free tutorials, courses and books) with kind, provider and a free flag. Every link was opened and its page title checked before it went in; the loader rejects unknown skills and non-https links. `GET /api/skills/{id}/resources` and `GET /api/profiles/{id}/path/resources`; the path and progress pages fold the links out per step.
- **Why:** LLMs invent plausible URLs, and a dead link in a demo costs more than a short list. Official sources move rarely. Trade-off: the list ages and needs a periodic link check; skills without an entry show none.
- **Agent's role:** the agent proposed the sources and checked every link; I asked for "where to learn" to be part of the path.
- **Commits:** `4fde44d`, `328afc9`, `40dd10a`, `e1cf480`
- **Looking back:** _to fill in at the end_

### D15. A few minutes a day before standup, with no catch-up after a missed day

- **When:** day 1
- **Area:** extension
- **Context:** the brief's daily-habit idea: a path that fits into a short slot each workday, and still works after a missed day.
- **Options considered:** a calendar of dated sessions that falls behind when you skip; a streak counter; a running budget of minutes on the current step. For what each bite says: a rotating course link (first try; I found it vague) or an ordered lesson plan.
- **Choice:** a `DailyRoutine` per profile (minutes a day, minutes into the current step, last session date). `GET /today` gives one specific page and one task: the next chapter of the skill's lesson plan (`catalog/lessons.json`, 17 skills, 209 checked links; long chapters split into parts, basics skipped with a head start), then a project to build; skills with no plan fall back to their first resource. `POST /today/done` moves on one session and marks the step done after its last. Workdays only. Starting it sets the weekly hours, so the path replans to match. A missed day is counted only to say "welcome back": the next bite stays the same size and the finish date moves.
- **Why:** nothing to fall behind on means nothing to feel guilty about, and the step and profile stay the single truth (D8). Trade-off: a plan can need more sessions than the step's estimate, so Today's finish date can be later than the path's; plans cover 17 skills, not 100.
- **Agent's role:** the agent designed the session model and the tone of the messages from my brief.
- **Commits:** `17d50cb`, `1216def`, `6f0ea2b`, `9407aed`
- **Looking back:** _to fill in at the end_

## Anything else

Optional: known limitations, shortcuts you took because of the five-day window, or what you'd build next.
