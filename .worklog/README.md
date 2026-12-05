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
| Interface (API, CLI, UI, other) | |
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
- **Commits:** `3f8b736`, `97cf61e`
- **Looking back:** _to fill in at the end_

### D1. Title of the decision

- **When:** day 1, 2, 3, 4 or 5
- **Area:** for example architecture, data, testing, tooling, interface, agent setup
- **Context:** what problem or question you faced
- **Options considered:** the alternatives you weighed, at least two
- **Choice:** what you went with
- **Why:** the reasons, including trade-offs you accepted
- **Agent's role:** what you asked your coding agent to do here, and where you steered, corrected or overruled it
- **Commits:** short hashes of the commits tagged `Decision: D1`, filled in as you go
- **Looking back:** would you decide the same way? What would you change with more time?

### D2. Spring Boot 4.2 on Java 21, built with Maven

- **When:** day 1
- **Area:** tooling
- **Context:** the skeleton needs a Java version, a framework version and a build tool before any feature code.
- **Options considered:** Java 21 or Java 25 (both LTS); Maven or Gradle (Groovy or Kotlin DSL); Spring Boot 4.2 or the older 3.5 line.
- **Choice:** Java 21, Spring Boot 4.2 (current release), Maven with the wrapper committed.
- **Why:** Java 21 already has records, sealed types, pattern matching and virtual threads, which is all the language I need, and every tool supports it. Maven is the most common Java build and keeps Kotlin out of the repo, which a Gradle Kotlin DSL would bring back in. Boot 4.2 is current and lines up with Spring AI 2.x for the LLM step. Trade-off: Maven XML is verbose, and Boot 4 is new enough that some older examples online no longer apply.
- **Agent's role:** the agent proposed the versions and build tool and generated the skeleton. Its first test injected `RestClient.Builder`, which Boot 4 no longer auto-configures without the restclient starter; it switched to Boot 4's `MockMvcTester` with AssertJ, which reads more idiomatically anyway.
- **Commits:** `97cf61e`
- **Looking back:** _to fill in at the end_

### D3. Name the project Pathwise

- **When:** day 1
- **Area:** architecture
- **Context:** the skeleton used a placeholder name and package; the name shows up in the package, the README and the demo video.
- **Options considered:** LvlUp; SkillPath; Pathwise.
- **Choice:** Pathwise, package `com.nedkuj.pathwise`.
- **Why:** it says what the service does (a path, chosen wisely) without the gamified tone of LvlUp, and it reads well as a video title. Trade-off: none worth noting.
- **Agent's role:** the agent suggested SkillPath and Pathwise as alternatives to my LvlUp idea; I picked Pathwise and the package, and it renamed the skeleton.
- **Commits:** filled in as I go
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
