# project-maintenance — version lookup

## Maven Central (stable only)

```bash
v(){ curl -s "https://repo1.maven.org/maven2/$1/maven-metadata.xml" | grep -oE "<version>[^<]+</version>" \
  | sed -E 's/<\/?version>//g' | grep -viE 'alpha|beta|rc|-m[0-9]|snapshot|cr[0-9]|^v' | sort -V | tail -1; }
for a in org/springframework/boot/spring-boot-starter-parent org/springframework/ai/spring-ai-bom \
         io/cucumber/cucumber-java org/seleniumhq/selenium/selenium-java org/projectlombok/lombok org/jsoup/jsoup \
         io/github/bonigarcia/webdrivermanager io/rest-assured/rest-assured net/datafaker/datafaker \
         com/epam/healenium/healenium-web org/kohsuke/github-api io/jsonwebtoken/jjwt-api org/modelmapper/modelmapper \
         org/apache/maven/plugins/maven-compiler-plugin org/apache/maven/plugins/maven-surefire-plugin \
         org/apache/maven/apache-maven org/sonarsource/scanner/maven/sonar-maven-plugin; do
  printf "%-60s %s\n" "$a" "$(v $a)"
done
```

What Boot already manages (do not pin separately unless newer is needed — then via Boot's property name):

```bash
curl -s https://repo1.maven.org/maven2/org/springframework/boot/spring-boot-dependencies/<BOOT>/spring-boot-dependencies-<BOOT>.pom \
  | grep -E '<(selenium|lombok|h2|jackson-bom|jackson-2-bom|groovy|junit-jupiter|maven-compiler-plugin|maven-surefire-plugin)\.version>'
```

`github-api` publishes `2.0-rc.*` / `2.0.0-alpha-*` as newest — stay on 1.x until a final 2.0 exists.

## Docker images

```bash
for r in library/eclipse-temurin library/maven library/node library/nginx library/postgres healenium/hlm-backend healenium/hlm-selector-imitator; do
  echo "== $r"; curl -s "https://hub.docker.com/v2/repositories/$r/tags?page_size=25&ordering=last_updated" \
    | node -e "const d=JSON.parse(require('fs').readFileSync(0,'utf8'));console.log(d.results.map(t=>t.name).join(' '))"
done
# does a concrete tag exist?
curl -s -o /dev/null -w '%{http_code}\n' https://hub.docker.com/v2/repositories/library/eclipse-temurin/tags/25-jre-alpine
```

- Java: newest **LTS** (25 as of 2026-11; 27 is non-LTS) for `java.version`, `maven:*-eclipse-temurin-<lts>` and
  `eclipse-temurin:<lts>-jre-alpine`.
- Node: newest even/LTS line (`node:26-alpine`), nginx: newest stable minor (`nginx:1.31-alpine`).
- Healenium: copy the tags from upstream `https://github.com/healenium/healenium/blob/master/docker-compose.yaml`
  (`curl -s https://api.github.com/repos/healenium/healenium/contents/docker-compose.yaml`, base64 `content`).
