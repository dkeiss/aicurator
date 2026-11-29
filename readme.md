This project compares the Selenium self-Healing approach of Healenium with the AI-based approach of AICurator. The
comparison is based on a sample web application that requires healing for different versions of the frontend page. The
healing process is repeatable, allowing AICurator and Healenium to be compared.

# Setup

Requirements: **JDK 25**, **Docker** (Docker Desktop or Docker Engine with Compose), Chrome, and Node.js >= 22.22 for
frontend development. The Maven wrapper (`./mvnw`) brings its own Maven.

To use AICurator, you need one of the following:

1. **Anthropic key** (default): `export ANTHROPIC_API_KEY=...` (the legacy name `ANTHROPIC_KEY` still works).
2. **OpenAI key**: `export OPENAI_API_KEY=...` (legacy `OPENAI_KEY` / `CHATGPT_KEY`).
3. **Mistral key**: `export MISTRAL_API_KEY=...` (legacy `MISTRAL_KEY`).
4. **Local model**: start Codestral via **LM Studio** (`http://localhost:1234`) before running AICurator.

AICurator uses **Claude** (`claude-sonnet-5-5`) by default. Select another provider with
`-Dspring.profiles.active=chatgpt|mistral|local-mistral`; the models are configured in `ChatClientConfig.java`.

## Build

```sh
./mvnw clean verify                                   # backend, AICurator library (+ unit tests), test module
(cd app/frontend && npm install && npm run build)     # React SPA (Vite)
```

## Run the Demo Web Application

The backend needs an RSA key pair for JWT signing. Generate it locally; keep it
out of version control:

```sh
mkdir -p app/secrets
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out app/secrets/app.key
openssl pkey -in app/secrets/app.key -pubout -out app/secrets/app.pub
```

Start the demo from the `app` directory with `docker compose up --build -d` (frontend http://localhost:3000, backend
http://localhost:8080). If these ports are taken, override them:
`BACKEND_PORT=18080 FRONTEND_PORT=13000 docker compose up --build -d`. The compose file mounts the key pair into the
backend container. For a direct backend run, set `JWT_PRIVATE_KEY` and `JWT_PUBLIC_KEY` to `file:` resource
locations for the matching key files before starting the application. For frontend development run `npm start` in
`app/frontend` (Vite dev server on port 3000).

The previously committed signing key is compromised; rotate it anywhere it was
used. Rotating the key pair invalidates JWTs signed with the old private key.

## Run the Self-Healing Integration Tests

With the demo running, run `RunAll` from the IDE or via Maven:

```sh
./mvnw -pl integrationtest/self-healing-integration-tests -am verify -Plive -Dheadless=true
# non-default ports: -Dtaxi-share.url=http://localhost:18080 -Dtaxi-share.frontend.url=http://localhost:13000
```

The tests run with AICurator by default. LLM answers are cached in
`integrationtest/self-healing-integration-tests/target/promptCache.json`; delete it (or run `clean`) to force fresh
calls. To run the tests with Healenium, start its backend (`docker compose up -d` in
`integrationtest/self-healing-integration-tests/infra`) and add `-Dhealing.approach=healenium`.
Expected: AICurator passes all 11 scenarios, Healenium fails `Login (V4)` by design.

## Maintenance

The agent skill [project-maintenance](.claude/skills/project-maintenance/SKILL.md) describes the full update cycle
(dependency and image bumps incl. majors, build, SonarQube, live run against the LLM).

# Design of the project

## Design Demo Web Application

The web application allows users to share a taxi for a specific route, simulating processes like determining the route,
validating it, and calculating prices for reservations. The cost of a reservation decreases as more users join the ride,
and users get updates when the cost changes. The login and registration functionalities are fully implemented.
The application follows a single-page application (SPA) architecture for the frontend and a RESTful backend. The
frontend is built using React, Bootstrap and Vite, while the backend is developed using Spring Boot and includes an OAuth
server for login.

## Design Self-Healing Integration Tests

The tests were created using Cucumber and are divided into steps and pages. The Cucumber features describe the expected
behavior of the application. The steps contain the code to interact with the pages, create test data using the API, and
maintain the context. The pages contain the locators and methods to interact with the web elements. Runtime healing
occurs within the pages.

![test_package_structure.png](integrationtest/self-healing-integration-tests/doc/test_package_structure.png)

### AICurator

AICurator shares the same primary objective as Healenium: healing locators at runtime. When a locator cannot be found,
the Selenium exception is caught, and the healing process is initiated. Information for the prompt is collected,
including the failed locator, the body of the current HTML page, the PageObject code, and the called methods from the
test code. This extended context allows the LLM to generate a pull request for the repaired test code.

#### Step-by-Step Example

1. **Can't Access \#email**: The test execution starts, but the web page throws an error because it cannot access the
   element identified by \#email.
2. **Catch Exception**: The exception is caught in the code.
3. **Get Page Body**: AICurator retrieves the body of the web page.
4. **Get Further Context**: AICurator gets the PageObject code and the called methods from the test code.
5. **Find Solution by LLM**: AICurator consults the LLM to find a solution based on the page body and the error.
6. **Heal During Runtime**: AICurator applies the solution found by the LLM in real time.
7. **Pull Request (optional)**: After successful healing, AICurator sends an event with the updated test code, which can
   be used to create a pull request.

![aicurator-flow.png](integrationtest/self-healing-integration-tests/doc/aicurator-flow.png)

# Paper

My research on self-healing in Selenium Automation can be found here: [Self-Healing in Selenium Automation_Daniel_Keiss.pdf](paper/Self-Healing%20in%20Selenium%20Automation_Daniel_Keiss.pdf).