# AGENTS.md

## Git Conduct

- **Never commit unless the user explicitly asks for it.** Leave completed work uncommitted in the working tree and report it; the commit decision (message, timing, granularity) belongs to the user. This overrides any skill or workflow that instructs committing.

## Build & Test Commands

```bash
# Full build (all modules, no tests — as CI does)
mvn -B -DskipTests clean package

# Run tests (only xpman-api and xpman-fx have tests; xpman-fx-dist doesn't)
mvn test

# Single-module test
mvn test -pl xpman-api

# Single test class
mvn test -pl xpman-api -Dtest=ParserTest
```

- **Installers are opt-in.** `xpman-fx-dist` skips its 8 installer-producing plugins by default (`<installers.skip>true</installers.skip>` in `xpman-fx-dist/pom.xml`). CI activates them with `-Pinstallers` (or `-Dbuild.installers=true`). Without it, the repackaged uber-jar is still produced but no `.deb/.rpm/.dmg/.pkg/.exe/.msi`.
- The build uses **Maven CI-friendly versions** (`${revision}`, local default in the root POM) — see **Versioning** below. CI always overrides it with `-Drevision` computed by `scripts/ci-version.sh`.

- Many xpman-api tests access a real X-Plane installation discovered via auto-detection of common install locations (or optionally `XPMAN_XPLANE_ROOT` env var). Tests use `@EnableOnLocalXPlane` / `@EnableOnLocalXPlane11` / `@EnableOnLocalXPlane12` / `@EnableOnAircraftPresent` / `@EnableOnSceneryPresent` to skip when requirements aren't met.
- There is **no lint** or **typecheck** step beyond the compiler. The project previously had SonarCloud/Codacy but both have been removed.

## Architecture

**3 Maven modules (build order):**

| Module | JPMS Module | Purpose |
|---|---|---|
| `xpman-api` | `xpman.api` | Pure Java API — domain model, file parsers, inspection framework, install logic |
| `xpman-fx` | `xpman.fx` | JavaFX desktop UI — FXML views, controllers, wizards, custom cell factories |
| `xpman-fx-dist` | *(none)* | Distribution packaging — repackaged uber-jar → platform installers (.dmg/.pkg, .exe/.msi, .deb/.rpm) via **jpackage**; the macOS DMG is built with **dmgbuild** |

- **Java 25** source/target (`maven.compiler.release=25`); requires JDK 25 to build.
- **JPMS** is enforced — both xpman-api and xpman-fx have `module-info.java`. Most dependencies are explicit JPMS modules; only **`petitparser-core`** is a filename-based automatic module (declared under `// filename-based automodule` in `xpman-api/module-info.java`). Zip handling uses the JDK's own `java.util.zip`.
- **No Spring DI container.** `XPlane(folder)` is the root object that manually constructs all managers. `spring-expression` (currently 7.0.8) is used only for SpEL evaluation in cell factories — it is the only SpEL consumer. The Spring Boot Maven plugin is used only for repackaging into an uber-jar (`JarLauncher`), NOT for a Spring app.
- **Lombok** is heavily used: `@Data`, `@Slf4j`, `@Getter(lazy=true)`, `@SneakyThrows`, `@Delegate`, `@Builder`, `@UtilityClass`.
- **Gson** for JSON (not Jackson). User config persisted to the dotfile `~/.xpman`.
- **FXML** for all UI views — controllers follow naming convention matching the FXML file. Resource root is `xpman-fx/src/main/resources/fxml/`.
- `IntrospectionHelper.getBestSubclassInstance()` uses ClassGraph to scan the classpath for specialized domain subclasses at runtime (e.g. `ZiboMod738 extends Aircraft`).

## Architecture Patterns

- **Manager pattern**: Every domain aggregate (aircraft, plugins, scenery, navdata, tools) has a `Manager<T>` base with lazy loading, event dispatch (LOADING/LOADED), and `reload()`.
- **Inspection framework**: `Inspection<T>` is a functional interface composed via `.and()`. Domain objects implement `Inspectable`. Naming convention: the `Assert*` prefix is reserved for inspections that set the abort flag (`AssertHasSingleRootFolder`, `AssertIsValidArchive`, `AssertFlyWithLuaInstalled`); non-blocking checks use the `*Inspection` suffix instead (`WouldOverwriteInspection`, `SkunkcraftsUpdatableInspection`, `MissingSystemLibrariesInspection`). Note that `Severity.ERROR` blocks the wizard's Next button without setting the abort flag, so an `*Inspection` may emit errors and still not short-circuit the chain.
- **InstallSource/InstallTarget**: Strategy pattern for archive-based installation with auto-detection of archive content type.
- **Custom event system**: Lightweight `EventDispatcher<E>` with `EventListener<E>` — no framework.
- **Platform polymorphism**: The `Platform` interface is extended with default methods for platform-specific behavior (e.g. `getCandidateInstallBaseFolders`); each `MacPlatform`/`WindowsPlatform`/`LinuxPlatform` overrides as needed. Always prefer adding a method to the `Platform` interface over `if/else` on platform type.

## Style Policies

- **Zero boilerplate.** Aim for concise code; leverage Lombok, records, and language features to eliminate ceremony.
- **Polymorphism over conditionals.** Always prefer polymorphism to `switch`/`if-else` when it makes sense — dispatch via interfaces, enums with behavior (e.g. a label-bearing enum rendered directly instead of a switch in the cell factory), or strategy pattern.
- **Java idioms.** Use `Optional`, streams, `sealed` types, pattern matching, and other modern Java conventions where they improve clarity.
- **Functional style.** Prefer functional programming where possible — e.g. streams instead of loops, method references over lambdas, immutable collections.
- **JavaFX bindings.** Use property bindings instead of manual listener/callback wiring wherever the relationship is declarative.
- **Javadoc on all classes.** Keep it concise and helpful — one-liner purpose, no `@author`, no redundant `@param`/`@return` noise. Skip Javadoc on self-evident records/enums.

## JPMS Notes

- `xpman-fx` opens packages to `javafx.base`, `javafx.fxml`, `spring.expression`, and `com.google.gson` for reflection access.
- `com.ogerardin.xpman.scenery_organizer` is opened **unqualified** (to all modules, including the unnamed module) so SpEL's `ReflectivePropertyAccessor` can `setAccessible` on `BuiltinSceneryClass` when running under IntelliJ's classpath layout (where Spring jars land in the unnamed module). A qualified `opens ... to spring.expression` is insufficient there.
- The runtime `--add-opens=javafx.graphics/javafx.scene=org.controlsfx.controls` (ControlsFX compatibility) is passed via the jpackage `<javaOptions>` in `xpman-fx-dist/pom.xml` (per-OS profile). The legacy `xpman.l4j.ini` was removed with the launch4j migration.
- **IDE dev runs need the same flag manually**: ControlsFX's `Wizard.readSettings()` reflectively calls `Parent.getChildren()`, so an IntelliJ (or plain `java`) modular launch of `com.ogerardin.xpman.XPmanFX` must add `--add-opens=javafx.graphics/javafx.scene=org.controlsfx.controls` to its VM options — otherwise navigating a wizard fails with `InaccessibleObjectException`. jpackage builds already include it.
- Linux shared-library prerequisites are **declarative warnings only**, never auto-installed: `MissingSystemLibrariesInspection` turns a list of `SystemLibraryRequirement`s into WARN messages, and an `InstallableType` opts in by appending it in its own `preconditions()` override (only `FlyWithLuaInstallableType` does, mirroring the `SimLoadManagerInstallableType` idiom). `Platform.isSharedLibraryPresent` defaults to `true` (permissive) and is implemented only in `LinuxPlatform` via a lazy `ldconfig -p` probe, matching soname by **prefix** so `.so.3`/`.so.4` variants satisfy a `libglut.so` requirement. If `ldconfig` is unavailable, the probe caches `null` and every library is reported present — a missing probe skips the warning rather than falsely claiming the library is absent.

## macOS DMG (dmgbuild)

- The macOS DMG is built with **dmgbuild** (a Python tool), **not** jpackage: the mac profile's `dmgbuild` exec-maven-plugin (phase `package`) runs `xpman-fx-dist/assets/mac/dmgbuild/build-dmg.sh` from the `.app` image produced by jpackage. The build is **strict** — if dmgbuild fails, the Maven build fails.
- `build-dmg.sh` creates a Python venv at `xpman-fx-dist/target/.dmgbuild-venv` (PEP 668 blocks system pip) and installs dmgbuild there on first run; it finds Homebrew Pythons (`python3.14`…`python3.10`) or `/usr/local/bin/python3.{13,12}`.
- DMG appearance is defined by `assets/mac/dmgbuild/settings.py` and reproduced **pixel-perfect** from the old jpackage DMG (window rect, icon grid positions, icon/text size, background, volume icon). `background.tiff` and `VolumeIcon.icns` are committed byte-identical artifacts.
- `settings.py` is `exec`'d by dmgbuild with the options dict as its namespace: `defines` (from `-D key=value` on the CLI) is available, but **`__file__` is NOT** — always use `defines["SCRIPT_DIR"]` for paths, and `build-dmg.sh` must pass `-D SCRIPT_DIR="${SCRIPT_DIR}"`.
- Do **not** add an `@2x` background sibling next to `background.tiff` — dmgbuild would invoke `tiffutil` and produce a different file than the committed one.

## Versioning

- **Tag-based, git-authoritative.** A Git tag `X.Y.Z` (strict semver) pushed to `main` is the version. No tag → a snapshot `X.Y.(Z+1)-SNAPSHOT` where `X.Y.Z` is the highest semver tag (fallback base `1.0.0` → `1.0.1-SNAPSHOT`).
- **`scripts/ci-version.sh`** is the single source of truth: given an optional REF argument (a tag or branch name, typically `$GITHUB_REF_NAME`) it prints/`export`s `REVISION`, `GH_VERSION`, and `IS_SNAPSHOT`. It can be executed or sourced, but sourcing requires **bash** (uses `BASH_SOURCE`; fails under zsh — CI uses bash). It uses `git tag --sort=version:refname`, so it needs a checkout with tags (`fetch-depth: 0` on GHA). `GH_VERSION` is the same as `REVISION` for releases; for snapshots it appends `-sha.XXXXXXX` for unique GitHub release tags. Resolution: semver tag → release as-is; `release/X.Y` branch → `X.Y.(Z+1)-SNAPSHOT` where `X.Y.Z` is the latest tag in that minor line (or `X.Y.0-SNAPSHOT` if none); any other untagged ref → patch-bump from the latest semver tag.
- **Maven CI-friendly versions**: the root POM defines the local default `<revision>` (currently `0.0.0-DEV`; must start with a digit — `javac` validates it as a JPMS module version, so plain `DEV` fails the build); all modules and inter-module dependencies reference `${revision}`. CI always overrides with `-Drevision="$REVISION"` — the POM default is only used for local builds. Maven ignores `+...` build metadata, so `GH_VERSION` is only used for GitHub Release tags, never passed to Maven.
- **Releases**: on a semver-tag push, GitHub Actions publishes a **release** (tag `X.Y.Z`) after deleting only that version's snapshot pre-releases (e.g. `1.1.0` deletes `1.1.0-SNAPSHOT`, leaves other snapshots untouched); on every `release/X.Y` branch push it publishes a snapshot **pre-release** (`--prerelease`). Each version keeps at most one snapshot pre-release: publishing a new snapshot deletes the previous one of that version; a semver release deletes all of that version's snapshots. Snapshot releases use `-sha.XXXXXXX` in the tag (`GH_VERSION`) so each commit gets a unique tag; release titles remain `X.Y.(Z+1)-SNAPSHOT (YYYY-MM-DD)`. Snapshot installer artifacts get `-SNAPSHOT` inserted before the extension (`.deb/.rpm/.dmg/.pkg/.exe/.msi`); the repackaged jars already carry `-SNAPSHOT` via `finalName`. `main` pushes build artifacts but publish no release.

## CI & Dependencies

- **GitHub Actions** is the sole CI and release publisher (see `.github/workflows/build.yml`), building Linux, macOS, and Windows on every `push` (any branch or tag) and on `pull_request`. A workflow-level concurrency group cancels superseded runs for the same ref. The `release` job only fires on `release/X.Y` branch pushes and semver-tag pushes (`refs/heads/release/*` or `refs/tags/*`): on every `release/X.Y` push it creates/recreates the snapshot pre-release; on a semver-tag push it creates the full release and deletes only that version's snapshot pre-releases. `main` pushes build artifacts but publish no release. All CI build steps pass `-Drevision="$REVISION"` (computed by the script from `$GITHUB_REF_NAME`) and `-Pinstallers`, and checkouts use `fetch-depth: 0` so `git tag` works. Runner toolchains (Maven, JDK 25, ImageMagick, Inno Setup, WiX, Python) are pre-installed on the images; JDK 25 is wired via runner env vars (`JAVA_HOME_25_X64` / `JAVA_HOME_25_arm64`) written to `GITHUB_ENV`/`GITHUB_PATH` (the `env` context does not expose them). Never use `[skip ci]`/`[ci skip]` markers: they skip **all** CIs.
- **Dependabot** manages version bumps (labels: `dependencies`, `java`).
- pecoff4j dependency comes from **Jitpack** repository (needed for reading Windows PE executables on non-Windows platforms).

## Testing

- Do not add UI tests. Tests in `xpman-fx` must remain non-visual; do not test JavaFX controls, stages, FXML wiring, user interactions, or UI presentation behavior.
- **JUnit Jupiter 5** + **Hamcrest** + **Mockito** (xpman-api only).
- `TimingExtension` logs test method execution times.
- Tests that need a real X-Plane install use `@EnableOnLocalXPlane*` annotations (in `com.ogerardin.test.util`) to skip automatically when no matching X-Plane installation is found; `@EnableOnAircraftPresent` and `@EnableOnSceneryPresent` additionally gate on specific add-on files.
- Test resources include sample X-Plane files (ACF, OBJ, scenery_packs.ini, server lists) in `xpman-api/src/test/resources/`.

## SonarQube Analysis

### Prerequisites

1. **Install sonar-scanner** - choose one of:
   - Package manager: `brew install sonar-scanner` (macOS), `apt install sonar-scanner` (Debian/Ubuntu), `choco install sonar-scanner` (Windows)
   - Manual download from https://docs.sonarsource.com/sonarqube/latest/analyzing-source-code/scanners/sonarscanner/
   - Docker image: `sonarsource/sonar-scanner-cli`

2. **Configure SonarQube server** - set environment variables:
   ```bash
   export SONAR_HOST_URL=<your-sonarqube-url>  # e.g., http://localhost:9000 or https://sonarcloud.io
   export SONAR_TOKEN=<your-authentication-token>
   ```

3. **Generate authentication token**:
   - Navigate to your SonarQube instance → My Account → Security
   - Generate a token with "Execute Analysis" permission
   - Store securely (e.g., in a secrets manager or shell profile)

### Running Analysis

**Option 1: Using the script** (recommended)
```bash
./generate-sonar-properties.sh
```

The script requires `SONAR_TOKEN` and optionally `SONAR_HOST_URL` (defaults to http://localhost:9000). It will:
1. Build the project with `mvn -B -DskipTests clean package`
2. Resolve all Maven dependencies using the reactor
3. Generate `sonar-project.properties` with the complete classpath
4. Run the SonarQube analysis

**Option 2: Manual analysis**
```bash
# Build the project
mvn -B -DskipTests clean package

# Run the scanner
sonar-scanner -Dsonar.host.url=$SONAR_HOST_URL -Dsonar.token=$SONAR_TOKEN
```

### Viewing Results

- **Dashboard**: `$SONAR_HOST_URL/dashboard?id=com.ogerardin.xplane%3Axpman`
- **Issues**: `$SONAR_HOST_URL/project/issues?id=com.ogerardin.xplane%3Axpman`

### Configuration

- **Properties file**: `sonar-project.properties` (auto-generated, do not edit manually)
- **Project key**: `com.ogerardin.xplane:xpman`
- **Coverage**: Not configured (tests skipped by default)

### Notes

- The analysis includes all compiled classes from both `xpman-api` and `xpman-fx` modules
- Test coverage is not measured (JaCoCo not configured) - SonarQube reports 0% but this is **unmeasured**, not verified
- The scanner resolves all Maven dependencies automatically via the Maven reactor
- Uncommitted changes will trigger "missing blame information" warnings (safe to ignore)
- SonarQube may report "unresolved imports" for Lombok-generated symbols (`@Slf4j` log field, etc.) - this is a known SonarQube limitation with Lombok code generation, not actual missing dependencies
- The script currently hardcodes `localhost:9000` and `0.0.0-DEV` artifact versions; manual analysis with environment variables is more portable

## User Manual

- The user manual lives in `docs/manual/` (Markdown chapters `00-*.md` … `12-*.md`). It is rendered to a PDF by `scripts/build-manual.sh` (pandoc + pinned Typst + pinned pandoc, Arimo font) and published via the CI `docs` job as a release artifact; on a semver-tag push, when the tag is the highest `X.Y.Z` version in the repo, the same script also syncs the chapters to the GitHub Wiki (`ogerardin/xpman.wiki`) using the built-in `GITHUB_TOKEN` (job-scoped `contents: write`).
- **After completing any work that affects documented features (UI changes, renamed commands, new options, changed behavior, bug fixes to documented flows), update the affected manual chapter(s) in the same commit.** Run `./scripts/build-manual.sh <version>` locally to verify the PDF still builds before committing.

### Manual writing style

- Write for users trying to complete tasks: concise but complete, with short sections, direct instructions, and consequences that affect their choices. Avoid implementation details and exhaustive lists of specialized add-on behavior; include exceptions only when they materially affect compatibility, user actions, or what an install, update, or uninstall changes.
- Use sentence-case headings and consistent product terms (for example, add-on, **Nav data**, and scenery package). Bold visible UI labels; use code formatting for filenames, paths, extensions, and keyboard shortcuts. Omit trailing ellipses when referring to UI labels.
- Use numbered lists for procedures, bullets for options, and short paragraphs. Use tables only for compact comparisons or shortcuts, not feature inventories.
- Left-align every table column with Markdown separator markers (for example, `|:---|:---|`). PDF table alignment and borders are set globally in `docs/manual/pdf-header.typst`; keep table styling consistent there rather than styling individual tables.
- Give screenshots useful alt text, avoid redundant screenshots, and don't rely on color alone to explain a status. Link to a canonical explanation instead of repeating a workflow in multiple chapters.
- After editing the manual, run `./scripts/build-manual.sh <version>` and check the PDF and generated Wiki for broken links, readable tables and screenshots, and awkward page breaks.
