package com.ogerardin.xplane.test.aircraft.custom;

import com.ogerardin.xplane.aircraft.custom.CalibraA330;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.util.zip.ZipArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

class CalibraA330AcceptsModTest {

    @TempDir
    Path tempDir;

    private static final String ACF_TEMPLATE = """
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
        Files.writeString(acfFile, ACF_TEMPLATE);
        return new CalibraA330(null, new AcfFile(acfFile));
    }
}
