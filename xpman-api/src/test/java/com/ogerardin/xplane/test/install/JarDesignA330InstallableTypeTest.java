package com.ogerardin.xplane.test.install;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.XPlaneMajorVersion;
import com.ogerardin.xplane.XPlaneVariant;
import com.ogerardin.xplane.aircraft.AircraftManager;
import com.ogerardin.xplane.aircraft.custom.JarDesignA330.JarDesignA330InstallableType;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import com.ogerardin.xplane.inspection.Severity;
import com.ogerardin.xplane.util.zip.ZipArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;

class JarDesignA330InstallableTypeTest {

    private static final String ACF_TEMPLATE = """
            I
            %s
            ACF
            PROPERTIES_BEGIN
            P acf/_name A330
            P acf/_studio JARDESIGN (C)
            P acf/_author JARDESIGN (C)
            P acf/_version 4.4
            PROPERTIES_END
            """;

    @TempDir
    Path tempDir;

    @Test
    void archiveSourceSelectsJarDesignTypeForXP11AndXP12Layouts() throws Exception {
        for (var variant : new String[][]{
                {"JD330XP1150", "1100 Version"},
                {"JD330XP1200", "1200 Version"}}) {
            var source = ArchiveInstallSource.ofZip(createPackage(variant[0], variant[1]));
            assertThat(source.getInstallableType().orElseThrow(),
                    instanceOf(JarDesignA330InstallableType.class));
        }
    }

    @Test
    void installsEachVariantAtTheArchiveFolderNameAndStripsOuterWrapper() throws Exception {
        installPackage("JD330XP1150", "1100 Version");
        installPackage("JD330XP1200", "1200 Version");
    }

    @Test
    void overwriteInspectionChecksTheActualInstalledFolder() throws Exception {
        String aircraftFolderName = "JD330XP1150";
        Path aircraftRoot = tempDir.resolve("Aircraft");
        Path installedFolder = aircraftRoot.resolve(aircraftFolderName);
        Files.createDirectories(installedFolder);
        Files.writeString(installedFolder.resolve("a330.acf"), "existing");
        var result = new JarDesignA330InstallableType().preconditions(
                xPlaneAt(aircraftRoot, "11.50", XPlaneMajorVersion.XP11),
                new ZipArchive(createPackage(aircraftFolderName, "1100 Version")));

        assertThat(result.stream().anyMatch(message ->
                message.getSeverity() == Severity.WARN && message.getMessage().contains("overwrite")), is(true));
        assertThat(result.stream().noneMatch(message ->
                message.getMessage().contains("documented for X-Plane 11.41–11.53")), is(true));
    }

    @Test
    void warnsWhenXP11VersionIsOutsideOfficialJardesignRange() throws Exception {
        for (String version : new String[]{"11.40", "11.54"}) {
            var result = new JarDesignA330InstallableType().preconditions(
                    xPlaneAt(tempDir.resolve("Aircraft"), version, XPlaneMajorVersion.XP11),
                    new ZipArchive(createPackage("JD330XP1150", "1100 Version")));

            assertThat(result.stream().anyMatch(message ->
                    message.getSeverity() == Severity.WARN
                            && message.getMessage().contains("11.41–11.53")), is(true));
        }
    }

    @Test
    void doesNotLabelXP12PackageAsXP11BecauseOfOptionalVRAircraft() throws Exception {
        var result = new JarDesignA330InstallableType().preconditions(
                xPlaneAt(tempDir.resolve("Aircraft"), "12.4.4", XPlaneMajorVersion.XP12),
                new ZipArchive(createPackage("JD330XP1200", "1200 Version")));

        assertThat(result.stream().noneMatch(message ->
                message.getMessage().contains("Aircraft is intended for X-Plane 11")), is(true));
    }

    @Test
    void rejectsXP12PackageOnXP11UsingThePackageVersion() throws Exception {
        var result = new JarDesignA330InstallableType().preconditions(
                xPlaneAt(tempDir.resolve("Aircraft"), "11.50", XPlaneMajorVersion.XP11),
                new ZipArchive(createPackage("JD330XP1200", "1200 Version")));

        assertThat(result.stream().anyMatch(message ->
                message.getSeverity() == Severity.ERROR
                        && message.getMessage().contains("JARDesign XP12 package")), is(true));
    }

    @Test
    void warnsWhenXPlanePathContainsNonAsciiCharacters() throws Exception {
        var result = new JarDesignA330InstallableType().preconditions(
                xPlaneAt(tempDir.resolve("X-Plane é/Aircraft"), null, XPlaneMajorVersion.XP11),
                new ZipArchive(createPackage("JD330XP1150", "1100 Version")));

        assertThat(result.stream().anyMatch(message ->
                message.getSeverity() == Severity.WARN && message.getMessage().contains("non-ASCII")), is(true));
    }

    @Test
    void warnsWhenLinuxBuildLacksTheMainAircraftPlugin() throws Exception {
        XPlane xPlane = xPlaneAt(tempDir.resolve("Aircraft"), null, XPlaneMajorVersion.XP11);
        Mockito.when(xPlane.getVariant()).thenReturn(XPlaneVariant.LINUX);
        var result = new JarDesignA330InstallableType().preconditions(
                xPlane, new ZipArchive(createPackage("JD330XP1150", "1100 Version")));

        assertThat(result.stream().anyMatch(message ->
                message.getSeverity() == Severity.WARN && message.getMessage().contains("Linux")), is(true));
    }

    @Test
    void offersManualActivationAndGroundHandlingInstructionsAfterInstall() throws Exception {
        var notice = new JarDesignA330InstallableType()
                .postInstallNotice(new ZipArchive(createPackage("JD330XP1200", "1200 Version")))
                .orElseThrow();
        var xp11Notice = new JarDesignA330InstallableType()
                .postInstallNotice(new ZipArchive(createPackage("JD330XP1150", "1100 Version")))
                .orElseThrow();

        assertThat(notice.message().contains("serial"), is(true));
        assertThat(notice.message().toLowerCase(java.util.Locale.ROOT).contains("reload"), is(true));
        assertThat(notice.message().contains("Ground Handling"), is(true));
        assertThat(notice.actionLabel(), is("Download standard Ground Handling plugin for X-Plane 12"));
        assertThat(notice.actionUrl(), is("https://main.jardesign.org/GHD.html"));
        assertThat(xp11Notice.message().contains("your purchased serial"), is(true));
        assertThat(xp11Notice.actionLabel(), is("Download standard Ground Handling plugin for X-Plane 11"));
        assertThat(xp11Notice.actionUrl(), is("https://main.jardesign.org/GHD.html"));
    }

    private void installPackage(String aircraftFolderName, String specVersion) throws Exception {
        Path aircraftRoot = tempDir.resolve("Aircraft");
        XPlane xPlane = xPlaneAt(aircraftRoot, null, XPlaneMajorVersion.XP11);

        new JarDesignA330InstallableType().install(
                xPlane, new ZipArchive(createPackage(aircraftFolderName, specVersion)), (ratio, message) -> {});

        Path installed = aircraftRoot.resolve(aircraftFolderName);
        assertThat(Files.readString(installed.resolve("a330.acf")).contains(specVersion), is(true));
        assertThat(Files.exists(installed.resolve("!!! Installation.txt")), is(true));
        assertThat(Files.exists(aircraftRoot.resolve("OpenAndReadMe")), is(false));
    }

    private Path createPackage(String aircraftFolderName, String specVersion) throws Exception {
        Path zip = tempDir.resolve(aircraftFolderName + ".zip");
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip.toFile()))) {
            addEntry(out, "OpenAndReadMe/!!! Installation.txt", "outer readme");
            addEntry(out, "OpenAndReadMe/" + aircraftFolderName + "/!!! Installation.txt", "inner readme");
            addEntry(out, "OpenAndReadMe/" + aircraftFolderName + "/a330.acf",
                    ACF_TEMPLATE.formatted(specVersion));
            if (aircraftFolderName.equals("JD330XP1200")) {
                addEntry(out, "OpenAndReadMe/" + aircraftFolderName + "/ACF for VR/a330.acf",
                        ACF_TEMPLATE.formatted("1100 Version"));
                addEntry(out, "OpenAndReadMe/" + aircraftFolderName + "/ACF for VR/a330_fpsboost.acf",
                        ACF_TEMPLATE.formatted("1100 Version"));
            }
            addEntry(out, "OpenAndReadMe/" + aircraftFolderName + "/plugins/330/mac.xpl", "plugin");
        }
        return zip;
    }

    private static void addEntry(ZipOutputStream out, String name, String text) throws Exception {
        out.putNextEntry(new ZipEntry(name));
        out.write(text.getBytes());
        out.closeEntry();
    }

    private XPlane xPlaneAt(Path aircraftRoot, String version, XPlaneMajorVersion major) {
        XPlane xPlane = Mockito.mock(XPlane.class);
        XPlane.XplanePaths paths = Mockito.mock(XPlane.XplanePaths.class);
        Mockito.when(xPlane.getPaths()).thenReturn(paths);
        Mockito.when(paths.aircraft()).thenReturn(aircraftRoot);
        Mockito.when(xPlane.getVersion()).thenReturn(version);
        Mockito.when(xPlane.getMajorVersion()).thenReturn(major);
        Mockito.when(xPlane.getAircraftManager()).thenReturn(Mockito.mock(AircraftManager.class));
        return xPlane;
    }
}
