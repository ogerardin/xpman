package com.ogerardin.xplane.test.aircraft;

import com.ogerardin.xplane.aircraft.AlternateFileManager;
import com.ogerardin.xplane.aircraft.AlternateFileType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class AlternateFileManagerTest {

    @TempDir
    Path tempDir;

    @Test
    void listsNestedAcfsAsAlternatesButNotTheAircraftsOwnOrAiAcfs() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane.acf"), "standard");
        Path siblingVariant = Files.writeString(folder.resolve("plane_cargo.acf"), "cargo");
        Path alternate = Files.writeString(
                Files.createDirectories(folder.resolve("VR")).resolve("plane.acf"), "vr");
        Files.writeString(Files.createDirectories(folder.resolve("AI")).resolve("plane_AI.acf"), "ai");
        Files.writeString(folder.resolve(".plane.acf.xpman-standard"), "backup");

        assertThat(new AlternateFileManager(AlternateFileType.ACF, standard).findAlternates(), is(List.of(alternate)));
    }

    @Test
    void listsNestedVrconfigFilesAsAlternates() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane_vrconfig.txt"), "standard");
        Path alternate = Files.writeString(
                Files.createDirectories(folder.resolve("CUSTOMIZE")).resolve("Alternative_vrconfig.txt"), "vr");

        assertThat(new AlternateFileManager(AlternateFileType.VR_CONFIG, standard).findAlternates(),
                is(List.of(alternate)));
    }

    @Test
    void listsAZipHoldingExactlyOneFileOfTheManagedKindAmongOtherFiles() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/CONCORDE_FXP"));
        Path acf = Files.writeString(folder.resolve("CONCORDE_FXP.acf"), "standard");
        Path vrconfig = Files.writeString(folder.resolve("CONCORDE_FXP_vrconfig.txt"), "standard");
        Path zippedAcf = zip(folder.resolve("CUSTOMIZE/Alternative acf files/No cabin/CONCORDE_FXP.zip"),
                "CONCORDE_FXP.acf", "no cabin", "Copyright.txt", "copyright");
        Path zippedVrconfig = zip(folder.resolve("CUSTOMIZE/Alternative_vrconfig.zip"),
                "CONCORDE_FXP_vrconfig.txt", "vr", "Copyright.txt", "copyright");

        assertThat(new AlternateFileManager(AlternateFileType.ACF, acf).findAlternates(), is(List.of(zippedAcf)));
        assertThat(new AlternateFileManager(AlternateFileType.VR_CONFIG, vrconfig).findAlternates(),
                is(List.of(zippedVrconfig)));
    }

    @Test
    void ignoresFolderEntriesAndMacMetadataWhenCountingTheFilesOfAKindInAZip() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane.acf"), "standard");
        Path withEmptyFolder = zip(folder.resolve("CUSTOMIZE/No gear/plane.zip"),
                "liveries/", "", "plane.acf", "no gear");
        Path withMacMetadata = zip(folder.resolve("CUSTOMIZE/No cabin/plane.zip"),
                "__MACOSX/._plane.acf", "junk", "plane.acf", "no cabin");

        assertThat(new AlternateFileManager(AlternateFileType.ACF, standard).findAlternates(),
                containsInAnyOrder(withEmptyFolder, withMacMetadata));
    }

    @Test
    void recognizesOnlyZipsHoldingExactlyOneFileOfTheManagedKind() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path acf = Files.writeString(folder.resolve("plane.acf"), "standard");
        Path vrconfig = Files.writeString(folder.resolve("plane_vrconfig.txt"), "standard");
        Path acfOnly = zip(folder.resolve("Acf only/plane.zip"), "plane.acf", "x");
        zip(folder.resolve("Two acfs/plane.zip"), "a.acf", "a", "b.acf", "b");
        zip(folder.resolve("Acf in subfolder/plane.zip"), "sub/plane.acf", "sub");
        zip(folder.resolve("AI/plane.zip"), "plane_AI.acf", "ai");
        Path vrconfigOnly = zip(folder.resolve("Vrconfig only/plane.zip"), "plane_vrconfig.txt", "cfg");
        zip(folder.resolve("Two vrconfigs/plane.zip"), "a_vrconfig.txt", "a", "b_vrconfig.txt", "b");
        Files.writeString(Files.createDirectories(folder.resolve("Corrupt")).resolve("plane.zip"), "not a zip");

        assertThat(new AlternateFileManager(AlternateFileType.ACF, acf).findAlternates(), is(List.of(acfOnly)));
        assertThat(new AlternateFileManager(AlternateFileType.VR_CONFIG, vrconfig).findAlternates(),
                is(List.of(vrconfigOnly)));
    }

    @Test
    void switchesOnlyTheRootFileToAnAlternateAndRestoresItsOriginalContent() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane.acf"), "standard");
        Path siblingVariant = Files.writeString(folder.resolve("plane_cargo.acf"), "cargo");
        Path alternate = nestedFile(folder, "VR", "plane.acf", "vr");
        var manager = new AlternateFileManager(AlternateFileType.ACF, standard);

        manager.switchTo(alternate);

        assertThat(Files.readString(standard), is("vr"));
        assertThat(Files.readString(siblingVariant), is("cargo"));
        assertThat(Files.readString(alternate), is("vr"));
        assertThat(manager.canRestore(), is(true));

        manager.restoreStandard();

        assertThat(Files.readString(standard), is("standard"));
        assertThat(manager.canRestore(), is(false));
    }

    @Test
    void switchesTheVrconfigToAZippedAlternateAndRestoresTheStandardOne() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/CONCORDE_FXP"));
        Path acf = Files.writeString(folder.resolve("CONCORDE_FXP.acf"), "acf");
        Path vrconfig = Files.writeString(folder.resolve("CONCORDE_FXP_vrconfig.txt"), "standard");
        Path zipped = zip(folder.resolve("CUSTOMIZE/Alternative_vrconfig.zip"),
                "CONCORDE_FXP_vrconfig.txt", "vr", "Copyright.txt", "copyright");
        byte[] zipBefore = Files.readAllBytes(zipped);
        var manager = new AlternateFileManager(AlternateFileType.VR_CONFIG, vrconfig);

        manager.switchTo(zipped);

        assertThat(Files.readString(vrconfig), is("vr"));
        assertThat(Files.readString(acf), is("acf"));
        assertThat(manager.canRestore(), is(true));
        assertArrayEquals(zipBefore, Files.readAllBytes(zipped));

        manager.restoreStandard();

        assertThat(Files.readString(vrconfig), is("standard"));
        assertThat(manager.canRestore(), is(false));
    }

    @Test
    void switchingBetweenAlternatesKeepsTheOriginalStandardFile() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane.acf"), "standard");
        Path first = nestedFile(folder, "VR", "plane.acf", "vr");
        Path second = nestedFile(folder, "Performance", "plane.acf", "fps");
        var manager = new AlternateFileManager(AlternateFileType.ACF, standard);

        manager.switchTo(first);
        manager.switchTo(second);
        manager.restoreStandard();

        assertThat(Files.readString(standard), is("standard"));
        assertThat(Files.readString(first), is("vr"));
        assertThat(Files.readString(second), is("fps"));
    }

    @Test
    void switchingAndRestoringPreservesThePermissionsOfTheRootFile() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane.acf"), "standard");
        Path alternate = nestedFile(folder, "VR", "plane.acf", "vr");
        assumeTrue(Files.getFileAttributeView(standard, PosixFileAttributeView.class) != null);
        Set<PosixFilePermission> permissions = Set.of(
                PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE, PosixFilePermission.GROUP_READ);
        Files.setPosixFilePermissions(standard, permissions);
        Files.setPosixFilePermissions(alternate, Set.of(
                PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
        var manager = new AlternateFileManager(AlternateFileType.ACF, standard);

        manager.switchTo(alternate);
        assertThat(Files.getPosixFilePermissions(standard), is(permissions));
        manager.restoreStandard();
        assertThat(Files.getPosixFilePermissions(standard), is(permissions));
    }

    @Test
    void refusesToSwitchToAFileThatIsNotAnAlternate() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane.acf"), "standard");
        Path siblingVariant = Files.writeString(folder.resolve("plane_cargo.acf"), "cargo");
        var manager = new AlternateFileManager(AlternateFileType.ACF, standard);

        assertThrows(IOException.class, () -> manager.switchTo(siblingVariant));

        assertThat(Files.readString(standard), is("standard"));
        assertThat(manager.canRestore(), is(false));
    }

    @Test
    void refusesToSwitchToAMissingAlternate() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane.acf"), "standard");
        var manager = new AlternateFileManager(AlternateFileType.ACF, standard);

        assertThrows(IOException.class, () -> manager.switchTo(folder.resolve("VR/plane.acf")));

        assertThat(Files.readString(standard), is("standard"));
        assertThat(manager.canRestore(), is(false));
    }

    @Test
    void refusesToSwitchWhenAnUnrelatedStandardBackupAlreadyExists() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane.acf"), "standard");
        Path alternate = nestedFile(folder, "VR", "plane.acf", "vr");
        Path backup = Files.writeString(folder.resolve(".plane.acf.xpman-standard"), "unrelated");
        var manager = new AlternateFileManager(AlternateFileType.ACF, standard);

        assertThrows(IOException.class, () -> manager.switchTo(alternate));

        assertThat(Files.readString(standard), is("standard"));
        assertThat(Files.readString(backup), is("unrelated"));
    }

    @Test
    void refusesToUseSomethingOtherThanAFileAsTheStandardBackup() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane.acf"), "vr");
        nestedFile(folder, "VR", "plane.acf", "vr");
        Path nextAlternate = nestedFile(folder, "Performance", "plane.acf", "fps");
        Files.createDirectory(standard.resolveSibling(".plane.acf.xpman-standard"));
        var manager = new AlternateFileManager(AlternateFileType.ACF, standard);

        assertThrows(IOException.class, () -> manager.switchTo(nextAlternate));

        assertThat(Files.readString(standard), is("vr"));
    }

    @Test
    void refusesToRestoreOverAFileChangedOutsideXpman() throws Exception {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(folder.resolve("plane.acf"), "standard");
        Path alternate = nestedFile(folder, "VR", "plane.acf", "vr");
        var manager = new AlternateFileManager(AlternateFileType.ACF, standard);
        manager.switchTo(alternate);
        Files.writeString(standard, "manual edit");

        assertThrows(IOException.class, manager::restoreStandard);

        assertThat(Files.readString(standard), is("manual edit"));
        assertThat(manager.canRestore(), is(false));
    }

    /** Writes {@code content} to {@code folder/subFolder/name}, creating the subfolder. */
    private static Path nestedFile(Path folder, String subFolder, String name, String content) throws IOException {
        return Files.writeString(Files.createDirectories(folder.resolve(subFolder)).resolve(name), content);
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
