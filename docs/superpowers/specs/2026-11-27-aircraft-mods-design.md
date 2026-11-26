# Aircraft Mods — Design

_2026-11-27 · design for automatic installation of engine mods and future aircraft patches (liveries, texture packs) into compatible aircraft folders_

---

## 1. Intent & Why

Today XPman's install wizard recognises aircraft, plugins, scenery, navdata, CIFP, FlyWithLua scripts, and tools. Each has a fixed extraction target (the `Aircraft/` folder, the `Plugins/` folder, …). 

But some archives are **not** standalone add-ons: they're content that belongs inside an *existing* aircraft's folder. Engine mods are the first example — Carda's PW4000 and GE CF6 mods for the JARDesign A330 / Calibra A330, which drop into the aircraft's `objects/` directory. Livery packs will follow the same pattern: an archive whose content merges into a specific aircraft folder.

The problem: the right target folder depends on *which compatible aircraft the user has installed*, and an archive may match more than one. The current framework has no notion of "pick an installed aircraft as install target".

The goal is a generic **aircraft mod** install path that works today for engine mods and tomorrow for livery packs, with a wizard step that asks the user to choose a target when more than one installed aircraft is compatible.

## 2. Goals, Non-Goals, Anti-Goals

**Goals**

- Recognise engine-mod archives (Carda PW4000 / GE CF6) and install them into a compatible aircraft folder.
- Allow the same framework to handle livery packs in the future without a new install flow.
- Show a target-selection step in the wizard when multiple compatible aircraft are installed.
- Auto-select and skip the chooser when exactly one compatible aircraft exists.
- Block installation with a clear error when no compatible aircraft is found.
- Wire into the existing `CalibraA330.MissingCardaEnginesInspection` so the warning goes away after install.

**Non-goals**

- Installing into multiple aircraft in one wizard run — user re-runs the wizard.
- Merging engine mods across different aircraft families (e.g. PW4000 mod into a Boeing) — the compatibility check rejects it.
- Bundling updates/versions for installed mods — a mod is just files; uninstall is "delete the folder".

**Anti-goals (what would make this a failure)**

- Installing an engine mod into a wrong aircraft silently (e.g. overwriting textures on a 737).
- Requiring the user to manually copy files to a specific path.
- Special-casing engine mods in the install wizard; the framework must be generic enough for liveries later.

## 3. Constraints

- The archive recognition pipeline (`ArchiveInstallSource.findInstallableType`) picks a single `InstallableType` by inheritance depth. The new type must fit into this pipeline.
- The current wizard uses `LinearFlow`; conditional pages require extending it to a custom `Flow`.
- `Aircraft.acceptsMod(Archive)` must be safe to call on *every* loaded aircraft during inspection — it cannot be slow, must not throw, and must tolerate aircraft whose folders are unreadable.
- Calibra's `MissingCardaEnginesInspection` already knows the Carda engine-mod folder names (`GE Engines`, `PW Engines`) — reuse them, don't duplicate.

## 4. Approaches

### A. Dedicated `EngineModInstallableType`

A new installable type that recognises only engine mods, hardcodes the two known mod variants, and ships with an `isCompatibleWith` check specific to JARDesign 330 / Calibra A330.

- Pros: very targeted, small diff.
- Cons: livery packs need an entirely different type and wizard flow later; the aircraft-compatibility check lives in the wrong place (in the installable type rather than the aircraft).

### B. Generic `AircraftModInstallableType` + `Aircraft.acceptsMod(Archive)` *(selected)*

A single installable type for any "content that merges into an aircraft folder". Each aircraft subclass declares which mod archives it accepts by overriding `acceptsMod(Archive)`. The installable type's job is only to recognise the archive *shape* (it has no `.acf` but looks like aircraft-folder content) and to delegate compatibility to the aircraft.

- Pros: one install path serves engine mods today and livery packs tomorrow; new aircraft only override one method; no wizard changes needed per mod type.
- Cons: slightly more abstraction up-front than A.

### Why A doesn't fit

A forces the installable type to know about every aircraft it's compatible with. Adding a third aircraft or a livery pack means editing the installable type. B puts the knowledge where it belongs — on the aircraft — and scales to new patch kinds without touching the installer.

## 5. Design

### 5.1 `Aircraft.acceptsMod(Archive)` — default `false`, overridden per subclass

```java
// on Aircraft
public boolean acceptsMod(Archive archive) {
    return false;
}
```

Each subclass that supports mods overrides this. For example:

- `CalibraA330` returns `true` when the archive contains a `JAR330 Base Folder/` root with an engine-subfolder marker (`objects/PW Engines/` or `objects/GE Engines/`), matching the folders already named in `CardaEngineMod`.
- A future `JarDesignA330` subclass overrides with the same shape check (they share the mod archive layout).
- A future livery pack could be recognised by a `liveries/` folder plus a metadata marker naming the target aircraft family.

The method must be pure and side-effect-free; it is called during inspection on every loaded aircraft.

### 5.2 `AircraftModInstallableType`

A new `InstallableType` in `com.ogerardin.xplane.install.types`.

**Recognition (`recognizes(archive)`).** An archive is an aircraft mod when:

1. It has no `.acf` file (it is not itself an aircraft).
2. It is not a plugin, scenery, navdata, CIFP, or tool archive (those checks return false first, via the inheritance-priority pipeline — this type extends nothing, so it sorts last among `InstallableType` matches and wins only when no other type does).
3. It has the shape of content meant for an aircraft folder: a top-level `objects/`, `liveries/`, or `Liveries/` directory; OR a known wrapper folder such as `JAR330 Base Folder/`.

The shape check is deliberately loose; the strict compatibility check happens via `Aircraft.acceptsMod` in `preconditions`.

**Description.** `"aircraft mod (engine mod, livery pack, …)"`, or a more specific string if the archive carries a recognisable name (e.g. `"Carda PW4000 engine mod"` when `objects/PW Engines/` is present).

**Preconditions.** Run the standard `AssertHasSingleRootFolder` + `SkunkcraftsUpdatableInspection`, then:

1. Walk `xPlane.getAircraftManager().getAircraftCompatibleWith(archive)` to get compatible aircraft.
2. **0 matches → `Severity.ERROR`:** "This mod is not compatible with any installed aircraft." Abort.
3. **1 match → INFO message** identifying the auto-selected aircraft, plus the would-overwrite result for that aircraft's folder.
4. **2+ matches → INFO message:** "This mod can be installed into N aircraft. You will be asked to choose one." The overwrite check is deferred to page 2b, after the user picks a target.

Note: the shape checks for `AircraftModInstallableType` are mutually exclusive with other types (an archive with `.acf` → aircraft, with `objects/` but no `.acf` → mod). If an archive matches both, it's an aircraft, not a mod — document this in tests.

**`install(xPlane, archive, target, progress)`.** Extract into the chosen aircraft's folder via the manager's existing `archive.extract(targetFolder, …)` primitive. The install method detects the wrapper folder (e.g. `JAR330 Base Folder/`) by looking for a root folder containing `objects/` or `liveries/`, strips it via `archive.extract(folder, subpath, progress)`. Then call `reload()` on the aircraft manager so the affected aircraft picks up new objects / liveries.

### 5.3 Target passing to install()

Add a default method on `InstallableType`:

```java
default void install(XPlane xPlane, Archive archive, Aircraft target, ProgressListener progress) 
        throws InstallationException {
    install(xPlane, archive, progress); // default ignores target
}
```

`GenericInstaller.install()` calls the 4-arg version always. Non-mod types ignore the target; `AircraftModInstallableType` overrides the 4-arg and uses it. Zero breakage on existing implementations.

### 5.4 `AircraftManager.getAircraftCompatibleWith(Archive)` — stateless query

```java
// on AircraftManager
public List<Aircraft> getAircraftCompatibleWith(Archive archive) {
    return getAircrafts().stream()
        .filter(a -> a.acceptsMod(archive))
        .toList();
}
```

Stateless, re-computed on each call. The chooser page has `xPlane` via the wizard, so it reads `xPlane.getAircraftManager().getAircraftCompatibleWith(archive)` directly to populate the list.

**State ownership (final):**

- `AircraftModInstallableType` — stateless. `preconditions()` calls `getAircraftCompatibleWith()` to emit messages but doesn't store the result.
- `ArchiveInstallSource` — no new state at all.
- `GenericInstaller` — only gains `setSelectedTarget(Aircraft)`. That's legitimately wizard-session state: the user's decision.

### 5.4 `GenericInstaller.setSelectedTarget(Aircraft)` — wizard-session state

`GenericInstaller.install(progress)` routes:

- Calls `InstallableType.install(xPlane, archive, selectedTarget, progress)` using the 4-arg default method on the interface.
- For non-mod types, the default implementation ignores the target and delegates to `install(xPlane, archive, progress)`.
- For `AircraftModInstallableType`, the overridden 4-arg method uses `selectedTarget` to determine the extraction folder.

The mutable target lives on `GenericInstaller` where it belongs — alongside the wizard session that created it.

### 5.5 Wizard changes

**Current flow:** `page1 (archive) → page2 (inspection) → page3 (install)`.

**New flow:** `page1 → page2 → page2b (target selection, conditional) → page3`.

**Conditional page.** Replace the `LinearFlow` in `InstallWizard` with a small custom `Flow` subclass (`AircraftModFlow`):

- Constructor takes the `InstallWizard` (which has `xPlane`).
- On `advance(currentPage)`, if `currentPage` is page 2: read the archive path from the wizard's settings, open it as an `ArchiveInstallSource`, compute `xPlane.getAircraftManager().getAircraftCompatibleWith(archive)`. If size > 1 and no target set yet → advance to page 2b. Otherwise → advance to page 3.
- Page 2b's `TargetSelectionController` writes the selection into `installer.setSelectedTarget(aircraft)` and re-runs the would-overwrite inspection for the selected target, displaying the result on page 2b before the user proceeds.

**Page 2b (`target_selection.fxml` + `TargetSelectionController`).**

- A `ListView<Aircraft>` or `TableView<Aircraft>` showing each compatible aircraft's display name and folder path.
- Radio-button-style single selection, first item pre-selected.
- Selection is written into `installer.setSelectedTarget(aircraft)`.
- A second table shows the overwrite result for the selected target (re-computed on selection change).
- `Validating` — `invalidProperty` is bound to `selectedItem == null`.

### 5.6 JARDesign A330 recognition (prerequisite for auto-install)

The mod archives were made for JARDesign's A330, which XPman does not currently recognise as a distinct aircraft. Without a `JarDesignA330` subclass, a user who has *only* the JARDesign aircraft (and not Calibra) would see "no compatible aircraft" and the mod couldn't install.

Add a minimal `JarDesignA330 extends Aircraft` subclass in `aircraft/custom/`, recognised by `acf/_author` / `acf/_studio` / `acf/_name` fields from the JARDesign ACF. Override `acceptsMod` to accept the Carda engine mod shape. The inspection for missing Carda engines can be added later (out of scope for this design) — the priority is just to make the aircraft a valid install target.

## 6. Files touched / added

**Added**

- `xpman-api/.../install/types/AircraftModInstallableType.java`
- `xpman-api/.../aircraft/custom/JarDesignA330.java`
- `xpman-fx/.../install/wizard/TargetSelectionController.java`
- `xpman-fx/src/main/resources/fxml/install_wizard/page2b.fxml`
- `xpman-fx/.../install/wizard/AircraftModFlow.java` (custom `Flow` subclass)

**Modified**

- `xpman-api/.../aircraft/Aircraft.java` — add `acceptsMod(Archive)` returning `false` by default.
- `xpman-api/.../aircraft/custom/CalibraA330.java` — override `acceptsMod` using the existing `CardaEngineMod` folder names.
- `xpman-api/.../aircraft/AircraftManager.java` — add `getAircraftCompatibleWith(Archive)`.
- `xpman-api/.../install/InstallableType.java` — add default method `install(XPlane, Archive, Aircraft, ProgressListener)` that delegates to the 3-arg version.
- `xpman-api/.../install/GenericInstaller.java` — add `setSelectedTarget(Aircraft)` + getter; call the 4-arg install method.
- `xpman-fx/.../install/wizard/InstallWizard.java` — switch from `setFlow(...)` to the new custom flow including page2b.

## 7. What's left to the builder

- Exact ACF field values (`acf/_author`, `acf/_studio`, `acf/_name`) for JARDesign A330 recognition — must be read from a real JARDesign ACF (not in this repo); the builder can either find one on the user's disk or leave JARDesign recognition as a follow-up.
- The `Flow` subclass API from ControlsFX — small surface, but the builder must read `org.controlsfx.dialog.Wizard.Flow` to implement `getNextPage` / `getPreviousPage` correctly.
- Whether the livery-pack recognition shape (`liveries/` + metadata marker) needs a version tag; deferred to the livery-pack feature.

## 8. Out of scope

- Batch install of the same mod into several aircraft.
- Auto-detection and upgrade of an already-installed mod (re-running the wizard is fine).
- UI for browsing / listing installed mods as a first-class collection (they appear implicitly as files inside the aircraft folder; `MissingCardaEnginesInspection` already surfaces their absence).
