package com.ogerardin.xpman.test;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xpman.panels.aircraft.UiAircraft;
import com.ogerardin.xpman.panels.aircraft.UiAircraft.AlternateAction;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static com.ogerardin.xpman.util.SpelUtil.eval;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;

class UiAircraftAlternativesTest {

    private static final String ZIPPED_ACF = "CUSTOMIZE/Alternative acf files/No cabin/CONCORDE_FXP.zip";
    private static final String ZIPPED_VR_CONFIG = "CUSTOMIZE/Alternative_vrconfig.zip";

    @TempDir
    Path tempDir;

    @Test
    void listsSwitchingToEveryAlternateOfEveryManagedFileKind() throws Exception {
        Path acf = concorde();

        assertThat(labels(acf), contains(
                "Switch to ACF: " + ZIPPED_ACF,
                "Switch to VR config: " + ZIPPED_VR_CONFIG));
    }

    @Test
    void listsSwitchingBackToTheStandardFileOfEachKindWhoseBackupXpmanHolds() throws Exception {
        Path acf = concorde();
        Path vrconfig = acf.resolveSibling("CONCORDE_FXP_vrconfig.txt");
        actions(acf).get(1).run();

        List<AlternateAction> actions = actions(acf);

        assertThat(actions.stream().map(AlternateAction::label).toList(), contains(
                "Switch to ACF: " + ZIPPED_ACF,
                "Switch back to standard VR config",
                "Switch to VR config: " + ZIPPED_VR_CONFIG));

        actions.get(1).run();

        assertThat(Files.readString(vrconfig), is("standard"));
        assertThat(labels(acf), contains(
                "Switch to ACF: " + ZIPPED_ACF,
                "Switch to VR config: " + ZIPPED_VR_CONFIG));
    }

    @Test
    void exposesTheLabelOfAnActionToTheMenuExpression() throws Exception {
        Path acf = concorde();
        AlternateAction first = actions(acf).getFirst();

        assertThat(eval("#item.label", new UiAircraft(aircraft(acf)), Map.of("item", first)), is(first.label()));
    }

    private static List<String> labels(Path acf) throws Exception {
        return actions(acf).stream().map(AlternateAction::label).toList();
    }

    private static List<AlternateAction> actions(Path acf) throws Exception {
        return new UiAircraft(aircraft(acf)).getAlternateActions();
    }

    private static Aircraft aircraft(Path acf) throws Exception {
        return new Aircraft(new XPlane(acf.getParent().getParent().getParent()), new AcfFile(acf));
    }

    /** A Concorde-like aircraft holding a zipped ACF alternate and a zipped VR config alternate. */
    private Path concorde() throws IOException {
        Path folder = Files.createDirectories(tempDir.resolve("Aircraft/CONCORDE_FXP"));
        Path acf = Files.writeString(folder.resolve("CONCORDE_FXP.acf"), "standard");
        Files.writeString(folder.resolve("CONCORDE_FXP_vrconfig.txt"), "standard");
        zip(folder.resolve(ZIPPED_ACF), "CONCORDE_FXP.acf", "no cabin");
        zip(folder.resolve(ZIPPED_VR_CONFIG), "CONCORDE_FXP_vrconfig.txt", "vr", "Copyright.txt", "copyright");
        return acf;
    }

    /** Zips name and content pairs into {@code zipFile}, creating its parent folder. */
    private static void zip(Path zipFile, String... entries) throws IOException {
        Files.createDirectories(zipFile.getParent());
        try (ZipOutputStream output = new ZipOutputStream(Files.newOutputStream(zipFile))) {
            for (int i = 0; i < entries.length; i += 2) {
                output.putNextEntry(new ZipEntry(entries[i]));
                output.write(entries[i + 1].getBytes(StandardCharsets.UTF_8));
                output.closeEntry();
            }
        }
    }
}
