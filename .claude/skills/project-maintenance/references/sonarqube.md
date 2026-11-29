# project-maintenance — Phase 5: local SonarQube

Own container, own port: `sonarqube` (9001) and `atrader-sonarqube` (9000) belong to other projects on this machine.
Always recreate **our** container (the admin password is not persisted):

```bash
docker rm -f aicurator-sonarqube 2>/dev/null
docker run -d --name aicurator-sonarqube -p 127.0.0.1:9002:9000 -e SONAR_ES_BOOTSTRAP_CHECKS_DISABLE=true sonarqube:community
until curl -sf http://localhost:9002/api/system/status | grep -q '"status":"UP"'; do sleep 5; done
```

Admin password + token (URL-encode `@` as `%40`):

```bash
ADMIN_PW='Adm1nP@ss2026'
INITIAL_PW=admin   # SonarQubes öffentliches Erst-Login
curl -s -u admin:${INITIAL_PW} -X POST "http://localhost:9002/api/users/change_password?login=admin&previousPassword=admin&password=Adm1nP%40ss2026"
TOKEN=$(curl -s -u "admin:${ADMIN_PW}" -X POST "http://localhost:9002/api/user_tokens/generate?name=ci-$(date +%s)" \
  | node -e "console.log(JSON.parse(require('fs').readFileSync(0,'utf8')).token)")
```

## Java (Maven reactor) → project `aicurator`

```bash
./mvnw -B clean verify org.sonarsource.scanner.maven:sonar-maven-plugin:5.9.0.7382:sonar \
  -Dsonar.host.url=http://localhost:9002 -Dsonar.token="$TOKEN" -Dsonar.projectKey=aicurator -Dsonar.projectName=AICurator
```

`integrationtest/self-healing-integration-tests` sets `sonar.sources=pom.xml` / `sonar.tests=src/main/java`: the
module is the test suite (in `src/main` only because AICurator reads the page/step sources from there), so it is
analysed with the test rules — otherwise every AssertJ call shows up as `java:S5960`.

## Frontend + Dockerfiles (CLI scanner) → project `aicurator-web`

Settings and the documented exception: [tooling/sonar-web.properties](../../../../tooling/sonar-web.properties).

```bash
MSYS_NO_PATHCONV=1 docker run --rm --network container:aicurator-sonarqube -e SONAR_HOST_URL=http://localhost:9000 \
  -e SONAR_TOKEN="$TOKEN" -v "$(pwd -W):/usr/src" sonarsource/sonar-scanner-cli \
  -Dproject.settings=tooling/sonar-web.properties -Dsonar.working.directory=/tmp/scannerwork
```

(`$(pwd -W)` on Git Bash, `$PWD` elsewhere.) `sonar.issue.ignore.multicriteria.*.resourceKey` does not expand
`{a,b}` globs — one criterion per directory.

## List issues (CE poll first; no `jq`/`python` here)

```bash
P=aicurator   # or aicurator-web
until curl -sf -u "admin:${ADMIN_PW}" "http://localhost:9002/api/ce/component?component=$P" \
  | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));const s=d.current?.status;process.exit((s==='SUCCESS'||s==='FAILED')&&!(d.queue||[]).length?0:1)"; do sleep 3; done
curl -s -u "admin:${ADMIN_PW}" "http://localhost:9002/api/issues/search?componentKeys=$P&resolved=false&ps=500" \
  | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8')); console.log('Total:', d.total); d.issues.forEach((i,n)=>console.log(' ', n+1, i.severity, i.rule, '-', i.component.split(':').slice(1).join(':')+':'+i.line, '-', i.message));"
```

Fix, rescan, poll — expect `Total: 0` for both projects. Remove the container afterwards
(`docker rm -f aicurator-sonarqube`).

## Recurring rules

- **java:S6813** (field injection) — constructor injection.
- **java:S8786 / javascript:S8786** (regex with super-linear backtracking) — for LLM output prefer plain string
  parsing (`LocatorHealer.createBy`); for validation regexes use negated classes (`/^[^\s@]+@[^\s@]+$/`).
- **java:S4502** (CSRF disabled) — the API is stateless bearer-token only (no session, no HTTP Basic); documented
  `NOSONAR` in `SecurityConfiguration`. Re-enabling `httpBasic()` would invalidate that reasoning.
- **docker:S6471** (root user) — backend runs as user `app`, the frontend on `nginxinc/nginx-unprivileged`.
- **javascript:S9011** (button without `type`) — deliberate exception for the login/registration page variants
  (experiment fixtures; see the properties file). Fix it everywhere else.
