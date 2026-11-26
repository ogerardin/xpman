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

        Path acfFile = targetFolder.resolve("A330-200.acf");
        Files.writeString(acfFile, "");
        AcfFile acf = new AcfFile(acfFile);

        Aircraft target = Mockito.mock(Aircraft.class);
        Mockito.when(target.getAcfFile()).thenReturn(acf);

        XPlane xPlane = Mockito.mock(XPlane.class);
        AircraftManager manager = Mockito.mock(AircraftManager.class);
        Mockito.when(xPlane.getAircraftManager()).thenReturn(manager);

        new AircraftModInstallableType().install(xPlane, new ZipArchive(zip), target, (r, m) -> {});

        assertThat(Files.exists(targetFolder.resolve("objects/PW Engines/test.obj")), is(true));
    }

    private Path createArchiveWith(String entry) throws Exception {
        Path zip = tempDir.resolve("mod.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zip.toFile()))) {
            zos.putNextEntry(new ZipEntry(entry));
            zos.write("test".getBytes());
            zos.closeEntry();
        }
        return zip;
    }
}
