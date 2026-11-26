package com.ogerardin.xplane.test.install;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.aircraft.custom.CalibraA330;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import com.ogerardin.xplane.install.GenericInstaller;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;

/**
 * Integration test for the aircraft mod install flow.
 *
 * <p>Verifies the full flow: archive type detection → compatible aircraft identification →
 * target selection → installation → file extraction.</p>
 */
class AircraftModIntegrationTest {

    @TempDir
    Path tempDir;

    /** Real ACF format as used by CalibraA330Test. */
    private static final String CALIBRA_ACF = """
            I
            1200 version
            ACF
            PROPERTIES_BEGIN
            P acf/_name Airbus A330-200
            P acf/_studio Laminar Research
            P acf/_author Alex Unruh, Rodrigo Fernandez; A330-200: Calibra Simulations
            P acf/_version 1.0.0
            PROPERTIES_END
            """;

    @Test
    void fullInstallFlowWithSingleCompatibleAircraft() throws Exception {
        // Create a mock X-Plane installation with a Calibra A330
        Path xpRoot = tempDir.resolve("X-Plane");
        Path aircraftDir = xpRoot.resolve("Aircraft/CalibraA330");
        Files.createDirectories(aircraftDir);

        Path acfFile = aircraftDir.resolve("A330-200.acf");
        Files.writeString(acfFile, CALIBRA_ACF);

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

        // Verify preconditions pass (no errors)
        var result = installer.inspect();
        assertThat(result.stream().noneMatch(m -> m.getSeverity() == com.ogerardin.xplane.inspection.Severity.ERROR), is(true));

        // Get the compatible aircraft
        List<Aircraft> compatible = xPlane.getAircraftManager().getAircraftCompatibleWith(source);
        assertThat(compatible.size(), is(1));
        assertThat(compatible.get(0), instanceOf(CalibraA330.class));

        // Set target and install
        installer.setTarget(compatible.get(0));
        installer.install((ratio, message) -> {});

        // Verify extraction: the "JAR330 Base Folder/" prefix is stripped,
        // so the file lands at <aircraft folder>/objects/PW Engines/pw_engine.obj
        Path expectedFile = aircraftDir.resolve("objects/PW Engines/pw_engine.obj");
        assertThat("Mod file should be extracted into the aircraft folder", Files.exists(expectedFile), is(true));
    }
}
