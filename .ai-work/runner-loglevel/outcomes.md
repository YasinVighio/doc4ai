# Outcomes - prod runner scripts + log level setting
Sources: developer request; docs/fsd.md#20.1 (logging), #18 (Admin Panel), App B (settings table).
Context: SettingsService (settings/SettingsService.java: key/value AppSetting, Super User only, audit "SETTINGS_UPDATE"), AppSettingsDto(dateFormat, rejectedRetentionDays, rejectedCleanupEnabled), AdminApiController GET/PUT /settings, AdminPageController /admin/settings, templates/admin/settings.html, config/LoggingConfig.java (sets org.codekraken.doc4ai to INFO at start). Existing tests: settings/SettingsServiceTests, web/AdminPagesTests, web/AdminRestTests.
Assumptions:
- L1 Levels: ERROR, WARN, INFO, DEBUG, TRACE; default INFO.
- L2 Applies to the application package `org.codekraken.doc4ai` (not framework/root loggers); takes effect immediately without restart; persisted and re-applied at startup.
- L3 Scripts live in repo root: doc4ai_runner.sh, doc4ai_runner.bat; they only launch the packaged jar with profile prod, interactive (stdin attached) so DB/Super User prompts work; env vars DB_* pass through.

| ID | Outcome | Given / When / Then | Kind |
|---|---|---|---|
| OUT-L1 | Default level | Given no stored value / Then level is INFO and settings page preselects INFO | happy |
| OUT-L2 | Change level | Given Super User / When saves level DEBUG on Settings / Then it is stored, shown on reload and the application logger level is DEBUG immediately | happy |
| OUT-L3 | Persisted across restart | Given stored level WARN / When app starts / Then application logger is WARN | happy |
| OUT-L4 | Invalid level | Given level "VERBOSE" or blank / When saved / Then rejected (400 REST / validation error), nothing changed | negative |
| OUT-L5 | Permission | Given non-Super User / When reads or changes settings / Then access denied (as for other settings) | permission |
| OUT-L6 | Audit | Given a level change / Then SETTINGS_UPDATE audit entry recorded | happy |
| OUT-L7 | Other settings intact | Given level changed / Then date format, retention, cleanup values unchanged and still saved together | regression |
| OUT-L8 | REST parity | Given GET/PUT /api/admin/settings (existing path) / Then payload includes logLevel | happy |
| OUT-R1 | Linux/macOS runner | Given doc4ai_runner.sh / When run / Then it finds the jar (next to the script or target/), requires Java, starts it with --spring.profiles.active=prod, forwards extra args, exits with the app's exit code, clear message if jar/Java missing | happy |
| OUT-R2 | Windows runner | Given doc4ai_runner.bat / Then same behaviour on Windows | happy |
| OUT-R3 | Documented | Given README / Then runner usage documented | happy |
