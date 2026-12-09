package com.ogerardin.xplane.test.install;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.XPlaneVariant;
import com.ogerardin.xplane.inspection.InspectionMessage;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.inspection.Severity;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import com.ogerardin.xplane.plugins.PluginManager;
import com.ogerardin.xplane.plugins.custom.python.PythonPlugin;
import com.ogerardin.xplane.plugins.custom.python.PythonPlugin.PythonPluginInstallableType;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests recognition, preconditions and installation of archives holding Python plugins for XPPython3.
 */
class PythonPluginInstallableTypeTest {

    private static final ProgressListener NO_PROGRESS = (ratio, message) -> {};

    @TempDir
    Path tempFolder;

    @Test
    void recognizesSingleFilePlugin() throws IOException {
        assertThat(new PythonPluginInstallableType().recognizes(new ZipArchive(zip("PI_Hello.py"))), is(true));
    }

    @Test
    void recognizesFolderPluginWithoutDirectoryEntry() throws IOException {
        assertThat(new PythonPluginInstallableType().recognizes(new ZipArchive(zip("PI_Foo/PI_Foo.py"))), is(true));
    }

    @Test
    void doesNotRecognizePlainPythonFile() throws IOException {
        assertThat(new PythonPluginInstallableType().recognizes(new ZipArchive(zip("hello.py"))), is(false));
    }

    @Test
    void doesNotRecognizeArchiveContainingXpl() throws IOException {
        assertThat(new PythonPluginInstallableType().recognizes(new ZipArchive(zip("PI_Bundled.py", "XPPython3/mac_x64/XPPython3.xpl"))), is(false));
    }

    @Test
    void doesNotRecognizeXppython3Archive() throws IOException {
        assertThat(new PythonPluginInstallableType().recognizes(new ZipArchive(zip("XPPython3/version.txt", "XPPython3/mac_x64/XPPython3.xpl"))), is(false));
    }

    @Test
    void doesNotRecognizeAircraftLocalPluginArchive() throws IOException {
        assertThat(new PythonPluginInstallableType().recognizes(new ZipArchive(zip("Aircraft/Foo/plugins/PythonPlugins/PI_Foo.py"))), is(false));
    }

    @Test
    void doesNotRecognizeSceneryLocalPluginArchive() throws IOException {
        assertThat(new PythonPluginInstallableType().recognizes(new ZipArchive(zip("Custom Scenery/X/plugins/PythonPlugins/PI_Foo.py"))), is(false));
    }

    @Test
    void recognizesFullStructureGlobalArchive() throws IOException {
        assertThat(new PythonPluginInstallableType().recognizes(new ZipArchive(zip("Resources/plugins/PythonPlugins/PI_Foo.py"))), is(true));
    }

    @Test
    void doesNotLoadAllPluginsToCheckInstallation() throws Exception {
        XPlane real = new XPlane(tempFolder);
        XPlane xPlane = mock(XPlane.class);
        when(xPlane.getPaths()).thenReturn(real.getPaths());
        PluginManager pluginManager = mock(PluginManager.class);
        when(xPlane.getPluginManager()).thenReturn(pluginManager);

        new PythonPluginInstallableType().preconditions(xPlane, new ZipArchive(zip("PI_Hello.py")));

        // a full plugin load reads every .xpl and phones home: it must not run from an install inspection
        verify(pluginManager, never()).getPlugins();
    }

    @Test
    void blocksWhenXppython3IsDisabled() throws Exception {
        Path pluginFolder = tempFolder.resolve("Resources/plugins (disabled)/XPPython3");
        Files.createDirectories(pluginFolder);
        Files.writeString(pluginFolder.resolve("XPPython3.xpl"), "dummy xpl");

        InspectionResult result = new PythonPluginInstallableType()
                .preconditions(new XPlane(tempFolder), new ZipArchive(zip("PI_Hello.py")));

        assertThat(result.getMessages(), hasItem(hasProperty("severity", is(Severity.ERROR))));
    }

    @Test
    void isDiscoveredAsAnInstallableType() throws IOException {
        ArchiveInstallSource source = ArchiveInstallSource.ofZip(zip("PI_Hello.py"));

        assertThat(source.getInstallableType().get(), instanceOf(PythonPluginInstallableType.class));
    }

    @Test
    void blocksWhenXppython3IsMissing() throws Exception {
        InspectionResult result = new PythonPluginInstallableType()
                .preconditions(new XPlane(tempFolder), new ZipArchive(zip("PI_Hello.py")));

        assertThat(result.getMessages(), hasItem(allOf(
                hasProperty("severity", is(Severity.ERROR)),
                hasProperty("abort", is(true)),
                hasProperty("message", containsString("XPPython3")))));
    }

    @Test
    void allowsWhenXppython3IsInstalled() throws Exception {
        InspectionResult result = new PythonPluginInstallableType()
                .preconditions(xPlaneWithXppython3(), new ZipArchive(zip("PI_Hello.py")));

        assertThat(result.stream().noneMatch(InspectionMessage::isError), is(true));
    }

    @Test
    void blocksWhenXppython3IsBuiltForAnotherOs() throws Exception {
        installXppython3Files("lin_x64");

        InspectionResult result = new PythonPluginInstallableType()
                .preconditions(variantMock(XPlaneVariant.MAC), new ZipArchive(zip("PI_Hello.py")));

        assertThat(result.getMessages(), hasItem(allOf(
                hasProperty("severity", is(Severity.ERROR)),
                hasProperty("abort", is(true)))));
    }

    @Test
    void allowsWhenXppython3IsBuiltForTheXPlaneOs() throws Exception {
        installXppython3Files("mac_x64");

        InspectionResult result = new PythonPluginInstallableType()
                .preconditions(variantMock(XPlaneVariant.MAC), new ZipArchive(zip("PI_Hello.py")));

        assertThat(result.stream().noneMatch(InspectionMessage::isError), is(true));
    }

    @Test
    void installsIntoPythonPlugins() throws Exception {
        XPlane xPlane = xPlaneWithXppython3();

        new PythonPluginInstallableType().install(xPlane, new ZipArchive(zip("PI_Hello.py")), NO_PROGRESS);

        assertThat(Files.exists(PythonPlugin.folder(xPlane).resolve("PI_Hello.py")), is(true));
    }

    private XPlane xPlaneWithXppython3() throws Exception {
        installXppython3Files(null);
        return new XPlane(tempFolder);
    }

    /** Lays out XPPython3 in the temp install with its binary in the given platform folder (null: root level). */
    private void installXppython3Files(String platformFolder) throws IOException {
        Path binaryFolder = tempFolder.resolve("Resources/plugins/XPPython3");
        if (platformFolder != null) {
            binaryFolder = binaryFolder.resolve(platformFolder);
        }
        Files.createDirectories(binaryFolder);
        Files.writeString(binaryFolder.resolve("XPPython3.xpl"), "dummy xpl");
        Files.writeString(tempFolder.resolve("Resources/plugins/XPPython3/version.txt"), "XPPython3 v4.8.0 for Python 3.12");
    }

    /** A mocked X-Plane of the given flavor (a property of the installation, not of the host), backed by the temp install. */
    private XPlane variantMock(XPlaneVariant variant) throws Exception {
        XPlane real = new XPlane(tempFolder);
        XPlane xPlane = mock(XPlane.class);
        when(xPlane.getVariant()).thenReturn(variant);
        when(xPlane.getPaths()).thenReturn(real.getPaths());
        when(xPlane.getPluginManager()).thenReturn(real.getPluginManager());
        return xPlane;
    }

    /** A zip holding the given entries, each with dummy content and no directory entries. */
    private Path zip(String... entries) throws IOException {
        Path zip = Files.createTempFile(tempFolder, "python-plugin", ".zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (String entry : entries) {
                out.putNextEntry(new ZipEntry(entry));
                out.write("# test".getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        return zip;
    }
}
