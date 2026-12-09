package com.ogerardin.xplane.test.install;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.XPlaneMajorVersion;
import com.ogerardin.xplane.XPlaneVariant;
import com.ogerardin.xplane.inspection.InspectionMessage;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.inspection.Severity;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import com.ogerardin.xplane.install.inspections.AssertXPPython3Compatible;
import com.ogerardin.xplane.plugins.custom.python.XPPython3.XPPython3InstallableType;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.ZipArchive;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests recognition, X-Plane compatibility checks and installation of XPPython3 archives.
 */
class XPPython3InstallableTypeTest {

    private static final ProgressListener NO_PROGRESS = (ratio, message) -> {};
    private static final String V4 = "XPPython3 v4.8.0 for Python 3.12";
    private static final String V3 = "XPPython3 v3.1.5 for Python 3.10";

    @TempDir
    Path tempFolder;

    @Test
    void recognizesXppython3Archive() throws IOException {
        assertThat(new XPPython3InstallableType().recognizes(new ZipArchive(xppythonZip(V4))), is(true));
    }

    @Test
    void doesNotRecognizeArchiveWithoutVersionTxt() throws IOException {
        assertThat(new XPPython3InstallableType().recognizes(new ZipArchive(xppythonZip(null))), is(false));
    }

    @Test
    void doesNotRecognizeGenericPluginArchive() throws IOException {
        assertThat(new XPPython3InstallableType().recognizes(new ZipArchive(genericPluginZip())), is(false));
    }

    @Test
    void isDiscoveredAsAnInstallableType() throws IOException {
        ArchiveInstallSource source = ArchiveInstallSource.ofZip(xppythonZip(V4));

        assertThat(source.getInstallableType().get(), instanceOf(XPPython3InstallableType.class));
    }

    @Test
    void descriptionCarriesTheArchiveVersion() throws IOException {
        ZipArchive archive = new ZipArchive(xppythonZip(V4));

        assertThat(new XPPython3InstallableType().description(archive), is("XPPython3 4.8.0 plugin"));
    }

    @Test
    void blocksV3OnXPlane12() throws Exception {
        InspectionResult result = new XPPython3InstallableType()
                .preconditions(versionMock("12.4.4", XPlaneMajorVersion.XP12), new ZipArchive(xppythonZip(V3)));

        assertThat(result.getMessages(), hasItem(allOf(
                hasProperty("severity", is(Severity.ERROR)),
                hasProperty("abort", is(true)),
                hasProperty("message", containsString("XPPython3 v4")))));
        assertThat(result.isNotAbort(), is(false));
    }

    @Test
    void warnsV4OnXPlane11() throws Exception {
        InspectionResult result = new XPPython3InstallableType()
                .preconditions(versionMock("11.55.1", XPlaneMajorVersion.XP11), new ZipArchive(xppythonZip(V4)));

        assertThat(result.getMessages(), hasItem(allOf(
                hasProperty("severity", is(Severity.WARN)),
                hasProperty("message", containsString("3.1.5")))));
        assertThat(result.stream().noneMatch(InspectionMessage::isError), is(true));
        assertThat(result.isNotAbort(), is(true));
    }

    @Test
    void v3OnXPlane11IsSilent() throws Exception {
        assertThat(compatibilityMessages(versionMock("11.55.1", XPlaneMajorVersion.XP11), xppythonZip(V3)), is(empty()));
    }

    @Test
    void nullXPlaneVersionIsSilent() throws Exception {
        assertThat(compatibilityMessages(versionMock(null, XPlaneMajorVersion.XP12), xppythonZip(V3)), is(empty()));
    }

    @Test
    void unparseableArchiveVersionIsSilent() throws Exception {
        assertThat(compatibilityMessages(versionMock("12.4.4", XPlaneMajorVersion.XP12), xppythonZip("garbage")), is(empty()));
    }

    @Test
    void installsXPPython3() throws Exception {
        XPlane xPlane = new XPlane(tempFolder);

        new XPPython3InstallableType().install(xPlane, new ZipArchive(xppythonZip(V4)), NO_PROGRESS);

        Path installed = xPlane.getPaths().plugins().resolve("XPPython3");
        assertThat(Files.exists(installed.resolve("version.txt")), is(true));
        assertThat(Files.exists(installed.resolve("XPPython3.xpl")), is(true));
    }

    @Test
    void refusesArchiveBuiltForAnotherOs() throws Exception {
        InspectionResult result = new AssertXPPython3Compatible(variantMock(XPlaneVariant.MAC))
                .inspect(new ZipArchive(xppythonZipFor("lin_x64", V4)));

        assertThat(result.getMessages(), hasItem(allOf(
                hasProperty("severity", is(Severity.ERROR)),
                hasProperty("abort", is(true)),
                hasProperty("message", allOf(
                        containsString("Linux"), containsString("macOS"), containsString("xp3-darwin.zip"))))));
    }

    @Test
    void acceptsArchiveBuiltForTheXPlaneOs() throws Exception {
        assertThat(compatibilityMessages(variantMock(XPlaneVariant.LINUX), xppythonZipFor("lin_x64", V4)), is(empty()));
    }

    @Test
    void acceptsArchiveWithoutPlatformFolder() throws Exception {
        assertThat(compatibilityMessages(variantMock(XPlaneVariant.MAC), xppythonZip(V4)), is(empty()));
    }

    @Test
    void unrecognizedXPlaneAcceptsAnyFlavor() throws Exception {
        assertThat(compatibilityMessages(variantMock(XPlaneVariant.UNKNOWN), xppythonZipFor("lin_x64", V4)), is(empty()));
    }

    @Test
    void wrongFlavorIsReportedInsteadOfTheVersionWarning() throws Exception {
        XPlane macOnXp11 = variantMock(XPlaneVariant.MAC);
        when(macOnXp11.getVersion()).thenReturn("11.55.1");
        when(macOnXp11.getMajorVersion()).thenReturn(XPlaneMajorVersion.XP11);

        InspectionResult result = new AssertXPPython3Compatible(macOnXp11)
                .inspect(new ZipArchive(xppythonZipFor("win_x64", V4)));

        assertThat(result.getMessages(), hasSize(1));
        assertThat(result.getMessages().get(0).getSeverity(), is(Severity.ERROR));
    }

    @Test
    void wrongFlavorBlocksTheInstallation() throws Exception {
        InspectionResult result = new XPPython3InstallableType()
                .preconditions(variantMock(XPlaneVariant.MAC), new ZipArchive(xppythonZipFor("lin_x64", V4)));

        assertThat(result.isNotAbort(), is(false));
    }

    /** A mocked X-Plane of the given flavor (decided by its own files, never by the host), backed by a temp install. */
    private XPlane variantMock(XPlaneVariant variant) throws Exception {
        XPlane real = new XPlane(tempFolder);
        XPlane xPlane = mock(XPlane.class);
        when(xPlane.getVariant()).thenReturn(variant);
        when(xPlane.getVersion()).thenReturn("12.4.4");
        when(xPlane.getMajorVersion()).thenReturn(XPlaneMajorVersion.XP12);
        when(xPlane.getPaths()).thenReturn(real.getPaths());
        when(xPlane.getPluginManager()).thenReturn(real.getPluginManager());
        return xPlane;
    }

    @Test
    void postInstallNoticePointsToTheGuide() throws IOException {
        var notice = new XPPython3InstallableType().postInstallNotice(new ZipArchive(xppythonZip(V4)));

        assertThat(notice.isPresent(), is(true));
        assertThat(notice.get().actionUrl(), is("https://xppython3.readthedocs.io/en/latest/usage/installation_plugin.html"));
        assertThat(notice.get().message(), containsString("aircraft"));
    }

    /** Only the messages raised by the compatibility check, which all carry an "XPPython3 v…" object. */
    private java.util.List<InspectionMessage> compatibilityMessages(XPlane xPlane, Path zip) throws IOException {
        InspectionResult result = new XPPython3InstallableType().preconditions(xPlane, new ZipArchive(zip));
        return result.stream()
                .filter(message -> String.valueOf(message.getObject()).startsWith("XPPython3"))
                .toList();
    }

    /** A mocked X-Plane reporting the given version, backed by a real temp install (the CalibraA330 idiom). */
    private XPlane versionMock(String version, XPlaneMajorVersion major) throws Exception {
        XPlane real = new XPlane(tempFolder);
        XPlane xPlane = mock(XPlane.class);
        when(xPlane.getVersion()).thenReturn(version);
        when(xPlane.getMajorVersion()).thenReturn(major);
        when(xPlane.getPaths()).thenReturn(real.getPaths());
        when(xPlane.getPluginManager()).thenReturn(real.getPluginManager());
        return xPlane;
    }

    private static void zipEntry(ZipOutputStream out, String name, String content) throws IOException {
        out.putNextEntry(new ZipEntry(name));
        out.write(content.getBytes(StandardCharsets.UTF_8));
        out.closeEntry();
    }

    /** A marker-free XPPython3 archive (root-level .xpl), so these tests exercise versions rather than OS flavors. */
    private Path xppythonZip(String versionTxt) throws IOException {
        return xppythonZipFor(null, versionTxt);
    }

    /** An XPPython3 archive whose single binary sits in the given platform folder (e.g. lin_x64). */
    private Path xppythonZipFor(String platformFolder, String versionTxt) throws IOException {
        Path zip = Files.createTempFile(tempFolder, "xp3", ".zip");
        String binary = platformFolder == null ? "XPPython3/XPPython3.xpl" : "XPPython3/" + platformFolder + "/XPPython3.xpl";
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            zipEntry(out, binary, "dummy xpl content");
            if (versionTxt != null) {
                zipEntry(out, "XPPython3/version.txt", versionTxt);
            }
        }
        return zip;
    }

    private Path genericPluginZip() throws IOException {
        Path zip = Files.createTempFile(tempFolder, "generic-plugin", ".zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            zipEntry(out, "Other/mac_x64/Other.xpl", "dummy xpl content");
        }
        return zip;
    }
}
