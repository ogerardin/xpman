package com.ogerardin.xplane.test.aircraft;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.file.AcfFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.util.Set;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assumptions.assumeTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AircraftAlternateAcfTest {

    @TempDir
    Path tempDir;

    @Test
    void switchesOnlyTheSelectedRootAcfAndRestoresItsOriginalContents() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path siblingVariant = Files.writeString(aircraftFolder.resolve("plane_cargo.acf"), "cargo");
        Path alternate = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("VR")).resolve("plane.acf"), "vr");
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));

        assertThat(aircraft.getAlternateAcfFiles(), containsInAnyOrder(alternate));

        aircraft.switchToAlternateAcf(alternate);
        assertThat(Files.readString(standard), is("vr"));
        assertThat(Files.readString(siblingVariant), is("cargo"));
        assertThat(Files.readString(alternate), is("vr"));
        assertThat(aircraft.canRestoreStandardAcf(), is(true));

        aircraft.restoreStandardAcf();
        assertThat(Files.readString(standard), is("standard"));
        assertThat(aircraft.canRestoreStandardAcf(), is(false));
    }

    @Test
    void doesNotOfferNestedAiAcfsAsAlternates() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("AI")).resolve("plane_AI.acf"), "ai");
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));

        assertThat(aircraft.getAlternateAcfFiles().isEmpty(), is(true));
    }

    @Test
    void switchingBetweenAlternatesKeepsTheOriginalStandardAcf() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path first = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("VR")).resolve("plane.acf"), "vr");
        Path second = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("Performance")).resolve("plane.acf"), "fps");
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));

        aircraft.switchToAlternateAcf(first);
        aircraft.switchToAlternateAcf(second);
        aircraft.restoreStandardAcf();

        assertThat(Files.readString(standard), is("standard"));
        assertThat(Files.readString(first), is("vr"));
        assertThat(Files.readString(second), is("fps"));
    }

    @Test
    void switchingAndRestoringPreservesStandardAcfPermissions() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path alternate = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("VR")).resolve("plane.acf"), "vr");
        assumeTrue(Files.getFileAttributeView(standard, PosixFileAttributeView.class) != null);
        Set<PosixFilePermission> permissions = Set.of(
                PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE, PosixFilePermission.GROUP_READ);
        Files.setPosixFilePermissions(standard, permissions);
        Files.setPosixFilePermissions(alternate, Set.of(
                PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));

        aircraft.switchToAlternateAcf(alternate);
        assertThat(Files.getPosixFilePermissions(standard), is(permissions));
        aircraft.restoreStandardAcf();
        assertThat(Files.getPosixFilePermissions(standard), is(permissions));
    }

    @Test
    void refusesToSwitchWhenTheStandardBackupAlreadyExists() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path alternate = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("VR")).resolve("plane.acf"), "vr");
        Path backup = standard.resolveSibling(".plane.acf.xpman-standard");
        Files.writeString(backup, "unrelated");
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));

        assertThrows(IOException.class, () -> aircraft.switchToAlternateAcf(alternate));
        assertThat(Files.readString(standard), is("standard"));
        assertThat(Files.readString(backup), is("unrelated"));
    }

    @Test
    void refusesToUseANonFileAsTheStandardBackup() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "vr");
        Path alternate = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("VR")).resolve("plane.acf"), "vr");
        Path nextAlternate = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("Performance")).resolve("plane.acf"), "fps");
        Files.createDirectory(standard.resolveSibling(".plane.acf.xpman-standard"));
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));

        assertThrows(IOException.class, () -> aircraft.switchToAlternateAcf(nextAlternate));
        assertThat(Files.readString(standard), is("vr"));
        assertThat(Files.readString(alternate), is("vr"));
    }

    @Test
    void refusesToSwitchToAMissingAlternate() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path missingAlternate = aircraftFolder.resolve("VR/plane.acf");
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));

        assertThrows(IOException.class, () -> aircraft.switchToAlternateAcf(missingAlternate));
        assertThat(Files.readString(standard), is("standard"));
        assertThat(aircraft.canRestoreStandardAcf(), is(false));
    }

    @Test
    void refusesToRestoreOverAnAcfChangedOutsideXpman() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path alternate = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("VR")).resolve("plane.acf"), "vr");
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));
        aircraft.switchToAlternateAcf(alternate);
        Files.writeString(standard, "manual edit");

        assertThrows(IOException.class, aircraft::restoreStandardAcf);
        assertThat(Files.readString(standard), is("manual edit"));
        assertThat(aircraft.canRestoreStandardAcf(), is(false));
    }
}
