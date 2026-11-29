---
name: spring-boot
description: Spring Boot conventions for beans, configuration, layering, transactions, validation, error handling and tests. Use when touching Spring components or config.
---

# Spring Boot

Check the Boot version first (2.x vs 3.x differ: `jakarta.*` vs `javax.*`, Spring Security config style, `ProblemDetail`).

## Beans and layering
- Constructor injection, `final` fields, one constructor (no `@Autowired` needed). No field/setter injection.
- Stereotypes: `@RestController`/`@Controller`, `@Service`, `@Repository`, `@Component`, `@Configuration`.
- Controllers thin; business rules in services; no repositories in controllers unless the project already does.
- Avoid circular dependencies; fix the design instead of `@Lazy`.
- No `ApplicationContext.getBean`, no static access to beans.

## Configuration
- Structured settings: `@ConfigurationProperties` (+ `@Validated`) instead of many `@Value`.
- Environment-specific values in profile files (`application-<profile>.yml`) or environment variables. Never secrets in the repo.
- Do not add a property, bean, or profile unless the requirement needs it.

## Transactions
- `@Transactional` on service methods (public, called from another bean; self-invocation bypasses the proxy).
- `@Transactional(readOnly = true)` for read-only queries. Keep transactions short; no HTTP calls or file I/O inside.
- Rollback is automatic for unchecked exceptions only. Use `rollbackFor` for checked ones when required.
- Do not change existing propagation/isolation without understanding callers.

## Validation and errors
- Bean Validation (`@Valid`, `@NotBlank`, `@Positive`, `@Size`) on request DTOs; business rules in services.
- One central `@RestControllerAdvice`/`@ControllerAdvice`. Map exceptions to status codes there. Reuse the existing error format.
- Never return stack traces or exception messages that expose internals.

## Logging and observability
- SLF4J logger per class. Parameterised messages. No sensitive data.
- Actuator endpoints only if already used; never expose sensitive ones publicly.

## Testing
- Lowest test slice that proves the behaviour: plain unit test -> `@WebMvcTest` (controller) -> `@DataJpaTest` (repository) -> `@SpringBootTest` (wiring/end-to-end).
- Tests use the `test` profile with H2. Use `@MockitoBean`/`@MockBean` (per Boot version) only for external boundaries.
- Do not load the full context for logic that a unit test can prove.

## Avoid
- Business logic in `@Configuration`, controllers, or templates.
- `@Async`, caching, scheduling, events without a stated requirement.
- Swallowing exceptions in `@Scheduled`/`@Async` methods.
