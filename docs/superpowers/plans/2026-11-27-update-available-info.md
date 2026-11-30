# Update-available severity implementation plan

> **For agentic workers:** Use TDD; keep changes uncommitted unless explicitly asked.

**Goal:** Show available release and beta updates as INFO while keeping update-check failures as WARN.

**Architecture:** Change severity assignment in the shared `UpdateAvailableInspection`; preserve message text and update detection. All existing consumers (aircraft, plugins, scenery, scripts) use this inspection.

**Tech Stack:** Java 25, Maven, JUnit 5.

## Task 1: Classify update messages by outcome

**Files:**
- Modify: `xpman-api/src/main/java/com/ogerardin/xplane/inspection/impl/UpdateAvailableInspection.java`
- Test: `xpman-api/src/test/java/com/ogerardin/xplane/test/inspection/UpdateAvailableInspectionTest.java`

- [ ] Change test expectations first: release and beta offers, including manual-download offers, must be `INFO`; failed update discovery remains `WARN`.
- [ ] Run `mvn test -pl xpman-api -Dtest=UpdateAvailableInspectionTest`; confirm the offer-severity assertion fails against current behavior.
- [ ] Assign `Severity.INFO` to offer messages and retain `Severity.WARN` for the “Could not check updates” message.
- [ ] Re-run the focused test, then `mvn test`.
