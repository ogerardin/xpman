package com.ogerardin.xplane.install.inspections;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.XPlaneVariant;
import com.ogerardin.xplane.inspection.Inspection;
import com.ogerardin.xplane.inspection.InspectionMessage;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.inspection.Severity;
import com.ogerardin.xplane.plugins.custom.python.XPPython3;
import com.ogerardin.xplane.util.platform.Platform;
import com.ogerardin.xplane.util.platform.Platforms;
import com.ogerardin.xplane.util.zip.Archive;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

/**
 * Checks that XPPython3 is installed, enabled and loadable before allowing Python plugins to be installed.
 * <p>
 * Loadable means the plugin folder holds a binary built for the operating system of the X-Plane being
 * installed into, which is read from the installation itself rather than from the machine running XPman.
 */
@Slf4j
@RequiredArgsConstructor
public class AssertXPPython3Installed implements Inspection<Archive> {

    private static final String BINARY = XPPython3.FOLDER_NAME + ".xpl";

    private final XPlane xPlane;

    @Override
    public InspectionResult inspect(@NonNull Archive archive) {
        if (xPlane == null) {
            return InspectionResult.empty();
        }

        // A full plugin load reads every .xpl and phones home, and inspections run on the FX thread:
        // look for a binary X-Plane can load instead. Only the active plugins folder counts.
        XPlaneVariant variant = xPlane.getVariant();
        Platform target = variant == null ? Platforms.UNKNOWN : variant.getPlatform();
        Path pluginFolder = xPlane.getPaths().plugins().resolve(XPPython3.FOLDER_NAME);

        if (!hasLoadableBinary(pluginFolder, target)) {
            return InspectionResult.of(InspectionMessage.builder()
                    .severity(Severity.ERROR)
                    .object(XPPython3.FOLDER_NAME)
                    .message("XPPython3 plugin is required but not installed, disabled or built for another operating system")
                    .details("Python plugins require the XPPython3 plugin to be installed and enabled first. "
                            + "Please install or enable the XPPython3 build for this X-Plane's operating system "
                            + "before installing Python plugins.")
                    .abort(true)
                    .build());
        }

        return InspectionResult.empty();
    }

    /** True if the plugin folder holds {@code XPPython3.xpl} at its root or in a direct subfolder the platform can load. */
    private static boolean hasLoadableBinary(Path pluginFolder, Platform target) {
        if (!Files.isDirectory(pluginFolder)) {
            return false;
        }
        try (Stream<Path> children = Files.list(pluginFolder)) {
            return Stream.concat(
                            Stream.of(pluginFolder.resolve(BINARY)),
                            children.filter(Files::isDirectory).map(child -> child.resolve(BINARY)))
                    .filter(Files::exists)
                    .anyMatch(target::isMatchingPluginPath);
        } catch (IOException e) {
            log.warn("Failed to look for an XPPython3 binary in {}", pluginFolder, e);
            return false;
        }
    }
}
