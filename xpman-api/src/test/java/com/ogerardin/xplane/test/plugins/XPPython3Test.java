package com.ogerardin.xplane.test.plugins;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.plugins.custom.python.PythonPlugin;
import com.ogerardin.xplane.plugins.custom.python.XPPython3;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertThrows;

class XPPython3Test {

    private static final String PLUGIN_ROOT = "Resources/plugins/XPPython3";
    private static final String PY_ROOT = "Resources/plugins/PythonPlugins";
    private static final String VERSION_TXT = "XPPython3 v4.8.0 for Python 3.12";

    @TempDir
    Path tempDir;

    /** Lays out an XPPython3 install with a root-level .xpl (matched on every platform). */
    private Path installXppython(String pluginFolder, String versionTxt) throws IOException {
        Path folder = tempDir.resolve(pluginFolder);
        Files.createDirectories(folder);
        Path xpl = folder.resolve("XPPython3.xpl");
        Files.writeString(xpl, "dummy xpl");
        if (versionTxt != null) {
            Files.writeString(folder.resolve("version.txt"), versionTxt);
        }
        return xpl;
    }

    private Path createPythonPlugin(String subFolder, String fileName) throws IOException {
        Path file = tempDir.resolve(PY_ROOT).resolve(subFolder).resolve(fileName);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "# test plugin\n");
        return file;
    }

    private Path xppythonZip(String versionTxt) throws IOException {
        Path zip = Files.createTempFile(tempDir, "xp3", ".zip");
        try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(zip))) {
            out.putNextEntry(new ZipEntry("XPPython3/mac_x64/XPPython3.xpl"));
            out.write("dummy xpl".getBytes());
            out.closeEntry();
            if (versionTxt != null) {
                out.putNextEntry(new ZipEntry("XPPython3/version.txt"));
                out.write(versionTxt.getBytes(StandardCharsets.UTF_8));
                out.closeEntry();
            }
        }
        return zip;
    }

    @Test
    void versionIsReadFromVersionTxt() throws Exception {
        Path xpl = installXppython(PLUGIN_ROOT, VERSION_TXT);

        assertThat(new XPPython3(new XPlane(tempDir), xpl).getVersion(), is("4.8.0"));
    }

    @Test
    void versionFallsBackWhenVersionTxtMissing() throws Exception {
        Path xpl = installXppython(PLUGIN_ROOT, null);

        new XPPython3(new XPlane(tempDir), xpl).getVersion();
    }

    @Test
    void rejectsOtherPlugins() throws Exception {
        Path xpl = installXppython("Resources/plugins/Other", VERSION_TXT);

        assertThrows(InstantiationException.class, () -> new XPPython3(new XPlane(tempDir), xpl));
    }

    @Test
    void isDiscoveredByThePluginManager() throws Exception {
        installXppython(PLUGIN_ROOT, VERSION_TXT);

        List<com.ogerardin.xplane.plugins.Plugin> plugins = new XPlane(tempDir).getPluginManager().getPlugins();

        assertThat(plugins, hasItem(instanceOf(XPPython3.class)));
    }

    @Test
    void parseVersionReturnsNullForGarbage() {
        assertThat(XPPython3.parseVersion("garbage"), is(nullValue()));
    }

    @Test
    void archiveVersionReadsZip() throws Exception {
        assertThat(XPPython3.archiveVersion(new com.ogerardin.xplane.util.zip.ZipArchive(xppythonZip(VERSION_TXT))), is("4.8.0"));
    }

    @Test
    void archiveVersionToleratesTrailingLineBreak() throws Exception {
        assertThat(XPPython3.archiveVersion(new com.ogerardin.xplane.util.zip.ZipArchive(xppythonZip(VERSION_TXT + "\r\n"))), is("4.8.0"));
    }

    @Test
    void archiveVersionIsNullWithoutVersionTxt() throws Exception {
        assertThat(XPPython3.archiveVersion(new com.ogerardin.xplane.util.zip.ZipArchive(xppythonZip(null))), is(nullValue()));
    }

    @Test
    void getScriptsCoversAllThreeStates() throws Exception {
        Path xpl = installXppython(PLUGIN_ROOT, VERSION_TXT);
        createPythonPlugin("", "PI_A.py");
        createPythonPlugin(PythonPlugin.DISABLED_FOLDER, "PI_B.py");
        createPythonPlugin(PythonPlugin.SAMPLES_FOLDER, "PI_C.py");

        List<PythonPlugin> scripts = new XPPython3(new XPlane(tempDir), xpl).getScripts();

        assertThat(scripts, hasSize(3));
        assertThat(scripts.stream().filter(PythonPlugin::isEnabled).count(), is(1L));
        assertThat(scripts.stream().filter(PythonPlugin::isDisabled).count(), is(1L));
        assertThat(scripts.stream().filter(PythonPlugin::isSample).count(), is(1L));
    }

    @Test
    void disabledXppython3HidesScripts() throws Exception {
        Path xpl = installXppython("Resources/plugins (disabled)/XPPython3", VERSION_TXT);
        createPythonPlugin("", "PI_A.py");

        XPPython3 xppython3 = new XPPython3(new XPlane(tempDir), xpl);

        assertThat(xppython3.isEnabled(), is(false));
        assertThat(xppython3.getScripts(), is(empty()));
    }

    @Test
    void linksAndUninstallWarningAreSet() throws Exception {
        XPPython3 xppython3 = new XPPython3(new XPlane(tempDir), installXppython(PLUGIN_ROOT, VERSION_TXT));

        assertThat(xppython3.getLinks().keySet(), contains("Documentation & Downloads"));
        assertThat(xppython3.getLinks().get("Documentation & Downloads").toString(),
                is("https://xppython3.readthedocs.io/en/latest/usage/installation_plugin.html"));
        assertThat(xppython3.getUninstallWarningDetails(), containsString("PythonPlugins"));
    }
}
