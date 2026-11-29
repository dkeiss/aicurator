# project-maintenance — Phase 6 live-run traps

| Symptom | Cause | Fix |
|---|---|---|
| `Bind for 127.0.0.1:8080 failed: port is already allocated` on `compose up` | another project's container owns the port | `BACKEND_PORT=… FRONTEND_PORT=… docker compose up --build -d` and pass `-Dtaxi-share.url` / `-Dtaxi-share.frontend.url`; never stop the foreign container |
| API steps fail with `Expected status code <200> but was <401>` while UI steps pass | a request bypasses `AbstractSteps.createRequest()` and hits RestAssured's default `localhost:8080` (= the foreign service) | every REST call goes through `createRequest()` (sets `baseUri`) |
| Every scenario `IllegalState Failed to load ApplicationContext` | see `target/surefire-reports/*.txt` → `Caused by` | usually a dependency mismatch after a bump (Phase 1, Boot parent / `selenium.version`) |
| `IllegalArgumentException: Invalid By string: By.xpath(…)` | the LLM answered with a format the parser did not expect (nested quotes, no quotes) | `LocatorHealer.createBy` accepts both; add the new shape to `LocatorHealerTest`, tighten the prompt in `locator-prompt-large.st` |
| `ElementClickInterceptedException` in headless runs | headless Chrome defaults to an 800×600 window, the navbar covers the button | `--window-size=1920,1080` in `WebDriverConfig` (already set) |
| All green but `grep -c "Prompt Response:"` is 0 | answers came from `target/promptCache.json` (cache key = full prompt) | delete the file (or `clean`) before a run that is meant to prove the provider |
| `400 … credit balance is too low` / `401 invalid x-api-key` | provider account | environmental — report, top up, or switch profile (`-Dspring.profiles.active=chatgpt|mistral`) |
| Healenium run: `Login (V4)` fails | by design (Google button without id ranks higher) | expected result, not a regression |
| Healenium run: every scenario errors at driver creation | `hlm-backend` not up (`curl localhost:7878/healenium/report/` ≠ 200) | `docker compose -p aicurator-healenium up -d` in `infra`, wait ~20 s |

Reports: `integrationtest/self-healing-integration-tests/target/cucumber-html-report.html` and `…-json-report.json`.
The proposed code changes (healed page objects) appear as `CodeChangeEvent` log lines; a GitHub PR is only created
with `-Dtaxishare.github.enabled=true` plus token/repo properties.
