# SarkariHub

Government recruitment portal. Spring Boot 3, Thymeleaf, Spring Security, JPA (H2 for development, MySQL for production), Jsoup, PDFBox.

One application with two sides:
- **Public website** (`/`): home, categories, search, organizations, post pages with a phase timeline, comments, contact. Mobile bottom navigation.
- **Admin panel** (`/admin`): dashboard, calendar, tracking queue, alerts, organizations with scan URLs, recruitments, tasks, inbox, users, engine log.

You track each recruitment from **notification to final result**.

## Run it (development)

Requirements: JDK 17 or newer, Maven 3.9 or newer.

```bash
mvn spring-boot:run
```

Open http://localhost:8080 for the site and http://localhost:8080/admin for the admin.
The default profile is `dev`: an H2 file database in `./data`, and demo data (organizations, 8 recruitments, one comment, one message).

| Account | Email | Password |
|---|---|---|
| Admin | admin@example.com | Admin@12345 |
| Editor | editor@example.com | Editor@12345 |

These dev passwords exist only in the `dev` profile. Change them, or run with the `prod` profile.

Run the tests: `mvn test`.

## Run it (production)

1. Create a MySQL database (utf8mb4).
2. Copy `.env.example` to `.env` and fill it in. Set a strong `APP_ADMIN_PASSWORD` (or watch the log for a generated one on first start).
3. `mvn -DskipTests package` then `java -jar target/sarkarihub-1.0.0.jar` (profile `prod`), or use the Dockerfile.
4. Put it behind HTTPS (nginx or a load balancer). Session cookies are `Secure` in `prod`.
5. First start: use `spring.jpa.hibernate.ddl-auto=update` once to create the tables, then switch to `validate` (or add Flyway migrations).

## Configuration

Everything is in `src/main/resources/application.yml`, with `application-dev.yml` and `application-prod.yml` for profiles.
Any value can be overridden with an environment variable, for example `APP_ENGINE_ENABLED=false`, `APP_UI_PER_PAGE=20`.
See `DOCUMENTATION.md`, section 9, for every setting.

## Project layout

```
config/    security, rate limiting, login lockout, properties, first-run data
domain/    entities and enums
repo/      Spring Data repositories
service/   recruitments, tracking rules, tasks, calendar, alerts, helpers
engine/    scanner (new notices), phase tracker, adapters, dedup, scheduler
web/admin/ admin controllers        web/pub/ public controller
resources/templates/admin|public    Thymeleaf pages
resources/static/                   css and js
```

## Where to improve the engine later

`engine/SourceAdapter` is the extension point. Write another adapter (RSS, JSON API, a site specific parser, a headless browser), register it as a Spring `@Component` with a new `type()`, then choose it per URL on the organization page. To replace the whole engine, provide your own `ScanEngine` bean marked `@Primary`. Details: `DOCUMENTATION.md`, section 8.

## Honest status

This project was written without being able to compile it in the authoring environment (no access to Maven Central). Expect to fix a few small compile or template errors on the first `mvn compile`. The pure logic (tracking rules, text matching) has unit tests.
