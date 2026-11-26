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
        XPlane.XplanePaths paths = Mockito.mock(XPlane.XplanePaths.class);
        Mockito.when(xPlane.getPaths()).thenReturn(paths);
        Mockito.when(paths.aircraft()).thenReturn(tempDir.resolve("Aircraft"));
        
        AircraftManager manager = Mockito.spy(new AircraftManager(xPlane));

        Aircraft compatible = Mockito.mock(Aircraft.class);
        Mockito.when(compatible.acceptsMod(Mockito.any())).thenReturn(true);

        Aircraft incompatible = Mockito.mock(Aircraft.class);
        Mockito.when(incompatible.acceptsMod(Mockito.any())).thenReturn(false);

        // Mock getAircrafts() to return our test list
        Mockito.when(manager.getAircrafts()).thenReturn(List.of(compatible, incompatible));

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
