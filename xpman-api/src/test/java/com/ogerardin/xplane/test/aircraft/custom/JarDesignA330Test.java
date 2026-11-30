package com.ogerardin.xplane.test.aircraft.custom;

import com.ogerardin.xplane.aircraft.Aircraft;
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

    /**
     * JARDesign A330 ACF format — guessed from convention (author contains "JARDesign").
     * The exact field values will need adjustment when a real JARDesign ACF is available.
     */
    private static final String ACF_TEMPLATE = """
            I
            1200 version
            ACF
            PROPERTIES_BEGIN
            P acf/_name Airbus A330-300
            P acf/_studio JARDesign
            P acf/_author JARDesign
            P acf/_version 1.0.0
            PROPERTIES_END
            """;

    @Test
    void recognizesJarDesignAcf() throws Exception {
        Path acfPath = writeAcf();
        Aircraft aircraft = IntrospectionHelper.getBestSubclassInstance(Aircraft.class, null, new AcfFile(acfPath));
        assertThat(aircraft, instanceOf(JarDesignA330.class));
    }

    @Test
    void acceptsCardaEngineMod() throws Exception {
        Path acfPath = writeAcf();
        JarDesignA330 aircraft = new JarDesignA330(null, new AcfFile(acfPath));

        Path zip = tempDir.resolve("mod.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zip.toFile()))) {
            zos.putNextEntry(new ZipEntry("JAR330 Base Folder/objects/PW Engines/test.obj"));
            zos.write("test".getBytes());
            zos.closeEntry();
        }

        assertThat(aircraft.acceptsMod(new ZipArchive(zip)), is(true));
    }

    @Test
    void installModCopiesOnlyEngineFolder() throws Exception {
        Path aircraftFolder = tempDir.resolve("JARDesign A330");
        Path acfPath = aircraftFolder.resolve("A330-300.acf");
        Files.createDirectories(aircraftFolder.resolve("objects/GE Engines"));
        Files.createDirectories(aircraftFolder.resolve("objects/particles"));
        Files.writeString(acfPath, ACF_TEMPLATE);
        Files.writeString(aircraftFolder.resolve("objects/GE Engines/GE_L_Engine.obj"), "placeholder");
        Files.writeString(aircraftFolder.resolve("objects/particles/Particles.obj"), "keep");
        JarDesignA330 aircraft = new JarDesignA330(null, new AcfFile(acfPath));

        Path zip = tempDir.resolve("GE-mod.zip");
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(zip.toFile()))) {
            zos.putNextEntry(new ZipEntry("JAR330 Base Folder/objects/GE Engines/GE_L_Engine.obj"));
            zos.write("Carda GE".getBytes());
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("JAR330 Base Folder/objects/particles/Particles.obj"));
            zos.write("unrelated".getBytes());
            zos.closeEntry();
            zos.putNextEntry(new ZipEntry("PaintKit/engine.psd"));
            zos.write("paint kit".getBytes());
            zos.closeEntry();
        }

        aircraft.installMod(new ZipArchive(zip), (ratio, message) -> {});

        assertThat(Files.readString(aircraftFolder.resolve("objects/GE Engines/GE_L_Engine.obj")), is("Carda GE"));
        assertThat(Files.readString(aircraftFolder.resolve("objects/particles/Particles.obj")), is("keep"));
        assertThat(Files.exists(aircraftFolder.resolve("PaintKit")), is(false));
    }

    private Path writeAcf() throws Exception {
        Path acfPath = tempDir.resolve("A330-300.acf");
        Files.writeString(acfPath, ACF_TEMPLATE);
        return acfPath;
    }
}
