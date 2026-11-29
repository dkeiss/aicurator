---
name: project-maintenance
description: One-shot maintenance cycle for AICurator — bumps Java (Spring Boot, Spring AI, Cucumber, Selenium, …), the React/Vite frontend and the Docker images to their newest versions incl. majors, rebuilds, runs the unit tests, runs SonarQube locally (Docker) and fixes findings, then verifies the demo stack with a real AICurator run against the Anthropic key (and optionally Healenium). Use when the user asks "update everything and verify", "run full maintenance", "bump libs + sonar + live run", or any mix of bumps with build, Sonar and a live healing run.
---

# Project maintenance — AICurator

Phases 0–7 in order, each a commit-worthy unit. Keep moving, stop only on a real blocker, one-line status after
every phase. Nutzeranweisungen haben Vorrang (e.g. "nur Java", "ohne Sonar").

> **Environment:** Windows + Docker Desktop (Linux/macOS: Docker Engine/Desktop), Git Bash. Container runtime is
> **Docker**, not Podman — every command here is `docker` / `docker compose`. Chrome on the host (Selenium Manager /
> WebDriverManager fetch the matching driver). JDK **25** as `JAVA_HOME` (`~/.jdks/openjdk-25*` on this machine), Node
> ≥ 22.22 for the frontend.

Repo layout (Maven reactor in the root [pom.xml](../../../pom.xml), aggregator only — every module keeps its own parent):

| Path | What | Build |
|---|---|---|
| `app/backend` | Taxishare demo backend (Spring Boot, JWT, H2 in-memory) | Maven, Boot parent |
| `app/frontend` | Taxishare SPA with the V1–V4 page variants the healing is measured on | npm + Vite |
| `integrationtest/aicurator` | The AICurator library (Spring AI, Selenium decorator, prompts `*.st`) | Maven, Boot parent |
| `integrationtest/self-healing-integration-tests` | Cucumber suite in `src/main` (AICurator reads page/step sources from `src/main/java`) | Maven, Boot parent, profile `live` |
| `app/docker-compose.yml`, `integrationtest/.../infra/docker-compose.yml` | Demo stack; Healenium backend | Docker Compose |

```bash
export JAVA_HOME=~/.jdks/openjdk-25.0.2   # adjust to the installed JDK 25; Git Bash path syntax
```

---

## Phase 0 — Branch

Work on a branch from the latest master: `git fetch && git checkout -b chore/maintenance-YYYY-MM-DD origin/master`.

---

## Phase 1 — Java dependency bumps (incl. majors)

Versions live in the `<properties>` of the three module POMs plus the Boot parent version in each. Lookup loop (Maven
Central, stable only): [references/version-lookup.md](references/version-lookup.md).

- **Newest stable version, majors included.** Skip prereleases (`-M*`, `-RC*`, `-alpha`, `-beta`, `github-api 2.0-rc.*`).
- **Boot parent ↔ Spring AI:** every Spring AI version is built against one Boot version — bump all three Boot parents
  together with `spring-ai-bom.version`:

  ```bash
  curl -s "https://repo1.maven.org/maven2/org/springframework/ai/spring-ai-starter-model-anthropic/<AI>/spring-ai-starter-model-anthropic-<AI>.pom" \
    | grep -A2 'spring-boot-starter' | head -5
  ```

- **Override Boot-managed versions via Boot's property name, never only on the dependency.** Boot manages
  `selenium.version` (Selenium BOM), `lombok.version`, Jackson, Groovy, JUnit. A `<version>` on `selenium-java` alone
  leaves its modules (`selenium-remote-driver`, …) on Boot's older version → runtime `NoSuchMethodError`. Hence
  `<selenium.version>` in both test modules.
- **Integration-test module needs the Boot parent too.** Without it Jackson/Spring versions on the test classpath are
  "nearest wins" and Spring AI dies with `NoClassDefFoundError: com/fasterxml/jackson/annotation/JsonSerializeAs`.
- **Maven wrapper:** bump `distributionUrl` **and** `distributionSha256Sum` in `.mvn/wrapper/maven-wrapper.properties`
  (`curl -sL <distributionUrl> | sha256sum`); `./mvnw` refuses a mismatching hash.
- **Java LTS:** `java.version` in all three POMs and the `eclipse-temurin`/`maven` image tags (Phase 3) move together.
  JDK 23+ runs **no** annotation processor implicitly — Lombok must stay in `annotationProcessorPaths` of every module,
  otherwise the build fails with hundreds of "cannot find symbol log/getX".
- Major-migration notes that already cost time once (Spring AI 2 provider API, Boot 4 starters, Hibernate 7, REST
  Assured 7, Cucumber 8, datafaker): [references/major-migrations.md](references/major-migrations.md).

Quick check: `./mvnw -B clean compile` — **always `clean`**: stale `target/` classes make a broken bump look green.

---

## Phase 2 — Frontend (`app/frontend`)

```bash
cd app/frontend
for dep in react react-dom react-router react-hook-form react-modal axios bootstrap vite @vitejs/plugin-react; do
  printf "%-22s %s\n" "$dep" "$(npm view "$dep" version 2>/dev/null)"
done
```

Bump `package.json` to the newest majors, then:

```bash
rm -rf node_modules package-lock.json && npm install --no-audit --no-fund && npm run build
```

- `package-lock.json` is intentionally **not** versioned (`.gitignore`, removed in f5f4e43) and excluded from the
  Docker context; the image resolves versions with `npm install`. Pin with `^` ranges in `package.json` only.
- `npm warn install-scripts … not yet covered by allowScripts` → decide per package (`npm install-scripts ls`,
  `approve <pkg> --no-allow-scripts-pin` / `deny <pkg>`), commit the resulting `allowScripts` field.
- `npm warn tar TAR_ENTRY_ERROR` / `Cannot find module …/rolldown/dist/…` right after install → Windows file lock
  (IDE indexer, AV); delete `node_modules` and install again.
- **The DOM is the test contract.** Selectors in `integrationtest/.../pages/*Page.java` (V1 locators) and the
  intentionally changed V2–V4 pages must keep their shape: same `name`/`id`/`class` attributes, real `<input>`/`<button>`
  elements. A UI-lib bump that reshapes the DOM silently changes the healing results — check the Phase 6 numbers.
- The API base URL is baked in at build time (`VITE_API_URL`, default `http://localhost:8080`).

---

## Phase 3 — Container images (Docker)

Bump the base images to the newest tags (lookup: [references/version-lookup.md](references/version-lookup.md#docker-images)):

- `app/backend/Dockerfile`: `maven:<maven>-eclipse-temurin-<java>` → `eclipse-temurin:<java>-jre-alpine`
- `app/frontend/Dockerfile`: `node:<lts>-alpine` → `nginx:<stable>-alpine` (SPA fallback in `nginx.conf`)
- `integrationtest/self-healing-integration-tests/infra/docker-compose.yml`: follow the **upstream Healenium compose**
  (`hlm-backend`, `hlm-selector-imitator`, `postgres`) — `healenium-web` and `hlm-backend` are released as a pair.

```bash
cd app && docker compose build
```

Podman leftovers (`podman`, `podman-compose`, `containers.conf`, `:Z` volume flags) are replaced by Docker equivalents
whenever they show up (`grep -rIil podman . --exclude-dir={node_modules,target,.git}`).

---

## Phase 4 — Full build + unit tests

```bash
./mvnw -B clean verify
(cd app/frontend && npm run build)
```

Unit tests live in `integrationtest/aicurator/src/test` (e.g. `LocatorHealerTest` — the LLM's `By.*(...)` output
parser). The Cucumber suite does **not** run here (it needs the stack, Phase 6). New AICurator logic gets a unit test,
uniform cases as `@ParameterizedTest`.

---

## Phase 5 — SonarQube + fix findings

Own container `aicurator-sonarqube` on host port **9002** (other projects on this machine already use 9000/9001 and a
container named `sonarqube` — never `docker rm -f` foreign containers). Commands, token, issue listing, frontend scan:
[references/sonarqube.md](references/sonarqube.md). Fix until `Total: 0` for both projects (`aicurator`,
`aicurator-web`) or document a deliberate exception in the reference.

---

## Phase 6 — Live run: AICurator against Anthropic

1. Demo stack. Generate the JWT key pair once (`app/secrets`, git-ignored — see readme). Default ports 8080/3000; when
   taken (`docker ps --format '{{.Names}} {{.Ports}}'`), choose free ones — **do not stop foreign containers**:

   ```bash
   cd app && BACKEND_PORT=18080 FRONTEND_PORT=13000 docker compose up --build -d
   curl -s -X POST localhost:18080/api/auth/register -H 'Content-Type: application/json' \
     -d '{"username":"smoke","email":"smoke@x.de","password":"secret123","roles":["user"]}'   # → 200
   ```

2. Cucumber suite with AICurator (default profile = Claude; key from `ANTHROPIC_API_KEY`, fallback `ANTHROPIC_KEY`):

   ```bash
   rm -f integrationtest/self-healing-integration-tests/target/promptCache.json   # force real LLM calls
   ./mvnw -B -pl integrationtest/self-healing-integration-tests -am verify -Plive -Dheadless=true \
     -Dtaxi-share.url=http://localhost:18080 -Dtaxi-share.frontend.url=http://localhost:13000
   ```

   **Expected: `Tests run: 11, Failures: 0, Errors: 0`** (4 login, 2 registration, 1 API, 4 reservation scenarios;
   V2–V4 need healing). `grep -c "Prompt Response:"` on the output shows the real LLM calls (~9 with an empty cache).
   Other providers: `-Dspring.profiles.active=chatgpt|mistral|local-mistral`.

3. Optional comparison with Healenium:

   ```bash
   (cd integrationtest/self-healing-integration-tests/infra && docker compose -p aicurator-healenium up -d)
   ./mvnw -B -pl integrationtest/self-healing-integration-tests verify -Plive -Dhealing.approach=healenium -Dheadless=true \
     -Dtaxi-share.url=http://localhost:18080 -Dtaxi-share.frontend.url=http://localhost:13000
   ```

   **Expected: 10 of 11 pass, `Login (V4)` fails** — V4 is built to beat Healenium (see `login.feature`).

Traps: [references/live-run.md](references/live-run.md) (401 from a foreign service on 8080, `Invalid By string`,
`ElementClickInterceptedException`, credit errors, prompt cache).

**Credit/auth errors are environmental.** `400 … credit balance is too low` / `401 invalid x-api-key` means the
pipeline works up to the provider: say so, do not "fix" code for it.

Tear down afterwards: `docker compose down` in `app` and `docker compose -p aicurator-healenium down` in `infra`.

---

## Phase 7 — Commit & ship

One Conventional Commit summarising bumps, Sonar fixes and verification results (`chore(maintenance): …`). Stage
explicit paths (never `app/secrets`, `node_modules`, `target`, `dist`). Then push the branch and open a PR:
`gh pr create --base master --title "chore(maintenance): …"`, then `gh pr checks --watch`. CI is GitHub Actions only
([.github/workflows/ci.yml](../../../.github/workflows/ci.yml): Maven verify on JDK 25, frontend build, both Docker
images); it does not run the live suite, so Phase 6 stays a local gate. Merge (`gh pr merge --squash --delete-branch`)
only on green checks and only when the user asked for it.

When bumping versions, also bump the action majors in `ci.yml` (`gh api repos/<owner>/<action>/releases/latest
--jq .tag_name`) and keep `java-version` / `node-version` in line with Phases 1–3.

Update this skill and its references whenever a phase cost time because of something not written here.
