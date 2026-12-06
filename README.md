# Pathwise

Personal learning paths on a skill graph: store a skill profile and a goal, see the gaps, follow a path, and track progress. A goal can also be written in plain words; Claude maps it to skills, with keyword matching as the fallback.

**Stack:** Java 21, Spring Boot 4.2, Maven, Spring Data JDBC with H2, Spring AI 2.1 with Anthropic Claude.

## Running it locally

You need Java 21. Maven comes with the wrapper.

```bash
cp .env.example .env    # then put your key in .env (optional, see below)
./mvnw spring-boot:run  # http://localhost:8080
./mvnw verify           # tests and coverage: target/site/jacoco/index.html
```

Open http://localhost:8080 for the web UI: create a profile (or click **Try a sample profile**), then walk through profile, gap analysis, learning path and progress. The same data is under `/api/...` as JSON. The **API** link in the footer opens the catalog at `/api`: every endpoint grouped by purpose, with what it takes, what it returns, its error codes and a form to try it, rendered from the OpenAPI description at `/v3/api-docs` (springdoc).

Data is kept in an H2 file under `./data`; delete that folder to start fresh.

### The LLM API key

The free-text goal feature (`POST /api/goals/interpret`) calls Claude with the key in `ANTHROPIC_API_KEY`. Set it in one of these ways:

- in a `.env` file in the repo root (`ANTHROPIC_API_KEY=sk-ant-...`), which the app reads at startup and git ignores;
- exported in your shell before starting: `export ANTHROPIC_API_KEY=sk-ant-...`;
- as an environment variable in your IDE's run configuration.

Never commit the key. Without one the app still runs: goals are matched by keywords, and the response says so. An optional `GEMINI_API_KEY` (free from Google AI Studio) adds Gemini as one more backup model; see below. Other settings (model, timeout, token cap, thinking effort, `pathwise.agent.enabled`) are in `src/main/resources/application.yml`.

### What the AI coach does

Each task goes through the same guarded call (`LlmGateway`): a timeout, a token cap, the answer checked by code before it is used, one retry with the reason, a circuit breaker per model, and a fallback in plain code that always answers.

Claude Haiku 5.5 thinks before it answers, and its thinking counts toward the token cap, so the gateway asks it for `low` effort (`pathwise.agent.effort`) under a 2,000-token cap. The longest answers are about 500 tokens of JSON. Explaining head starts writes one explanation per skill, so that task raises its own cap by 400 tokens a skill.

| Task | Where | API | When Claude can't answer |
|---|---|---|---|
| Read a goal written in your own words | AI coach card | `POST /api/goals/interpret` | Keyword matching on role templates |
| Check in before a step counts as done: three questions, then grades; two right answers mark it done | Learning path | `POST /api/profiles/{id}/path/steps/{skillId}/quiz`, then `POST .../quizzes/{quizId}/answers` | Questions from the step's lesson plan, graded by the key words an answer mentions |
| Recover a missed week: propose what to drop or aim lower on to win the hours back, for you to accept or reject | Progress (linked from Today after a long break) | `POST /api/profiles/{id}/recovery`, then `POST .../recovery/apply` to accept | Trims from the end of the path, one level or one skill at a time, never a skill another step needs |
| Explain each skip: why what you know carries over, and what is really different | Gap analysis | `GET /api/profiles/{id}/head-starts/explained` | Shows the curated head-start rule's own notes |
| Write today's bite as timed steps with an outcome you can check | Today | `GET /api/profiles/{id}/today/plan` | Lays out the lesson plan's own task as reading, doing and a short note |
| Argue about the step order: defend it or change it, never breaking a prerequisite | Learning path | `POST /api/profiles/{id}/path/order/discuss`, then `PUT .../path/order` to accept | Moves the step you named as far as prerequisites allow, and says what held it back |

### When the LLM fails

Answers degrade in four tiers: Claude Haiku 5.5 first, then a backup Claude model (`pathwise.agent.backup-model`, Claude Haiku 4.5 by default), then Gemini (`pathwise.agent.gemini`, Gemini 3.5 Flash-Lite, only when `GEMINI_API_KEY` is set), then the plain-code fallback. The next tier is asked when a model times out, is overloaded, is paused by its breaker or keeps giving answers the checks reject. A rejected or missing key holds for every model of that company, so it skips the Claude backup but not Gemini, which runs on Google's servers with its own key. The `provenance` in the API says which tier answered (`LLM`, `BACKUP_LLM`, `GEMINI` or `FALLBACK`) and which model. In the web UI each card only says whether the AI coach or the built-in rules answered, and why the rules did; which model answered, and what failed on the way, is on the AI coach health page.

Every fallback says why, in `fallbackReason` in the API and on each coach card, without naming a model or provider. After 3 calls in a row fail to reach Claude, that model's circuit breaker skips it for 60 seconds, then lets one trial call through. Counts and timings are at `/actuator/metrics/pathwise.agent.answers`, `/actuator/metrics/pathwise.agent.interpretations`, `/actuator/metrics/pathwise.agent.llm.attempts` and `/actuator/metrics/pathwise.agent.tokens`, and `/actuator/health` lists each model's breaker and today's tokens under `aiCoach`.

Limits keep one slow or busy moment from spreading:

- **Time budget.** Each attempt stops after 15 seconds, and a whole task after 30 (`pathwise.agent.total-timeout`) over every attempt and model, so the rules answer within half a minute whatever the providers do. The SDKs time out with the gateway, so a call it gave up on is not left running and billed.
- **Backoff.** After a 429, 529 or 5xx, the next attempt waits as long as the provider's `retry-after` header asks, or a growing, jittered pause from 0.5 to 4 seconds. A wait longer than the time left moves straight to the next tier.
- **Refusals.** A model that declines to answer is not asked again; the next tier is.
- **Calls at once.** At most 8 LLM calls run together (`pathwise.agent.max-concurrent-calls`, Spring's `@ConcurrencyLimit`); a call past that gets the rules at once instead of queueing.
- **Per profile.** One profile may ask the coach 30 times a minute (`pathwise.agent.requests-per-minute`); past that the API answers `429` with `Retry-After`, and the web UI shows when to ask again.
- **Daily tokens.** `pathwise.agent.budget.daily-tokens` caps the tokens spent in a day; past it, the rules answer until midnight. Off by default.
- **In the browser.** A coach card that fails to load turns into a retry card saying why; any other failed request shows an error toast. Nothing spins forever.

The **AI coach health** page (`/agent`, JSON at `GET /api/agent/resilience`) shows it live: the share of answers from Claude, the backup models and the rules, each model's breaker with its pause counting down, calls, usable share and latency, why the main model missed, the tokens and dollars each task spent against today's cap, and the latest answers. It reads the gateway's own metrics, refreshes every two seconds, and has a "test question" button that takes a failure drill.

### Agent evals

`src/test/java/.../agent/eval` holds fixed cases for all seven agent tasks (a goal that tries to rewrite the rules among them), each with what a right answer must get beyond the task's own checks. Two runs share them:

- **Offline**, part of `./mvnw verify`, no key: each case is played against scripted answers (good, invented then good, both models inventing, prose instead of JSON, an overloaded main model, every failure drill). It fails if any invented or malformed answer reaches the person. Report: `target/agent-evals/offline.md`.
- **Live**, on request: `ANTHROPIC_API_KEY=... ./mvnw test -Dtest=AgentLiveEvalTest -Devals=live -Devals.trials=3` puts every case to Claude through the real gateway and reports, per task, the share of runs that were valid, wrong or fell back, how many model answers the checks threw out as invented, and latency. Report: `target/agent-evals/live.md`. Add `-Devals.minValid=80` to fail below 80% valid.

To show each failure on purpose, start the demo profile:

```bash
./mvnw spring-boot:run -Dspring-boot.run.profiles=demo
```

Every coach card then has a "Failure drill" menu, and the API takes `?drill=` with `TIMEOUT`, `BAD_KEY`, `RATE_LIMITED` (a 429 asking for a one-second wait, which the retry honours), `OVERLOADED`, `MALFORMED_ANSWER` or `INVENTED_SKILLS`, which hit the main model only, so with a key the backup model shows it takes over, `CLAUDE_DOWN`, which hits both Claude models, so with a Gemini key Gemini shows it takes over, and `ALL_MODELS_OVERLOADED`, which hits every model. A drill replaces only the call to the provider, so the real timeout, retry, checks, circuit breaker and fallback run on it, and it works without a key. Run `BAD_KEY` three times to trip the breaker; the profile shortens its pause to 20 seconds.

---

_The challenge brief from the starter kit follows._

# Go beyond your stack  

**Build learning paths in an unfamiliar stack**

This repo contains the info to get you started with this challenge and submit your solution.

Questions go to the [#hackathon-2026](https://proxify.slack.com/archives/C0CM2646JDD) channel in the network Slack.

## Your distance and stacks

Your distance (close, medium, or far) and available stacks are on your dashboard in the Proxify Hackathons app. Pick one stack for your solution and start building with it.

## In this repo

- **`README.md`**: the one you and your agents are reading now.
- **`skills.json`:** the skill graph, a simplified version of Proxify's skill taxonomy.
- **`.worklog/README.md`:** the work log template.
- **`STACK_TIERS.md`:** the stack tiers table, showing the stacks in each distance for every home stack.

Clone this repo, then copy these files into your own new repository and build there. You can't push to this one. Your first commit in your own repository comes after kick-off.

## What you need

You need git and a coding agent signed in with your own account.

**Never keep a secret.** No keys, tokens or `.env` values in your repo, your logs or the data your service stores.

## The five core capabilities of your solution

All five core capabilities must be shown working on screen in your demo.

| Capability | It must |
|---|---|
| Skill profile | Store skills, levels, experience and goal (a role, a project or a new stack) of users. |
| Gap analysis | List the skills missing for the goal, starting from the skill graph. Additional skills can be added or removed. |
| Learning path | Show the path to achieve the missing skills. |
| Progress check | Tell when a step is done, what comes next, and what happens if the path changes. |
| Agent feature | Show how the use of LLM/agent changes the experience. |

Judges score every entry the same way. Your video must show the five core capabilities working. Then we score how idiomatic your code is in the stack you built in, and how well your agent feature works, including when an LLM call fails.

## Extensions

Done with the five core capabilities? Go further with features of your own, and show each one in your video. Extensions don't add points, but if two shortlisted entries are tied, the one with more extensions wins.

## Interface and running it

- Any interface works: API, command line or UI.
- Your README explains how to run it locally.

## Submission checklist

| Item | What we need |
|---|---|
| Repository | A link to your code in your own public repository. |
| README | Names the stack you built in and explains how to run the service locally. |
| Stack | The stack you built in, entered in the submission form. |
| Demo video | Up to 3 minutes, screen recording only. All five core capabilities running on screen. Host it anywhere (YouTube, Vimeo, Loom) and send the link. |
| Decision log | Your main decisions and why you made them. Use the template, keep it under 200 lines, and be kind to the humans that will read it. |
| Agent files | Your agent configuration as it lives in your repo (for example AGENTS.md, hooks, plugins, a `.claude` folder), plus any session logs your tool keeps. There's no set format. Remove paths, emails and account IDs from your logs before you submit. |
| Git history | Keep it as it is: don't squash, rebase or force-push. |

If your tool keeps no session logs, you can still submit your solution. The downside is that your agentic engineering practice will not be reviewed.

## Where to submit

Submit using the challenge page in the Proxify Hackathons app, **before Wed 9 Dec, 09:00 CET**. Results come on Mon 14 Dec, 12:00 CET.

## Rules reminder

- Solo.
- No client code or client data in your repo, your video or your examples.
- Your first commit comes after kick-off. Public templates, generators, libraries, plugins, and skills are fine; your own earlier code isn't, unless it's a public plugin or skill you wrote that other people already use.
- Build in one of the stacks that was assigned based on your distance tier. Solutions built in a different stack are discarded.
- Deadline: Wed 9 Dec, 09:00 CET.
