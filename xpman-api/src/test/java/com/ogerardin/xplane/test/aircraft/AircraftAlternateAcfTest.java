package com.ogerardin.xplane.test.aircraft;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.update.UpdateAction;
import com.ogerardin.xplane.update.UpdateChannel;
import com.ogerardin.xplane.update.UpdateOffer;
import com.ogerardin.xplane.update.UpdateProvider;
import com.ogerardin.xplane.update.UpdateStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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

    @Test
    void listsAZipHoldingASingleAcfAsAnAlternate() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path zipped = zip(aircraftFolder.resolve("CUSTOMIZE/No cabin/plane.zip"), "plane.acf", "no cabin");
        Path withEmptyFolder = zip(aircraftFolder.resolve("CUSTOMIZE/No gear/plane.zip"),
                "liveries/", "", "plane.acf", "no gear");
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));

        assertThat(aircraft.getAlternateAcfFiles(), containsInAnyOrder(zipped, withEmptyFolder));
    }

    @Test
    void doesNotOfferOtherZipsAsAlternates() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        zip(aircraftFolder.resolve("Two acfs/plane.zip"), "a.acf", "a", "b.acf", "b");
        zip(aircraftFolder.resolve("Companion files/plane.zip"), "plane.acf", "vr", "objects/plane.obj", "obj");
        zip(aircraftFolder.resolve("Acf in subfolder/plane.zip"), "sub/plane.acf", "sub");
        zip(aircraftFolder.resolve("No acf/plane.zip"), "plane_vrconfig.txt", "cfg");
        zip(aircraftFolder.resolve("AI/plane.zip"), "plane_AI.acf", "ai");
        zip(aircraftFolder.resolve("Mac metadata/plane.zip"), "__MACOSX/._plane.acf", "junk", "plane.acf", "vr");
        Files.writeString(Files.createDirectories(aircraftFolder.resolve("Corrupt")).resolve("plane.zip"), "not a zip");
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));

        assertThat(aircraft.getAlternateAcfFiles(), is(empty()));
    }

    @Test
    void switchesToAZippedAcfAndRestoresTheStandardOne() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path zipped = zip(aircraftFolder.resolve("CUSTOMIZE/No cabin/plane.zip"), "plane.acf", "no cabin");
        byte[] zipBefore = Files.readAllBytes(zipped);
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));

        aircraft.switchToAlternateAcf(zipped);

        assertThat(Files.readString(standard), is("no cabin"));
        assertThat(aircraft.canRestoreStandardAcf(), is(true));
        assertArrayEquals(zipBefore, Files.readAllBytes(zipped));

        aircraft.restoreStandardAcf();

        assertThat(Files.readString(standard), is("standard"));
        assertThat(aircraft.canRestoreStandardAcf(), is(false));
    }

    @Test
    void refusesToRestoreOverAnAcfChangedOutsideXpmanAfterSwitchingToAZippedAcf() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path zipped = zip(aircraftFolder.resolve("CUSTOMIZE/No cabin/plane.zip"), "plane.acf", "no cabin");
        Aircraft aircraft = new Aircraft(new XPlane(tempDir), new AcfFile(standard));
        aircraft.switchToAlternateAcf(zipped);
        Files.writeString(standard, "manual edit");

        assertThrows(IOException.class, aircraft::restoreStandardAcf);
        assertThat(Files.readString(standard), is("manual edit"));
        assertThat(aircraft.canRestoreStandardAcf(), is(false));
    }

    @Test
    void hidesUpdateOffersWhileAnAlternateAcfIsActive() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path alternate = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("VR")).resolve("plane.acf"), "vr");
        assertThat(aircraftWithUpdateOffer(standard).isUpdateAvailable(), is(true));

        aircraftWithUpdateOffer(standard).switchToAlternateAcf(alternate);
        Aircraft switched = aircraftWithUpdateOffer(standard);

        assertThat(switched.isUpdateAvailable(), is(false));
        assertThat(switched.getUpdateStatus().message(),
                is("an alternate ACF is active. Switch back to the standard ACF to update."));
    }

    @Test
    void showsUpdateOffersAgainOnceTheStandardAcfIsRestored() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path alternate = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("VR")).resolve("plane.acf"), "vr");
        Aircraft aircraft = aircraftWithUpdateOffer(standard);
        aircraft.switchToAlternateAcf(alternate);
        aircraft.restoreStandardAcf();

        assertThat(aircraftWithUpdateOffer(standard).isUpdateAvailable(), is(true));
    }

    /** An aircraft whose update provider always offers a release update. */
    private Aircraft aircraftWithUpdateOffer(Path acf) throws Exception {
        return new Aircraft(new XPlane(tempDir), new AcfFile(acf)) {
            @Override
            protected Optional<UpdateProvider> loadUpdateProvider() {
                return Optional.of(new UpdateProvider() {
                    @Override public String getName() { return "Test"; }
                    @Override public void checkForUpdates() { }
                    @Override public UpdateStatus getStatus() {
                        return new UpdateStatus(UpdateStatus.State.AVAILABLE, "1.0", "2.0",
                                List.of(new UpdateOffer(UpdateChannel.RELEASE, "2.0", (UpdateAction.Direct) _ -> { })), null);
                    }
                });
            }
        };
    }

    /** Zips name and content pairs into {@code zipFile}, creating its parent folder; a name ending in {@code /} is a directory entry. */
    private static Path zip(Path zipFile, String... entries) throws IOException {
        Files.createDirectories(zipFile.getParent());
        try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(zipFile))) {
            for (int i = 0; i < entries.length; i += 2) {
                output.putNextEntry(new ZipEntry(entries[i]));
                output.write(entries[i + 1].getBytes(StandardCharsets.UTF_8));
                output.closeEntry();
            }
        }
        return zipFile;
    }
}
