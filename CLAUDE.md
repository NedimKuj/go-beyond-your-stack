# CLAUDE.md

## Git commits

- Author every commit as the repo owner's own git identity (the name and email from their local git config). Never commit as Claude.
- No `Co-Authored-By: Claude` line and no other AI attribution trailers in commit messages.
- Commit messages are imperative one-liners, e.g. `Add skill profile endpoint`.
- Keep commits atomic: one logical change per commit.
- When a commit carries out a logged decision, the only allowed extra line is the `Decision: Dn` trailer required by `.worklog/README.md`.
- Never squash, rebase or force-push shared history.

## Java style

This is a Java project written by someone whose home stack is Kotlin. Judges score how idiomatic the Java is, so write Java the way a Java team would, not Kotlin translated.

- Java 21 and Spring Boot 4. Use records for data carriers, sealed interfaces with pattern-matching `switch` for closed hierarchies, and `var` only where the type is obvious.
- Constructor injection only, no field `@Autowired` in production code. Bind settings with `@ConfigurationProperties` records, not scattered `@Value`.
- Validate input with Bean Validation (`@Valid`, `@NotBlank`, ...) at the API edge.
- `Optional` only as a return type, never as a field or parameter. No Kotlin-style null-safety, `let`/`apply` or extension-function helpers.
- Prefer the standard library and Spring over extra dependencies.
- Tests use JUnit 5 and AssertJ. Run `./mvnw verify` before committing.
- Never commit secrets. Read API keys from environment variables and keep only a `.env.example`.

## Work log

Log every real decision in `.worklog/README.md` (D1, D2, ...) in the same commit as the first code that carries it out, or earlier, and keep the file under 200 lines.
