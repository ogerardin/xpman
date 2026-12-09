package com.ogerardin.xplane.plugins.custom.python;

import com.ogerardin.xplane.Uninstallable;
import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.inspection.Inspectable;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.install.InstallableType;
import com.ogerardin.xplane.install.InstallationException;
import com.ogerardin.xplane.install.inspections.AssertXPPython3Installed;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * A Python plugin loaded by <a href="https://xppython3.readthedocs.io/">XPPython3</a>: a {@code PI_*.py} file or a
 * {@code PI_*} folder under {@code Resources/plugins/PythonPlugins}.
 * <p>
 * XPPython3 only loads top-level {@code PI_*} entries, so the plugin's state is simply its location: the
 * {@code PythonPlugins} folder itself (enabled), the {@code disabled} subfolder, or the {@code samples} subfolder
 * XPPython3 ships. Moving the entry between these folders is all enable, disable and promote do.
 *
 * @see XPPython3#getScripts()
 */
@Slf4j
@Getter
public class PythonPlugin implements Inspectable, Uninstallable {

    public static final String FOLDER = "PythonPlugins";
    public static final String DISABLED_FOLDER = "disabled";
    public static final String SAMPLES_FOLDER = "samples";

    private static final String PREFIX = "PI_";
    private static final int MAX_LINES = 200;

    // XPPython3 plugins announce themselves by assigning these in XPluginStart()
    private static final Pattern NAME_PATTERN = Pattern.compile("self\\.Name\\s*=\\s*[\"']([^\"']+)[\"']");
    private static final Pattern DESC_PATTERN = Pattern.compile("self\\.Desc\\s*=\\s*[\"']([^\"']+)[\"']");
    private static final Pattern VERSION_PATTERN = Pattern.compile("__version__\\s*=\\s*[\"']([^\"']+)[\"']");
    // Many plugins carry no version attribute and put it in the name instead ("HelloWorld1 v1.0")
    private static final Pattern VERSION_IN_NAME_PATTERN = Pattern.compile("v(\\d+(?:\\.\\d+)+)");

    private final XPlane xPlane;
    private Path path;
    private final String name;
    private final String desc;
    private final String version;

    public PythonPlugin(XPlane xPlane, Path path) {
        this.xPlane = xPlane;
        this.path = path;
        String[] metadata = parseMetadata(path);
        this.name = metadata[0] != null ? metadata[0] : fallbackName(path);
        this.desc = metadata[1];
        this.version = metadata[2];
    }

    /** The PythonPlugins folder of the given X-Plane installation. */
    public static Path folder(XPlane xPlane) {
        return xPlane.getPaths().plugins().resolve(FOLDER);
    }

    public static boolean isPythonPluginName(String name) {
        return name.startsWith(PREFIX);
    }

    public boolean isEnabled() {
        return parentName().equals(FOLDER);
    }

    public boolean isDisabled() {
        return parentName().equals(DISABLED_FOLDER);
    }

    public boolean isSample() {
        return parentName().equals(SAMPLES_FOLDER);
    }

    /** Enables by moving the entry to the PythonPlugins folder (promoting a sample); disabling a sample does nothing. */
    public void setEnabled(boolean enabled) throws IOException {
        if (enabled) {
            if (!isEnabled()) moveTo(folder(xPlane));
        } else if (!isDisabled() && !isSample()) {
            moveTo(folder(xPlane).resolve(DISABLED_FOLDER));
        }
    }

    private String parentName() {
        return path.getParent().getFileName().toString();
    }

    private void moveTo(Path targetFolder) throws IOException {
        Files.createDirectories(targetFolder);
        Path target = targetFolder.resolve(path.getFileName());
        // a stale copy of the entry cannot be replaced in place (a non-empty folder) and should stay
        // recoverable, so send it to the Trash first
        if (Files.exists(target)) {
            moveToTrash(target);
        }
        Files.move(path, target, StandardCopyOption.REPLACE_EXISTING);
        // keep this object truthful for consumers (enabled state, reveal, uninstall)
        // until the reload replaces it with a fresh instance
        this.path = target;
    }

    /** Reads name, description and version from the plugin's main Python source, best-effort. */
    private static String[] parseMetadata(Path path) {
        Path source = Files.isRegularFile(path) ? path : findMainSource(path);
        if (source == null) return new String[3];
        try (Stream<String> lines = Files.lines(source)) {
            String text = lines.limit(MAX_LINES).reduce("", (acc, line) -> acc + line + "\n");
            String name = firstGroup(NAME_PATTERN, text);
            String version = firstGroup(VERSION_PATTERN, text);
            return new String[] {
                name,
                firstGroup(DESC_PATTERN, text),
                version != null ? version : (name == null ? null : firstGroup(VERSION_IN_NAME_PATTERN, name))
            };
        } catch (IOException e) {
            log.warn("Failed to read Python plugin {}", source, e);
            return new String[3];
        }
    }

    private static Path findMainSource(Path folder) {
        try (Stream<Path> entries = Files.list(folder)) {
            return entries.filter(Files::isRegularFile)
                .filter(p -> isPythonPluginName(p.getFileName().toString()))
                .filter(p -> p.getFileName().toString().endsWith(".py"))
                .sorted()
                .findFirst()
                .orElse(null);
        } catch (IOException e) {
            log.warn("Failed to list Python plugin folder {}", folder, e);
            return null;
        }
    }

    private static String fallbackName(Path path) {
        String fileName = path.getFileName().toString();
        return fileName.replaceAll("\\.py$", "").substring(PREFIX.length());
    }

    private static String firstGroup(Pattern pattern, String text) {
        Matcher matcher = pattern.matcher(text);
        return matcher.find() ? matcher.group(1) : null;
    }

    /** Moves a file or folder to the OS trash. Overridable so tests don't touch the real trash. */
    protected void moveToTrash(Path path) throws IOException {
        com.sun.jna.platform.FileUtils.getInstance().moveToTrash(path.toFile());
    }

    @Override
    public InspectionResult inspect() {
        return InspectionResult.empty();
    }

    @Override
    public void uninstall() throws IOException {
        moveToTrash(path);
    }

    /**
     * Installable type for Python plugins: archives holding a {@code PI_*.py} file or a {@code PI_*} folder
     * and no plugin binary. Installs into the PythonPlugins folder, which requires XPPython3.
     */
    @SuppressWarnings("unused")
    public static class PythonPluginInstallableType implements InstallableType {

        @Override
        public String description() {
            return "Python plugin for XPPython3";
        }

        @Override
        public boolean recognizes(Archive archive) {
            boolean hasPluginBinary = archive.getPaths().stream()
                    .anyMatch(path -> path.getFileName().toString().endsWith(".xpl"));
            // walk the ancestors rather than trusting directory entries, which some archives omit
            return !hasPluginBinary && archive.getPaths().stream().anyMatch(PythonPluginInstallableType::isGlobalPythonPluginEntry);
        }

        private static boolean isPythonPluginEntry(Path path) {
            for (Path entry = path; entry != null; entry = entry.getParent()) {
                if (isPythonPluginName(entry.getFileName().toString())) {
                    return true;
                }
            }
            return false;
        }

        /**
         * True for a {@code PI_} entry in the global plugin location. Aircraft- and scenery-local plugins
         * ({@code <folder>/plugins/PythonPlugins/PI_…}) belong to their aircraft or scenery, not to the global folder.
         */
        private static boolean isGlobalPythonPluginEntry(Path path) {
            if (!isPythonPluginEntry(path)) {
                return false;
            }
            for (Path ancestor = path.getParent(); ancestor != null; ancestor = ancestor.getParent()) {
                boolean pluginsFolder = ancestor.getFileName().toString().equalsIgnoreCase("plugins");
                boolean underResources = ancestor.getParent() != null
                        && ancestor.getParent().getFileName().toString().equalsIgnoreCase("Resources");
                if (pluginsFolder && !underResources) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public InspectionResult preconditions(XPlane xPlane, Archive archive) {
            return new AssertXPPython3Installed(xPlane).inspectable(archive).inspect();
        }

        @Override
        public void install(XPlane xPlane, Archive archive, ProgressListener progress) throws InstallationException {
            try {
                Path folder = PythonPlugin.folder(xPlane);
                Files.createDirectories(folder);
                archive.extract(folder, progress);
                xPlane.getPluginManager().reload();
            } catch (IOException e) {
                throw new InstallationException(e);
            }
        }
    }
}
