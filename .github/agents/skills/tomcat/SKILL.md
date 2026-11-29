---
name: tomcat
description: Embedded/standalone Apache Tomcat settings in Spring Boot - threads, limits, sessions, errors, proxy headers, WAR deployment. Use when touching server.* config or servlet-container behaviour.
---

# Tomcat

Boot embeds Tomcat. Configure it through `server.*` properties before writing Java customisation. Verify property names against the project's Boot version.

## Common properties
- Threads/connections: `server.tomcat.threads.max`, `server.tomcat.accept-count`, `server.tomcat.max-connections`, `server.tomcat.connection-timeout`.
- Request size limits: `server.max-http-request-header-size`, `server.tomcat.max-http-form-post-size`, `spring.servlet.multipart.max-file-size`, `spring.servlet.multipart.max-request-size`, `server.tomcat.max-swallow-size`.
- Graceful stop: `server.shutdown=graceful` with `spring.lifecycle.timeout-per-shutdown-phase`.
- Compression: `server.compression.enabled` and `server.compression.mime-types`.
- Access log: `server.tomcat.accesslog.enabled` (and directory/pattern). Do not log sensitive query strings or tokens.

## Sessions and cookies
- `server.servlet.session.timeout`, `server.servlet.session.cookie.http-only=true`, `...cookie.secure=true` (HTTPS), `...cookie.same-site=lax|strict`.
- Do not store large objects in the session. Session fixation protection stays enabled (Spring Security default).

## Errors and information disclosure
- `server.error.include-stacktrace=never`, `server.error.include-message=never` (or `on_param` only in non-prod). Use the app's error handling for user-facing messages.
- Do not expose Tomcat version/server banner; keep default error pages generic.

## Behind a proxy / load balancer
- `server.forward-headers-strategy=framework` (or `native`) so scheme/host/client IP are correct. Only trust forwarded headers from the known proxy.
- Set `server.servlet.context-path` only if the deployment needs it; templates must use `@{...}` URLs.

## WAR deployment (external Tomcat)
- Extend `SpringBootServletInitializer`; mark embedded Tomcat `provided`; packaging `war`. Check the Tomcat version matches the servlet API (Jakarta EE 9+ needs Tomcat 10+).
- Externalise config via environment/system properties, not by editing Tomcat's `server.xml` unless required.

## Avoid
- Custom `WebServerFactoryCustomizer` for something a property can do.
- Raising limits/threads "just in case". Change only with a stated requirement or measurement.
- Disabling security-relevant defaults (cookie flags, error-detail hiding) for convenience.
