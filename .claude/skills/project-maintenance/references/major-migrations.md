# project-maintenance — major migrations (what they cost last time)

Sweep 2026-11: Boot 3.3/3.5 → 4.2, Spring AI 1.1 → 2.1, Java 21 → 25, Cucumber 7 → 8, Selenium 4.39 → 4.54,
REST Assured 6 → 7, javafaker → datafaker 3, Healenium web 3.5 → 3.7 / hlm-backend 3.4 → 4.0,
React 18 → 19, react-router-dom 6 → react-router 8, r3f-pack (webpack) → Vite 8.

## Spring AI 2.x

- Anthropic and OpenAI run on the **official SDKs**: `AnthropicApi`, `OpenAiApi`, `ResponseFormat` and the
  `ChatModel` enums (`CLAUDE_3_7_SONNET`, `GPT_5`) are gone. Key, base URL, timeout and retries move into the options:
  `AnthropicChatModel.builder().options(AnthropicChatOptions.builder().apiKey(..).model("claude-…").build())`.
  JSON schema for OpenAI: `.outputSchema(json)`.
- Mistral keeps `MistralAiApi`, but the model builder takes `.options(..)` instead of `.defaultOptions(..)`.
- Model ids are plain strings in [ChatClientConfig](../../../../integrationtest/aicurator/src/main/java/de/dkeiss/aicurator/config/ChatClientConfig.java).
  Claude 5.5 models reject a non-default `temperature` (HTTP 400) — do not set one; GPT-5 likewise, and it needs
  `maxCompletionTokens`. Check the current ids against the provider docs on every sweep.
- The test context is plain Spring (`@ContextConfiguration(classes = TestConfig.class)`), no Boot auto-config: Spring
  AI's `spring.ai.*` properties do **nothing** here, everything is built by hand in `ChatClientConfig`.

## Spring Boot 4 / Hibernate 7 (backend)

- Starters renamed: `spring-boot-starter-web` → `-webmvc`, `-oauth2-resource-server` → `-security-oauth2-resource-server`.
- Hibernate 7: `repository.save(new Role(1L, "user"))` on an `@Id @GeneratedValue` entity is treated as a detached
  merge and fails with `ObjectOptimisticLockingFailureException … Row was already updated or deleted`. Save new
  entities with `id = null`.
- H2 2.4+ cannot open files from 2.3; the datasource is in-memory (`jdbc:h2:mem:`) for exactly that reason.
- Jackson 3 (`tools.jackson`) is Boot's default; `com.fasterxml.jackson.annotation.*` stays valid, Jackson 2
  (`jackson-2-bom`) is still managed and used by REST Assured / jjwt-jackson / `PromptCache`.

## Test stack

- **Cucumber 8:** `cucumber-junit` (JUnit 4 runner) is deprecated for removal → `cucumber-junit-platform-engine` +
  `junit-platform-suite`; `RunAll` is a `@Suite` with `@IncludeEngines("cucumber")`. `org.junit.Assert` → AssertJ.
- **REST Assured 7:** the GPath engine is a separate artifact `io.rest-assured:json-path-gpath` — without it every
  `.body("message", …)` fails with `no JSON path engine is on the classpath`.
- **javafaker** is dead (snakeyaml conflicts) → `net.datafaker:datafaker`; `name().username()` and
  `internet().password()` moved to `credentials().username()` / `credentials().password()`.
- **Healenium:** `healenium-web` and `hlm-backend` are released as a pair, bump both (Phase 3).

## Frontend

- r3f-pack (webpack wrapper) was replaced by Vite: `index.html` lives in the project root with
  `<script type="module" src="/src/index.jsx">`, `%PUBLIC_URL%` is gone, files containing JSX need the `.jsx`
  extension, the build goes to `dist/`.
- react-router 7+ merges `react-router-dom` into `react-router` (imports from `"react-router"`); v8 needs React ≥ 19.2
  and Node ≥ 22.22. The `withRouter` HOC (`src/common/WithRouter.jsx`) keeps the class-era components working.
- React 19: no source change was needed (`createRoot` already in use).
