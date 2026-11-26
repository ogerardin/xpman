# Aircraft Mods Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Enable automatic installation of engine mods (and future aircraft patches like livery packs) into compatible aircraft folders, with a wizard step to choose a target when multiple aircraft match.

**Architecture:** A generic `AircraftModInstallableType` recognises archives whose content merges into an aircraft folder. Each aircraft subclass declares compatibility via `acceptsMod(Archive)`. When multiple compatible aircraft exist, a new wizard page lets the user pick one.

**Tech Stack:** Java 25, JPMS, JavaFX, Maven, JUnit 5, ControlsFX Wizard API.

**Spec:** `/Users/olivier/Projects/Java/XPman/docs/superpowers/specs/2026-11-27-aircraft-mods-design.md`

## Global Constraints

- Java 25 source/target (`maven.compiler.release=25`)
- JPMS enforced — `xpman-api` and `xpman-fx` have `module-info.java`
- Lombok heavily used (`@Data`, `@Slf4j`, `@Getter`, `@SneakyThrows`, `@Builder`, `@UtilityClass`)
- JUnit Jupiter 5 + Hamcrest + Mockito for tests
- No Spring DI container — `XPlane(folder)` is the root object
- FXML for all UI views
- Zero boilerplate — leverage Lombok and language features
- Polymorphism over conditionals

## Review Focus

1. **Archive with both `.acf` and `objects/`** — should be recognised as aircraft, not mod. The `AircraftModInstallableType.recognizes()` must return false when `.acf` is present. Pin to Task 4 step 3.

2. **Archive with no compatible aircraft** — `preconditions()` must return ERROR, wizard Next disabled. Pin to Task 4 step 4.

3. **Archive with exactly one compatible aircraft** — auto-select, skip chooser page, install proceeds. Pin to Task 6 step 3.

4. **Archive with multiple compatible aircraft** — show chooser page, user picks one, install proceeds. Pin to Task 6 step 4.

5. **Extraction wrapper folder** — `JAR330 Base Folder/` prefix must be stripped during install. Pin to Task 4 step 5.

---

## Task 1: InstallableType Interface — Add 4-arg install with target

**Files:**
- Modify: `xpman-api/src/main/java/com/ogerardin/xplane/install/InstallableType.java`
- Modify: `xpman-api/src/main/java/com/ogerardin/xplane/install/GenericInstaller.java`
- Test: `xpman-api/src/test/java/com/ogerardin/xplane/test/install/GenericInstallerTargetTest.java`

**Interfaces:**
- Consumes: existing `InstallableType.install(XPlane, Archive, ProgressListener)`
- Produces: new default method `InstallableType.install(XPlane, Archive, Aircraft, ProgressListener)`; `GenericInstaller.setSelectedTarget(Aircraft)` + getter

- [ ] **Step 1: Write the failing test**

Create `GenericInstallerTargetTest.java`:

```java
package com.ogerardin.xplane.test.install;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import com.ogerardin.xplane.install.GenericInstaller;
import com.ogerardin.xplane.install.InstallableType;
import com.ogerardin.xplane.install.InstallationException;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.concurrent.atomic.AtomicReference;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.sameInstance;

class GenericInstallerTargetTest {

    @Test
    void installWithTargetCalls4ArgMethod() throws InstallationException {
        Aircraft target = Mockito.mock(Aircraft.class);
        AtomicReference<Aircraft> receivedTarget = new AtomicReference<>();

        InstallableType type = new InstallableType() {
            @Override
            public String description() { return "test"; }

            @Override
            public boolean recognizes(Archive archive) { return true; }

            @Override
            public com.ogerardin.xplane.inspection.InspectionResult preconditions(XPlane xPlane, Archive archive) {
                return com.ogerardin.xplane.inspection.InspectionResult.empty();
            }

            @Override
            public void install(XPlane xPlane, Archive archive, ProgressListener progress) {
                throw new UnsupportedOperationException("should call 4-arg");
            }

            @Override
            public void install(XPlane xPlane, Archive archive, Aircraft target, ProgressListener progress) {
                receivedTarget.set(target);
            }
        };

        ArchiveInstallSource source = Mockito.mock(ArchiveInstallSource.class);
        Mockito.when(source.getInstallableType()).thenReturn(java.util.Optional.of(type));

        GenericInstaller installer = new GenericInstaller(Mockito.mock(XPlane.class), source);
        installer.setSelectedTarget(target);
        installer.install(p -> {});

        assertThat(receivedTarget.get(), is(sameInstance(target)));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn test -pl xpman-api -Dtest=GenericInstallerTargetTest`
Expected: FAIL — `setSelectedTarget` not found on `GenericInstaller`

- [ ] **Step 3: Add 4-arg default method to InstallableType**

In `xpman-api/src/main/java/com/ogerardin/xplane/install/InstallableType.java`, add after the existing `install()` method:

```java
default void install(XPlane xPlane, Archive archive, Aircraft target, ProgressListener progress) 
        throws InstallationException {
    install(xPlane, archive, progress);
}
```

Add import: `import com.ogerardin.xplane.aircraft.Aircraft;`

- [ ] **Step 4: Add target field to GenericInstaller**

In `xpman-api/src/main/java/com/ogerardin/xplane/install/GenericInstaller.java`, add:

```java
@Setter
@Getter
private Aircraft target;
```

Add import: `import com.ogerardin.xplane.aircraft.Aircraft;`

Update `install()` method to call the 4-arg version:

```java
public void install(ProgressListener progressListener) throws InstallationException {
    InstallableType type = installSource.getInstallableType()
        .orElseThrow(() -> new IllegalStateException("No installable type identified"));
    type.install(xPlane, installSource, target, progressListener);
}
```

- [ ] **Step 5: Run test to verify it passes**

Run: `mvn test -pl xpman-api -Dtest=GenericInstallerTargetTest`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add xpman-api/src/main/java/com/ogerardin/xplane/install/InstallableType.java
git add xpman-api/src/main/java/com/ogerardin/xplane/install/GenericInstaller.java
git add xpman-api/src/test/java/com/ogerardin/xplane/test/install/GenericInstallerTargetTest.java
git commit -m "feat(install): add 4-arg install method with target aircraft parameter"
```

---

## Task 2: Aircraft.acceptsMod + CalibraA330 override

**Files:**
- Modify: `xpman-api/src/main/java/com/ogerardin/xplane/aircraft/Aircraft.java`
- Modify: `xpman-api/src/main/java/com/ogerardin/xplane/aircraft/custom/CalibraA330.java`
- Test: `xpman-api/src/test/java/com/ogerardin/xplane/test/aircraft/custom/CalibraA330AcceptsModTest.java`

**Interfaces:**
- Consumes: `Archive` (from zip utilities)
- Produces: `Aircraft.acceptsMod(Archive)` returning boolean; `CalibraA330` overrides to detect Carda engine mods

- [ ] **Step 1: Write the failing test**

Create `CalibraA330AcceptsModTest.java`:

```java
package com.ogerardin.xplane.test.aircraft.custom;

import com.ogerardin.xplane.aircraft.custom.CalibraA330;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.util.zip.ZipArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileOutputStream;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

class CalibraA330AcceptsModTest {

    @TempDir
    Path tempDir;

    @Test
    void acceptsCardaPWEngineMod() throws Exception {
        Path zip = createArchiveWith("JAR330 Base Folder/objects/PW Engines/pw_engine.obj");
        CalibraA330 aircraft = createCalibraA330();
        assertThat(aircraft.acceptsMod(new ZipArchive(zip)), is(true));
    }

    @Test
    void acceptsCardaGEEngineMod() throws Exception {
        Path zip = createArchiveWith("JAR330 Base Folder/objects/GE Engines/ge_engine.obj");
        CalibraA330 aircraft = createCalibraA330();
        assertThat(aircraft.acceptsMod(new ZipArchive(zip)), is(true));
    }

    @Test
    void rejectsUnrelatedArchive() throws Exception {
        Path zip = createArchiveWith("some/random/file.txt");
        CalibraA330 aircraft = createCalibraA330();
        assertThat(aircraft.acceptsMod(new ZipArchive(zip)), is(false));
    }

    private Path createArchiveWith(String entry) throws Exception {
        Path zip = tempDir.resolve("mod.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zip.toFile()))) {
            zos.putNextEntry(new ZipEntry(entry));
            zos.closeEntry();
        }
        return zip;
    }

    private CalibraA330 createCalibraA330() throws Exception {
        // Create a minimal ACF file with Calibra markers
        Path acfFile = tempDir.resolve("A330-200.acf");
        java.nio.file.Files.writeString(acfFile, "acf/_name\tAirbus A330-200\nacf/_author\tA330-200: Calibra Simulations\n");
        return new CalibraA330(null, new AcfFile(acfFile));
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn test -pl xpman-api -Dtest=CalibraA330AcceptsModTest`
Expected: FAIL — `acceptsMod` not found on `Aircraft`

- [ ] **Step 3: Add acceptsMod to Aircraft**

In `xpman-api/src/main/java/com/ogerardin/xplane/aircraft/Aircraft.java`, add:

```java
public boolean acceptsMod(Archive archive) {
    return false;
}
```

Add import: `import com.ogerardin.xplane.util.zip.Archive;`

- [ ] **Step 4: Override acceptsMod in CalibraA330**

In `xpman-api/src/main/java/com/ogerardin/xplane/aircraft/custom/CalibraA330.java`, add:

```java
@Override
public boolean acceptsMod(Archive archive) {
    return archive.getPaths().stream()
        .anyMatch(path -> {
            String pathStr = path.toString().replace('\\', '/');
            return pathStr.contains("JAR330 Base Folder/objects/PW Engines/") ||
                   pathStr.contains("JAR330 Base Folder/objects/GE Engines/");
        });
}
```

- [ ] **Step 5: Run test to verify it passes**

Run: `mvn test -pl xpman-api -Dtest=CalibraA330AcceptsModTest`
Expected: PASS

- [ ] **Step 6: Commit**

```bash
git add xpman-api/src/main/java/com/ogerardin/xplane/aircraft/Aircraft.java
git add xpman-api/src/main/java/com/ogerardin/xplane/aircraft/custom/CalibraA330.java
git add xpman-api/src/test/java/com/ogerardin/xplane/test/aircraft/custom/CalibraA330AcceptsModTest.java
git commit -m "feat(aircraft): add acceptsMod method for aircraft patch compatibility"
```

---

## Task 3: AircraftManager.getAircraftCompatibleWith

**Files:**
- Modify: `xpman-api/src/main/java/com/ogerardin/xplane/aircraft/AircraftManager.java`
- Test: `xpman-api/src/test/java/com/ogerardin/xplane/test/aircraft/AircraftManagerCompatibleTest.java`

**Interfaces:**
- Consumes: `Aircraft.acceptsMod(Archive)`, `Archive`
- Produces: `AircraftManager.getAircraftCompatibleWith(Archive)` returning `List<Aircraft>`

- [ ] **Step 1: Write the failing test**

Create `AircraftManagerCompatibleTest.java`:

```java
package com.ogerardin.xplane.test.aircraft;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.aircraft.AircraftManager;
import com.ogerardin.xplane.util.zip.ZipArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.io.FileOutputStream;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;

class AircraftManagerCompatibleTest {

    @TempDir
    Path tempDir;

    @Test
    void returnsCompatibleAircraft() throws Exception {
        XPlane xPlane = Mockito.mock(XPlane.class);
        AircraftManager manager = new AircraftManager(xPlane);

        Aircraft compatible = Mockito.mock(Aircraft.class);
        Mockito.when(compatible.acceptsMod(Mockito.any())).thenReturn(true);

        Aircraft incompatible = Mockito.mock(Aircraft.class);
        Mockito.when(incompatible.acceptsMod(Mockito.any())).thenReturn(false);

        // Manually set items list (bypass loadAircrafts)
        manager.reload();
        var itemsField = AircraftManager.class.getDeclaredField("items");
        itemsField.setAccessible(true);
        itemsField.set(manager, List.of(compatible, incompatible));

        Path zip = createArchiveWith("JAR330 Base Folder/objects/PW Engines/test.obj");
        List<Aircraft> result = manager.getAircraftCompatibleWith(new ZipArchive(zip));

        assertThat(result, hasSize(1));
        assertThat(result.get(0), is(compatible));
    }

    private Path createArchiveWith(String entry) throws Exception {
        Path zip = tempDir.resolve("mod.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zip.toFile()))) {
            zos.putNextEntry(new ZipEntry(entry));
            zos.closeEntry();
        }
        return zip;
    }
}
```

- [ ] **Step 2: Run test to verify it fails**

Run: `mvn test -pl xpman-api -Dtest=AircraftManagerCompatibleTest`
Expected: FAIL — `getAircraftCompatibleWith` not found

- [ ] **Step 3: Add getAircraftCompatibleWith to AircraftManager**

In `xpman-api/src/main/java/com/ogerardin/xplane/aircraft/AircraftManager.java`, add:

```java
public List<Aircraft> getAircraftCompatibleWith(Archive archive) {
    return getAircrafts().stream()
        .filter(a -> a.acceptsMod(archive))
        .toList();
}
```

Add import: `import com.ogerardin.xplane.util.zip.Archive;`

- [ ] **Step 4: Run test to verify it passes**

Run: `mvn test -pl xpman-api -Dtest=AircraftManagerCompatibleTest`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add xpman-api/src/main/java/com/ogerardin/xplane/aircraft/AircraftManager.java
git add xpman-api/src/test/java/com/ogerardin/xplane/test/aircraft/AircraftManagerCompatibleTest.java
git commit -m "feat(aircraft): add getAircraftCompatibleWith query for mod compatibility"
```

---

## Task 4: AircraftModInstallableType

**Files:**
- Create: `xpman-api/src/main/java/com/ogerardin/xplane/install/types/AircraftModInstallableType.java`
- Test: `xpman-api/src/test/java/com/ogerardin/xplane/test/install/AircraftModInstallableTypeTest.java`

**Interfaces:**
- Consumes: `InstallableType`, `AircraftManager.getAircraftCompatibleWith(Archive)`, `Archive`
- Produces: `AircraftModInstallableType` implementing `InstallableType` with `recognizes()`, `preconditions()`, `install(XPlane, Archive, Aircraft, ProgressListener)`

- [ ] **Step 1: Write the failing tests**

Create `AircraftModInstallableTypeTest.java`:

```java
package com.ogerardin.xplane.test.install;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.aircraft.AircraftManager;
import com.ogerardin.xplane.install.types.AircraftModInstallableType;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.inspection.Severity;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.ZipArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

class AircraftModInstallableTypeTest {

    @TempDir
    Path tempDir;

    @Test
    void recognizesArchiveWithObjectsFolder() throws Exception {
        Path zip = createArchiveWith("JAR330 Base Folder/objects/PW Engines/test.obj");
        assertThat(new AircraftModInstallableType().recognizes(new ZipArchive(zip)), is(true));
    }

    @Test
    void rejectsArchiveWithAcfFile() throws Exception {
        Path zip = createArchiveWith("Aircraft/test.acf");
        assertThat(new AircraftModInstallableType().recognizes(new ZipArchive(zip)), is(false));
    }

    @Test
    void preconditionsErrorWhenNoCompatibleAircraft() throws Exception {
        Path zip = createArchiveWith("JAR330 Base Folder/objects/PW Engines/test.obj");
        XPlane xPlane = Mockito.mock(XPlane.class);
        AircraftManager manager = Mockito.mock(AircraftManager.class);
        Mockito.when(xPlane.getAircraftManager()).thenReturn(manager);
        Mockito.when(manager.getAircraftCompatibleWith(Mockito.any())).thenReturn(List.of());

        InspectionResult result = new AircraftModInstallableType().preconditions(xPlane, new ZipArchive(zip));
        assertThat(result.getMessages().stream().anyMatch(m -> m.getSeverity() == Severity.ERROR), is(true));
    }

    @Test
    void installExtractsIntoTargetAircraftFolder() throws Exception {
        Path zip = createArchiveWith("JAR330 Base Folder/objects/PW Engines/test.obj");
        Path targetFolder = tempDir.resolve("CalibraA330");
        Files.createDirectories(targetFolder.resolve("objects"));

        Aircraft target = Mockito.mock(Aircraft.class);
        Mockito.when(target.getAcfFile()).thenReturn(Mockito.mock(com.ogerardin.xplane.file.AcfFile.class));
        Mockito.when(target.getAcfFile().getFile()).thenReturn(targetFolder.resolve("A330-200.acf"));

        XPlane xPlane = Mockito.mock(XPlane.class);
        AircraftManager manager = Mockito.mock(AircraftManager.class);
        Mockito.when(xPlane.getAircraftManager()).thenReturn(manager);

        new AircraftModInstallableType().install(xPlane, new ZipArchive(zip), target, p -> {});

        assertThat(Files.exists(targetFolder.resolve("objects/PW Engines/test.obj")), is(true));
    }

    private Path createArchiveWith(String entry) throws Exception {
        Path zip = tempDir.resolve("mod.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zip.toFile()))) {
            zos.putNextEntry(new ZipEntry(entry));
            zos.closeEntry();
        }
        return zip;
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `mvn test -pl xpman-api -Dtest=AircraftModInstallableTypeTest`
Expected: FAIL — `AircraftModInstallableType` not found

- [ ] **Step 3: Implement AircraftModInstallableType**

Create `xpman-api/src/main/java/com/ogerardin/xplane/install/types/AircraftModInstallableType.java`:

```java
package com.ogerardin.xplane.install.types;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.inspection.Inspection;
import com.ogerardin.xplane.inspection.InspectionMessage;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.inspection.Severity;
import com.ogerardin.xplane.install.InstallableType;
import com.ogerardin.xplane.install.InstallationException;
import com.ogerardin.xplane.install.inspections.AssertHasSingleRootFolder;
import com.ogerardin.xplane.install.inspections.SkunkcraftsUpdatableInspection;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

@Slf4j
public class AircraftModInstallableType implements InstallableType {

    @Override
    public String description() {
        return "aircraft mod (engine mod, livery pack, …)";
    }

    @Override
    public boolean recognizes(Archive archive) {
        // Reject if archive has .acf (it's an aircraft, not a mod)
        if (archive.getPaths().stream().anyMatch(p -> p.getFileName().toString().endsWith(".acf"))) {
            return false;
        }
        // Accept if archive has objects/ or liveries/ folder
        return archive.getPaths().stream().anyMatch(path -> {
            String pathStr = path.toString().replace('\\', '/');
            return pathStr.contains("/objects/") || pathStr.contains("/liveries/") || pathStr.contains("/Liveries/");
        });
    }

    @Override
    public InspectionResult preconditions(XPlane xPlane, Archive archive) {
        InspectionResult result = AssertHasSingleRootFolder.INSTANCE
            .and(SkunkcraftsUpdatableInspection.INSTANCE)
            .inspectable(archive)
            .inspect();

        if (result.isAbort()) {
            return result;
        }

        if (xPlane == null) {
            return result;
        }

        List<Aircraft> compatible = xPlane.getAircraftManager().getAircraftCompatibleWith(archive);

        if (compatible.isEmpty()) {
            return result.append(InspectionResult.of(InspectionMessage.error(
                "This mod is not compatible with any installed aircraft.", true)));
        }

        if (compatible.size() == 1) {
            Aircraft target = compatible.get(0);
            result = result.append(InspectionResult.of(InspectionMessage.info(
                "This mod will be installed into: " + target.getName())));
        } else {
            result = result.append(InspectionResult.of(InspectionMessage.info(
                "This mod can be installed into " + compatible.size() + " aircraft. You will be asked to choose one.")));
        }

        return result;
    }

    @Override
    public void install(XPlane xPlane, Archive archive, Aircraft target, ProgressListener progress) 
            throws InstallationException {
        try {
            Path targetFolder = target.getAcfFile().getFile().getParent();
            // Extract each top-level root folder, stripping its prefix
            // Special case: "Liveries/" and "Engine Liveries/" map to <aircraft>/liveries/
            List<Path> roots = archive.getPaths().stream()
                .filter(p -> p.getNameCount() > 1)
                .map(p -> p.subpath(0, 1))
                .distinct()
                .toList();
            
            for (Path root : roots) {
                String rootName = root.toString();
                Path extractTarget = targetFolder;
                
                // Map livery roots to the aircraft's liveries/ folder
                if (rootName.equalsIgnoreCase("Liveries") || rootName.equalsIgnoreCase("Engine Liveries")) {
                    extractTarget = target.getLiveriesFolder();
                }
                
                archive.extract(extractTarget, root, progress);
            }
            
            xPlane.getAircraftManager().reload();
        } catch (IOException e) {
            throw new InstallationException(e);
        }
    }
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `mvn test -pl xpman-api -Dtest=AircraftModInstallableTypeTest`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add xpman-api/src/main/java/com/ogerardin/xplane/install/types/AircraftModInstallableType.java
git add xpman-api/src/test/java/com/ogerardin/xplane/test/install/AircraftModInstallableTypeTest.java
git commit -m "feat(install): add AircraftModInstallableType for engine mods and livery packs"
```

---

## Task 5: JarDesignA330 aircraft subclass

**Files:**
- Create: `xpman-api/src/main/java/com/ogerardin/xplane/aircraft/custom/JarDesignA330.java`
- Test: `xpman-api/src/test/java/com/ogerardin/xplane/test/aircraft/custom/JarDesignA330Test.java`

**Interfaces:**
- Consumes: `Aircraft`, `Aircraft.acceptsMod(Archive)`
- Produces: `JarDesignA330 extends Aircraft` with ACF recognition + `acceptsMod` override

- [ ] **Step 1: Write the failing tests**

Create `JarDesignA330Test.java`:

```java
package com.ogerardin.xplane.test.aircraft.custom;

import com.ogerardin.xplane.aircraft.custom.JarDesignA330;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.util.IntrospectionHelper;
import com.ogerardin.xplane.util.zip.ZipArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;

class JarDesignA330Test {

    @TempDir
    Path tempDir;

    @Test
    void recognizesJarDesignAcf() throws Exception {
        Path acfFile = tempDir.resolve("A330.acf");
        Files.writeString(acfFile, "acf/_name\tJARDesign A330\nacf/_author\tJARDesign\nacf/_studio\tJARDesign\n");
        
        JarDesignA330 aircraft = new JarDesignA330(null, new AcfFile(acfFile));
        assertThat(aircraft.getName(), is("JARDesign A330"));
    }

    @Test
    void acceptsCardaEngineMod() throws Exception {
        Path acfFile = tempDir.resolve("A330.acf");
        Files.writeString(acfFile, "acf/_name\tJARDesign A330\nacf/_author\tJARDesign\nacf/_studio\tJARDesign\n");
        JarDesignA330 aircraft = new JarDesignA330(null, new AcfFile(acfFile));

        Path zip = tempDir.resolve("mod.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zip.toFile()))) {
            zos.putNextEntry(new ZipEntry("JAR330 Base Folder/objects/PW Engines/test.obj"));
            zos.closeEntry();
        }

        assertThat(aircraft.acceptsMod(new ZipArchive(zip)), is(true));
    }

    @Test
    void introspectionHelperSelectsJarDesignA330() throws Exception {
        Path acfFile = tempDir.resolve("A330.acf");
        Files.writeString(acfFile, "acf/_name\tJARDesign A330\nacf/_author\tJARDesign\nacf/_studio\tJARDesign\n");

        var aircraft = IntrospectionHelper.getBestSubclassInstance(
            com.ogerardin.xplane.aircraft.Aircraft.class, null, new AcfFile(acfFile));
        assertThat(aircraft, instanceOf(JarDesignA330.class));
    }
}
```

- [ ] **Step 2: Run tests to verify they fail**

Run: `mvn test -pl xpman-api -Dtest=JarDesignA330Test`
Expected: FAIL — `JarDesignA330` not found

- [ ] **Step 3: Implement JarDesignA330**

Create `xpman-api/src/main/java/com/ogerardin/xplane/aircraft/custom/JarDesignA330.java`:

```java
package com.ogerardin.xplane.aircraft.custom;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.util.zip.Archive;
import lombok.extern.slf4j.Slf4j;

import static com.ogerardin.xplane.util.IntrospectionHelper.*;

@Slf4j
public class JarDesignA330 extends Aircraft {

    public JarDesignA330(XPlane xPlane, AcfFile acfFile) throws InstantiationException {
        super(xPlane, acfFile, "JARDesign A330");
        require(getAcfName().contains("JARDesign") && 
                (getAuthor().contains("JARDesign") || getStudio().contains("JARDesign")));
    }

    @Override
    public boolean acceptsMod(Archive archive) {
        return archive.getPaths().stream()
            .anyMatch(path -> {
                String pathStr = path.toString().replace('\\', '/');
                return pathStr.contains("JAR330 Base Folder/objects/PW Engines/") ||
                       pathStr.contains("JAR330 Base Folder/objects/GE Engines/");
            });
    }
}
```

- [ ] **Step 4: Run tests to verify they pass**

Run: `mvn test -pl xpman-api -Dtest=JarDesignA330Test`
Expected: PASS

- [ ] **Step 5: Commit**

```bash
git add xpman-api/src/main/java/com/ogerardin/xplane/aircraft/custom/JarDesignA330.java
git add xpman-api/src/test/java/com/ogerardin/xplane/test/aircraft/custom/JarDesignA330Test.java
git commit -m "feat(aircraft): add JarDesignA330 subclass for Carda engine mod compatibility"
```

---

## Task 6: Wizard page 2b — target selection

**Files:**
- Create: `xpman-fx/src/main/resources/fxml/install_wizard/page2b.fxml`
- Create: `xpman-fx/src/main/java/com/ogerardin/xpman/install/wizard/TargetSelectionController.java`
- Create: `xpman-fx/src/main/java/com/ogerardin/xpman/install/wizard/AircraftModFlow.java`
- Modify: `xpman-fx/src/main/java/com/ogerardin/xpman/install/wizard/InstallWizard.java`

**Interfaces:**
- Consumes: `AircraftManager.getAircraftCompatibleWith(Archive)`, `GenericInstaller.setSelectedTarget(Aircraft)`
- Produces: page 2b UI + custom Flow that conditionally includes it

- [ ] **Step 1: Create page2b.fxml**

Create `xpman-fx/src/main/resources/fxml/install_wizard/page2b.fxml`:

```xml
<?xml version="1.0" encoding="UTF-8"?>

<?import org.controlsfx.dialog.WizardPane?>
<?import javafx.scene.layout.VBox?>
<?import javafx.scene.control.Label?>
<?import javafx.scene.control.TableView?>
<?import javafx.scene.control.TableColumn?>
<?import javafx.scene.control.cell.PropertyValueFactory?>

<WizardPane xmlns:fx="http://javafx.com/fxml" 
            fx:controller="com.ogerardin.xpman.install.wizard.TargetSelectionController"
            headerText="Select target aircraft">
    <content>
        <VBox spacing="10">
            <Label text="This mod can be installed into multiple aircraft. Please select the target:"/>
            <TableView fx:id="aircraftTable" prefHeight="300">
                <columns>
                    <TableColumn text="Aircraft" prefWidth="300">
                        <cellValueFactory>
                            <PropertyValueFactory property="name"/>
                        </cellValueFactory>
                    </TableColumn>
                    <TableColumn text="Folder" prefWidth="400">
                        <cellValueFactory>
                            <PropertyValueFactory property="folder"/>
                        </cellValueFactory>
                    </TableColumn>
                </columns>
            </TableView>
        </VBox>
    </content>
</WizardPane>
```

- [ ] **Step 2: Create TargetSelectionController**

Create `xpman-fx/src/main/java/com/ogerardin/xpman/install/wizard/TargetSelectionController.java`:

```java
package com.ogerardin.xpman.install.wizard;

import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import com.ogerardin.xplane.install.GenericInstaller;
import com.ogerardin.xpman.util.jfx.TableColumnWidthHelper;
import com.ogerardin.xpman.util.jfx.wizard.PageListener;
import com.ogerardin.xpman.util.jfx.wizard.Validating;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.TableView;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

@Slf4j
@RequiredArgsConstructor
public class TargetSelectionController implements Validating, PageListener {

    @NonNull
    private final InstallWizard wizard;

    private final BooleanProperty invalidProperty = new SimpleBooleanProperty();

    @Override
    public final ReadOnlyBooleanProperty invalidProperty() {
        return invalidProperty;
    }

    @FXML
    private TableView<AircraftRow> aircraftTable;

    @FXML
    public void initialize() {
        TableColumnWidthHelper.setup("installTargetSelection", aircraftTable.getColumns());
        aircraftTable.getSelectionModel().selectedItemProperty().addListener((_, _, newValue) -> {
            if (newValue != null) {
                GenericInstaller installer = wizard.getInstaller();
                installer.setSelectedTarget(newValue.getAircraft());
            }
            invalidProperty.set(newValue == null);
        });
        invalidProperty.set(true);
    }

    @Override
    public void onEnteringPage(javafx.scene.control.DialogPane wizardPane) {
        String sourcePath = (String) wizard.getSettings().get("sourcePathField");
        Path source = Paths.get(sourcePath);
        ArchiveInstallSource archiveSource = ArchiveInstallSource.of(source, wizard.getXPlane());
        List<Aircraft> compatible = wizard.getXPlane().getAircraftManager()
            .getAircraftCompatibleWith(archiveSource);
        List<AircraftRow> rows = compatible.stream()
            .map(a -> new AircraftRow(a.getName(), a.getAcfFile().getFile().getParent().toString(), a))
            .toList();
        aircraftTable.setItems(FXCollections.observableList(rows));
    }

    public static class AircraftRow {
        private final String name;
        private final String folder;
        private final Aircraft aircraft;

        public AircraftRow(String name, String folder, Aircraft aircraft) {
            this.name = name;
            this.folder = folder;
            this.aircraft = aircraft;
        }

        public String getName() { return name; }
        public String getFolder() { return folder; }
        public Aircraft getAircraft() { return aircraft; }
    }
}
```

- [ ] **Step 3: Create AircraftModFlow**

Create `xpman-fx/src/main/java/com/ogerardin/xpman/install/wizard/AircraftModFlow.java`:

```java
package com.ogerardin.xpman.install.wizard;

import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import org.controlsfx.dialog.Wizard;
import org.controlsfx.dialog.WizardPane;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;

public class AircraftModFlow extends Wizard.Flow {

    private final InstallWizard wizard;
    private final WizardPane[] pages;

    public AircraftModFlow(InstallWizard wizard, WizardPane... pages) {
        this.wizard = wizard;
        this.pages = pages;
    }

    @Override
    public WizardPane advance(WizardPane currentPage) {
        if (currentPage == pages[1]) { // page2
            // Check if we need to show page2b
            String sourcePath = (String) wizard.getSettings().get("sourcePathField");
            if (sourcePath != null) {
                Path source = Paths.get(sourcePath);
                ArchiveInstallSource archiveSource = ArchiveInstallSource.of(source, wizard.getXPlane());
                List<Aircraft> compatible = wizard.getXPlane().getAircraftManager()
                    .getAircraftCompatibleWith(archiveSource);
                if (compatible.size() > 1) {
                    return pages[2]; // page2b
                }
            }
            return pages[3]; // page3 (skip page2b)
        }
        if (currentPage == pages[2]) return pages[3];
        return null;
    }

    @Override
    public boolean canAdvance(WizardPane currentPage) {
        return true;
    }
}
```

- [ ] **Step 4: Make Wizard.loadWizardPane accessible to subclasses**

In `xpman-fx/src/main/java/com/ogerardin/xpman/util/jfx/wizard/Wizard.java`, change `loadWizardPane` from `private` to `protected`:

```java
@SneakyThrows
protected WizardPane loadWizardPane(String page) {
```

- [ ] **Step 5: Update InstallWizard to use custom Flow**

In `xpman-fx/src/main/java/com/ogerardin/xpman/install/wizard/InstallWizard.java`, replace the `setFlow(...)` call in the constructor with:

```java
import java.util.stream.Stream;
import org.controlsfx.dialog.WizardPane;

WizardPane[] wizardPanes = Stream.of(
    "/fxml/install_wizard/page1.fxml",
    "/fxml/install_wizard/page2.fxml",
    "/fxml/install_wizard/page2b.fxml",
    "/fxml/install_wizard/page3.fxml"
).map(this::loadWizardPane).toArray(WizardPane[]::new);

setFlow(new AircraftModFlow(this, wizardPanes));
```

- [ ] **Step 6: Manual UI test**

Run the application: `mvn javafx:run -pl xpman-fx` (or however the app is launched)

Test scenarios:
1. Select a mod archive with no compatible aircraft → page 2 shows ERROR, Next disabled
2. Select a mod archive with exactly one compatible aircraft → page 2 shows INFO, page 2b skipped, install proceeds
3. Select a mod archive with two compatible aircraft → page 2 shows INFO, page 2b appears, user selects one, install proceeds

- [ ] **Step 7: Commit**

```bash
git add xpman-fx/src/main/java/com/ogerardin/xpman/util/jfx/wizard/Wizard.java
git add xpman-fx/src/main/resources/fxml/install_wizard/page2b.fxml
git add xpman-fx/src/main/java/com/ogerardin/xpman/install/wizard/TargetSelectionController.java
git add xpman-fx/src/main/java/com/ogerardin/xpman/install/wizard/AircraftModFlow.java
git add xpman-fx/src/main/java/com/ogerardin/xpman/install/wizard/InstallWizard.java
git commit -m "feat(wizard): add target selection page for aircraft mods with multiple matches"
```

---

## Task 7: Integration test with real mod archive

**Files:**
- Test: `xpman-api/src/test/java/com/ogerardin/xplane/test/install/AircraftModIntegrationTest.java`

**Interfaces:**
- Consumes: full install flow from Task 1–6
- Produces: end-to-end verification

- [ ] **Step 1: Write integration test**

Create `AircraftModIntegrationTest.java`:

```java
package com.ogerardin.xplane.test.install;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.aircraft.custom.CalibraA330;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import com.ogerardin.xplane.install.GenericInstaller;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;

class AircraftModIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void fullInstallFlowWithSingleCompatibleAircraft() throws Exception {
        // Create a mock X-Plane installation
        Path xpRoot = tempDir.resolve("X-Plane");
        Files.createDirectories(xpRoot.resolve("Aircraft/CalibraA330/objects"));
        Path acfFile = xpRoot.resolve("Aircraft/CalibraA330/A330-200.acf");
        Files.writeString(acfFile, "acf/_name\tAirbus A330-200\nacf/_author\tA330-200: Calibra Simulations\n");

        XPlane xPlane = new XPlane(xpRoot);

        // Create a Carda PW engine mod archive
        Path modZip = tempDir.resolve("PW4000_mod.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(modZip.toFile()))) {
            zos.putNextEntry(new ZipEntry("JAR330 Base Folder/objects/PW Engines/pw_engine.obj"));
            zos.write("test".getBytes());
            zos.closeEntry();
        }

        // Create installer
        ArchiveInstallSource source = ArchiveInstallSource.ofZip(modZip, xPlane);
        GenericInstaller installer = new GenericInstaller(xPlane, source);

        // Verify type detection
        assertThat(source.getInstallableType().isPresent(), is(true));
        assertThat(source.getInstallableType().get(), 
            instanceOf(com.ogerardin.xplane.install.types.AircraftModInstallableType.class));

        // Verify preconditions
        var result = installer.inspect();
        assertThat(result.stream().noneMatch(m -> m.isError()), is(true));

        // Get the compatible aircraft
        var compatible = xPlane.getAircraftManager().getAircraftCompatibleWith(source);
        assertThat(compatible.size(), is(1));
        assertThat(compatible.get(0), instanceOf(CalibraA330.class));

        // Set target and install
        installer.setSelectedTarget(compatible.get(0));
        installer.install(p -> {});

        // Verify extraction
        Path expectedFile = xpRoot.resolve("Aircraft/CalibraA330/objects/PW Engines/pw_engine.obj");
        assertThat(Files.exists(expectedFile), is(true));
    }
}
```

- [ ] **Step 2: Run integration test**

Run: `mvn test -pl xpman-api -Dtest=AircraftModIntegrationTest`
Expected: PASS

- [ ] **Step 3: Commit**

```bash
git add xpman-api/src/test/java/com/ogerardin/xplane/test/install/AircraftModIntegrationTest.java
git commit -m "test(install): add integration test for aircraft mod install flow"
```

---

## Summary

**Total tasks:** 7  
**Estimated effort:** ~1 day for an experienced Java/JavaFX developer  
**Risk areas:** JARDesign ACF recognition (Task 5) — may need adjustment if the actual ACF fields differ from assumptions

**Deliverables:**
- Engine mods (Carda PW4000 / GE CF6) install automatically into compatible aircraft (Calibra A330, JARDesign A330)
- Wizard shows target chooser when multiple aircraft match
- Framework extensible to livery packs and other aircraft patches
