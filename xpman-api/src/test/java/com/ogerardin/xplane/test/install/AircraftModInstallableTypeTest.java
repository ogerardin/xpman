package com.ogerardin.xplane.test.install;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.aircraft.AircraftManager;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.install.types.AircraftModInstallableType;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.inspection.Severity;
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
    void recognizesAircraftModWithAircraftLocalPlugin() throws Exception {
        Path zip = createArchiveWith(
                "AircraftMod/objects/part.obj",
                "AircraftMod/PLUGINS/LocalPlugin/mac_x64/LocalPlugin.xpl");

        assertThat(new AircraftModInstallableType().recognizes(new ZipArchive(zip)), is(true));
    }

    @Test
    void rejectsArchiveWithAcfFile() throws Exception {
        Path zip = createArchiveWith("Aircraft/test.acf");
        assertThat(new AircraftModInstallableType().recognizes(new ZipArchive(zip)), is(false));
    }

    @Test
    void preconditionsAllowMultipleRootFolders() throws Exception {
        Path zip = createArchiveWith(
                "JAR330 Base Folder/objects/PW Engines/test.obj",
                "Engine Liveries/Airline/GE Engines/texture.png");

        InspectionResult result = new AircraftModInstallableType().preconditions(null, new ZipArchive(zip));

        assertThat(result.isNotAbort(), is(true));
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
    void installForCalibraCopiesOnlyTheCardaEngineFolder() throws Exception {
        Path targetFolder = tempDir.resolve("Calibra A330-200");
        Path acfFile = targetFolder.resolve("A330-200.acf");
        Files.createDirectories(targetFolder.resolve("objects/PW Engines"));
        Files.createDirectories(targetFolder.resolve("objects/particles"));
        Files.writeString(acfFile, """
                I
                1200 version
                ACF
                PROPERTIES_BEGIN
                P acf/_name Airbus A330-200
                P acf/_studio Laminar Research
                P acf/_author Alex Unruh, Rodrigo Fernandez; A330-200: Calibra Simulations
                P acf/_version 1.0.0
                PROPERTIES_END
                """);
        Files.writeString(targetFolder.resolve("objects/PW Engines/pw_l_engines.obj"), "Calibra placeholder");
        Files.writeString(targetFolder.resolve("objects/particles/Particles.obj"), "keep existing aircraft file");

        Path zip = createArchiveWith(
                "JAR330 Base Folder/objects/PW Engines/pw_l_engines.obj",
                "JAR330 Base Folder/objects/particles/Particles.obj",
                "Liveries/Airline/objects/PW Engines/pw_l_engines.dds",
                "Engine Liveries/Airline/GE Engines/ge_engine.png",
                "GE Mod - Clean Texture/ge_engine.png",
                "PaintKit/ge_engine.psd");
        XPlane xPlane = Mockito.mock(XPlane.class);
        Mockito.when(xPlane.getAircraftManager()).thenReturn(Mockito.mock(AircraftManager.class));
        Aircraft target = new com.ogerardin.xplane.aircraft.custom.CalibraA330(xPlane, new AcfFile(acfFile));

        new AircraftModInstallableType().install(xPlane, new ZipArchive(zip), target, (r, m) -> {});

        assertThat(Files.readString(targetFolder.resolve("objects/PW Engines/pw_l_engines.obj")), is("test"));
        assertThat(Files.readString(targetFolder.resolve("objects/particles/Particles.obj")),
                is("keep existing aircraft file"));
        assertThat(Files.exists(targetFolder.resolve("liveries/Airline")), is(false));
        assertThat(Files.exists(targetFolder.resolve("PaintKit")), is(false));
        assertThat(Files.exists(targetFolder.resolve("GE Mod - Clean Texture")), is(false));
    }

    private Path createArchiveWith(String... entries) throws Exception {
        Path zip = tempDir.resolve("mod.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zip.toFile()))) {
            for (String entry : entries) {
                zos.putNextEntry(new ZipEntry(entry));
                zos.write("test".getBytes());
                zos.closeEntry();
            }
        }
        return zip;
    }
}
