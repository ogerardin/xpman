package com.ogerardin.xplane.test.python;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.plugins.custom.python.PythonPlugin;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.*;

class PythonPluginTest {

    private static final String ROOT = "Resources/plugins/PythonPlugins";

    @TempDir
    Path tempDir;

    private XPlane newXPlane() throws Exception {
        return new XPlane(tempDir);
    }

    /** Writes a plugin file under PythonPlugins/<subFolder>/, creating any missing parent folder. */
    private Path createPlugin(String subFolder, String fileName) throws IOException {
        Path file = tempDir.resolve(ROOT).resolve(subFolder).resolve(fileName);
        Files.createDirectories(file.getParent());
        Files.writeString(file, "# test plugin\n");
        return file;
    }

    /** A plugin whose "Trash" records each path and really removes it, as the OS Trash does. */
    private PythonPlugin trashingPlugin(XPlane xPlane, Path path, List<Path> trashed) throws Exception {
        return new PythonPlugin(xPlane, path) {
            @Override
            protected void moveToTrash(Path trashedPath) throws IOException {
                trashed.add(trashedPath);
                try (var entries = Files.walk(trashedPath)) {
                    entries.sorted(Comparator.reverseOrder()).forEach(entry -> entry.toFile().delete());
                }
            }
        };
    }

    @Test
    void enabledWhenAtTopLevel() throws Exception {
        PythonPlugin plugin = new PythonPlugin(newXPlane(), createPlugin("", "PI_A.py"));

        assertThat(plugin.isEnabled(), is(true));
        assertThat(plugin.isDisabled(), is(false));
        assertThat(plugin.isSample(), is(false));
    }

    @Test
    void disabledWhenInDisabledFolder() throws Exception {
        PythonPlugin plugin = new PythonPlugin(newXPlane(), createPlugin("disabled", "PI_A.py"));

        assertThat(plugin.isDisabled(), is(true));
        assertThat(plugin.isEnabled(), is(false));
    }

    @Test
    void sampleWhenInSamplesFolder() throws Exception {
        PythonPlugin plugin = new PythonPlugin(newXPlane(), createPlugin("samples", "PI_A.py"));

        assertThat(plugin.isSample(), is(true));
        assertThat(plugin.isEnabled(), is(false));
        assertThat(plugin.isDisabled(), is(false));
    }

    @Test
    void disableMovesFileToDisabledFolder() throws Exception {
        Path file = createPlugin("", "PI_A.py");
        PythonPlugin plugin = new PythonPlugin(newXPlane(), file);
        Path disabledFile = tempDir.resolve(ROOT).resolve("disabled/PI_A.py");

        plugin.setEnabled(false);

        assertThat(Files.exists(disabledFile), is(true));
        assertThat(Files.exists(file), is(false));
        // the same object stays truthful after the move (menus, reveal, uninstall act on the new path)
        assertThat(plugin.isDisabled(), is(true));
        assertThat(plugin.getPath(), is(disabledFile));
    }

    @Test
    void enableMovesFileBackToTopLevel() throws Exception {
        Path file = createPlugin("", "PI_A.py");
        PythonPlugin plugin = new PythonPlugin(newXPlane(), file);
        plugin.setEnabled(false);

        plugin.setEnabled(true);

        assertThat(Files.exists(file), is(true));
        assertThat(Files.exists(tempDir.resolve(ROOT).resolve("disabled/PI_A.py")), is(false));
        assertThat(new PythonPlugin(newXPlane(), file).isEnabled(), is(true));
    }

    @Test
    void promoteSampleMovesItToTopLevel() throws Exception {
        Path sample = createPlugin("samples", "PI_S.py");
        PythonPlugin plugin = new PythonPlugin(newXPlane(), sample);

        plugin.setEnabled(true);

        Path promoted = tempDir.resolve(ROOT).resolve("PI_S.py");
        assertThat(Files.exists(promoted), is(true));
        assertThat(Files.exists(sample), is(false));
        assertThat(plugin.isEnabled(), is(true));
    }

    @Test
    void disablingASampleIsANoOp() throws Exception {
        Path sample = createPlugin("samples", "PI_S.py");
        PythonPlugin plugin = new PythonPlugin(newXPlane(), sample);

        plugin.setEnabled(false);

        assertThat(plugin.getPath(), is(sample));
        assertThat(plugin.isSample(), is(true));
    }

    @Test
    void enableIsIdempotent() throws Exception {
        Path file = createPlugin("", "PI_A.py");
        PythonPlugin plugin = new PythonPlugin(newXPlane(), file);

        plugin.setEnabled(true);

        assertThat(plugin.getPath(), is(file));
    }

    @Test
    void enableOverwritesStalePeer() throws Exception {
        Path stale = createPlugin("", "PI_A.py");
        Files.writeString(stale, "-- stale\n");
        Path fresh = createPlugin("disabled", "PI_A.py");
        Files.writeString(fresh, "-- fresh\n");
        List<Path> trashed = new ArrayList<>();

        trashingPlugin(newXPlane(), fresh, trashed).setEnabled(true);

        assertThat(Files.readString(stale), is("-- fresh\n"));
        // the replaced copy goes to the Trash rather than being lost in place
        assertThat(trashed, contains(stale));
    }

    @Test
    void enableOverwritesStaleFolderPeer() throws Exception {
        Path staleMain = createPlugin("", "PI_Foo/PI_Foo.py");
        Files.writeString(staleMain, "-- stale\n");
        Path freshMain = createPlugin("disabled", "PI_Foo/PI_Foo.py");
        Files.writeString(freshMain, "-- fresh\n");
        List<Path> trashed = new ArrayList<>();

        PythonPlugin plugin = trashingPlugin(newXPlane(), freshMain.getParent(), trashed);

        plugin.setEnabled(true);

        assertThat(trashed, contains(staleMain.getParent()));
        assertThat(Files.readString(staleMain), is("-- fresh\n"));
        assertThat(plugin.isEnabled(), is(true));
    }

    @Test
    void folderPluginMovesAsAWhole() throws Exception {
        Path mainFile = createPlugin("", "PI_Foo/PI_Foo.py");
        PythonPlugin plugin = new PythonPlugin(newXPlane(), mainFile.getParent());

        plugin.setEnabled(false);

        Path disabledMain = tempDir.resolve(ROOT).resolve("disabled/PI_Foo/PI_Foo.py");
        assertThat(Files.exists(disabledMain), is(true));
        assertThat(Files.exists(mainFile), is(false));
        assertThat(plugin.getPath(), is(disabledMain.getParent()));
    }

    @Test
    void metadataComesFromXPluginStart() throws Exception {
        Path file = createPlugin("", "PI_Hello.py");
        Files.writeString(file, """
                class PythonInterface:
                    def XPluginStart(self):
                        self.Name = "HelloWorld1 v1.0"
                        self.Sig = "helloWorld1.demos.xppython3"
                        self.Desc = "A test plugin."
                        return self.Name, self.Sig, self.Desc
                """);

        PythonPlugin plugin = new PythonPlugin(newXPlane(), file);

        assertThat(plugin.getName(), is("HelloWorld1 v1.0"));
        assertThat(plugin.getDesc(), is("A test plugin."));
        assertThat(plugin.getVersion(), is("1.0"));
    }

    @Test
    void nameFallsBackToFileName() throws Exception {
        Path file = createPlugin("", "PI_Foo.py");
        Files.writeString(file, "# no metadata here\n");

        PythonPlugin plugin = new PythonPlugin(newXPlane(), file);

        assertThat(plugin.getName(), is("Foo"));
        assertThat(plugin.getVersion(), is(nullValue()));
        assertThat(plugin.getDesc(), is(nullValue()));
    }

    @Test
    void uninstallMovesEntryToTrash() throws Exception {
        Path file = createPlugin("", "PI_A.py");
        List<Path> trashed = new ArrayList<>();
        PythonPlugin plugin = new PythonPlugin(newXPlane(), file) {
            @Override
            protected void moveToTrash(Path path) {
                trashed.add(path);
            }
        };

        plugin.uninstall();

        assertThat(trashed, contains(file));
    }
}
