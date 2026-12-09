package com.ogerardin.xplane.plugins.custom.python;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.install.InstallationException;
import com.ogerardin.xplane.install.InstallableType.PostInstallNotice;
import com.ogerardin.xplane.install.inspections.AssertXPPython3Compatible;
import com.ogerardin.xplane.install.types.PluginInstallableType;
import com.ogerardin.xplane.plugins.Plugin;
import com.ogerardin.xplane.util.Maps;
import com.ogerardin.xplane.util.Urls;
import com.ogerardin.xplane.util.platform.Platforms;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.ogerardin.xplane.plugins.custom.python.PythonPlugin.DISABLED_FOLDER;
import static com.ogerardin.xplane.plugins.custom.python.PythonPlugin.SAMPLES_FOLDER;
import static com.ogerardin.xplane.plugins.custom.python.PythonPlugin.isPythonPluginName;
import static com.ogerardin.xplane.util.IntrospectionHelper.*;

/**
 * Specialization of {@link Plugin} for <a href="https://xppython3.readthedocs.io/">XPPython3</a>, a Python
 * scripting engine for X-Plane.
 * <p>
 * The version is read from the {@code version.txt} the distribution ships in its folder
 * ({@code XPPython3 v4.8.0 for Python 3.12}). The Python plugins XPPython3 loads live in the sibling
 * {@code PythonPlugins} folder and are exposed as {@link PythonPlugin}s.
 *
 * @see PythonPlugin
 * @see XPPython3InstallableType
 */
@SuppressWarnings("unused")
@Slf4j
public class XPPython3 extends Plugin {

    public static final String FOLDER_NAME = "XPPython3";

    /** The installation guide, which carries the download table. The docs site has no "stable" alias, so "latest" is the durable form. */
    static final String DOCS_URL = "https://xppython3.readthedocs.io/en/latest/usage/installation_plugin.html";

    private static final String VERSION_FILE = "version.txt";
    private static final Pattern VERSION_PATTERN = Pattern.compile("v(\\d+(?:\\.\\d+)*)");

    @Getter(lazy = true)
    private final List<PythonPlugin> scripts = loadScripts();

    public XPPython3(XPlane xPlane, Path xplFile) throws InstantiationException {
        super(xPlane, xplFile, "XPPython3", "Python scripting engine for X-Plane");
        require(getBaseFolder(xplFile).getFileName().toString().equalsIgnoreCase(FOLDER_NAME));
    }

    /** Extracts the version from a {@code version.txt} line such as {@code XPPython3 v4.8.0 for Python 3.12}. */
    public static String parseVersion(String versionTxtContent) {
        if (versionTxtContent == null) {
            return null;
        }
        Matcher matcher = VERSION_PATTERN.matcher(versionTxtContent);
        return matcher.find() ? matcher.group(1) : null;
    }

    /** The XPPython3 version an archive declares in its {@code XPPython3/version.txt}, or null when absent or unreadable. */
    public static String archiveVersion(Archive archive) {
        Optional<Path> versionEntry = versionEntry(archive);
        if (versionEntry.isEmpty()) {
            return null;
        }
        try {
            return parseVersion(archive.getAsText(versionEntry.get()));
        } catch (IOException e) {
            log.warn("Failed to read {} in {}", versionEntry.get(), archive.getSourcePath(), e);
            return null;
        }
    }

    private static Optional<Path> versionEntry(Archive archive) {
        return archive.getPaths().stream()
                .filter(path -> path.getFileName().toString().equals(VERSION_FILE))
                .filter(path -> path.getParent() != null)
                .filter(path -> path.getParent().getFileName().toString().equalsIgnoreCase(FOLDER_NAME))
                .findFirst();
    }

    @Override
    public String getVersion() {
        String version = parseVersion(readVersionFile(getBaseFolder().resolve(VERSION_FILE)));
        return version != null ? version : super.getVersion();
    }

    private static String readVersionFile(Path versionFile) {
        if (!Files.isRegularFile(versionFile)) {
            return null;
        }
        try {
            return Files.readString(versionFile);
        } catch (IOException e) {
            log.warn("Failed to read {}", versionFile, e);
            return null;
        }
    }

    /** The enabled, disabled and sample Python plugins, sorted by name; empty while this plugin is disabled. */
    private List<PythonPlugin> loadScripts() {
        if (!isEnabled()) {
            log.debug("XPPython3 is disabled; hiding Python plugins");
            return List.of();
        }
        Path root = PythonPlugin.folder(getXPlane());
        return Stream.of(root, root.resolve(DISABLED_FOLDER), root.resolve(SAMPLES_FOLDER))
                .flatMap(XPPython3::listEntries)
                .filter(path -> isPythonPluginName(path.getFileName().toString()))
                .map(path -> new PythonPlugin(getXPlane(), path))
                .sorted(Comparator.comparing(PythonPlugin::getName))
                .toList();
    }

    private static Stream<Path> listEntries(Path folder) {
        if (!Files.isDirectory(folder)) {
            return Stream.empty();
        }
        try (Stream<Path> entries = Files.list(folder)) {
            return entries.toList().stream();
        } catch (IOException e) {
            log.warn("Failed to list {}", folder, e);
            return Stream.empty();
        }
    }

    // distributed as plain zips: there is no Skunkcrafts config to honor
    @Override
    protected boolean supportsSkunkcrafts() {
        return false;
    }

    @SneakyThrows
    @Override
    public Map<String, URL> getLinks() {
        return Maps.mapOf("Documentation & Downloads", Urls.url(DOCS_URL));
    }

    @Override
    public String getUninstallWarningDetails() {
        return " Python plugins installed in the PythonPlugins folder are left in place.";
    }

    /**
     * Installable type for the XPPython3 plugin. Recognizes archives by their {@code XPPython3/version.txt},
     * checks the archive's version against the X-Plane it targets, and clears the macOS quarantine attribute
     * the download leaves behind, without which X-Plane refuses to load the plugin.
     * Extends PluginInstallableType so it wins type detection over the generic plugin type.
     */
    @SuppressWarnings("unused")
    public static class XPPython3InstallableType extends PluginInstallableType {

        @Override
        public String description() {
            return "XPPython3 plugin";
        }

        @Override
        public String description(Archive archive) {
            String version = XPPython3.archiveVersion(archive);
            return version == null ? description() : "XPPython3 " + version + " plugin";
        }

        @Override
        public boolean recognizes(Archive archive) {
            return versionEntry(archive).isPresent()
                    && archive.getPaths().stream()
                    .anyMatch(path -> path.getFileName().toString().equalsIgnoreCase(FOLDER_NAME + ".xpl"));
        }

        @Override
        public InspectionResult preconditions(XPlane xPlane, Archive archive) {
            return super.preconditions(xPlane, archive)
                    .append(new AssertXPPython3Compatible(xPlane).inspect(archive));
        }

        @Override
        public void install(XPlane xPlane, Archive archive, ProgressListener progress) throws InstallationException {
            super.install(xPlane, archive, progress);
            // the plugin is unsigned, so Gatekeeper refuses to load it while the download is quarantined
            Platforms.getCurrent().removeQuarantine(xPlane.getPaths().plugins().resolve(FOLDER_NAME));
        }

        @Override
        public Optional<PostInstallNotice> postInstallNotice(Archive archive) {
            return Optional.of(new PostInstallNotice(
                    "Start X-Plane and load any aircraft to complete the XPPython3 installation. "
                            + "XPPython3 creates the PythonPlugins folder on first run.",
                    "Installation guide", DOCS_URL));
        }
    }
}
