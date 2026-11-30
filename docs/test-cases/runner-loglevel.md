# Test cases: runner scripts and log level setting

| ID | Outcome | Steps | Expected |
|---|---|---|---|
| TC-L1 | OUT-L1 | Fresh install, log in as Super User, open Admin > Settings | "Application log level" shows INFO selected |
| TC-L2 | OUT-L2 | Choose DEBUG, Save, reload Settings | DEBUG selected; debug lines of the application appear in the console without restart |
| TC-L3 | OUT-L3 | Save WARN, restart the application | Only WARN and ERROR lines of the application are logged |
| TC-L4 | OUT-L4 | `PUT /api/admin/settings` with `"logLevel":"VERBOSE"` (or blank) | 400; level and other settings unchanged |
| TC-L5 | OUT-L5 | Log in as a regular user, open /admin/settings | Access denied |
| TC-L6 | OUT-L6 | Change the level, open Admin > Audit | A SETTINGS_UPDATE entry exists for the Super User |
| TC-L7 | OUT-L7 | Change only the level | Date format, retention days and cleanup flag keep their values |
| TC-L8 | OUT-L8 | `GET /api/admin/settings` as Super User | JSON contains `logLevel` |
| TC-R1 | OUT-R1 | Copy the jar next to `doc4ai_runner.sh`, set `JAVA_HOME` and `DB_*` in it, run it | App starts with the prod profile using those values |
| TC-R1b | OUT-R1 | Delete one `DB_*` line from the script and run it | The console asks for that value |
| TC-R2 | OUT-R2 | Run `doc4ai_runner.bat` on Windows | Same behaviour as TC-R1 and TC-R1b |
| TC-R3 | OUT-R3 | Read README "Run (prod profile)" | Runner usage is described |
