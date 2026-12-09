package com.ogerardin.xplane.install.inspections;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.XPlaneMajorVersion;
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

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Checks an XPPython3 archive against the X-Plane it is about to be installed into.
 * <p>
 * Each XPPython3 download is built for one operating system, so an archive whose binary is made for
 * another OS than the X-Plane's own is refused. The flavor of the X-Plane is read from its files,
 * never from the machine running XPman.
 * <p>
 * The archive's {@code version.txt} then tells the X-Plane 11 line (v3) from the X-Plane 12 one (v4):
 * a v3 archive on X-Plane 12 is refused, a v4 archive anywhere else only warned about.
 * An archive or X-Plane version that cannot be read skips the check.
 */
@RequiredArgsConstructor
public class AssertXPPython3Compatible implements Inspection<Archive> {

    private static final Pattern MAJOR_PATTERN = Pattern.compile("^(\\d+)");

    /** The distribution archive of each flavor, as named on the download page. */
    private static final Map<Platform, String> ARCHIVE_NAMES = Map.of(
            Platforms.MAC, "xp3-darwin.zip",
            Platforms.WINDOWS, "xp3-win32.zip",
            Platforms.LINUX, "xp3-linux.zip");

    private static final List<Platform> KNOWN_PLATFORMS = List.of(Platforms.MAC, Platforms.WINDOWS, Platforms.LINUX);

    private final XPlane xPlane;

    @Override
    public InspectionResult inspect(@NonNull Archive archive) {
        if (xPlane == null) {
            return InspectionResult.empty();
        }
        InspectionResult flavor = checkFlavor(archive);
        // a build for another operating system is unusable whatever its version
        return flavor.isNotAbort() ? flavor.append(checkVersion(archive)) : flavor;
    }

    /** Refuses an archive whose plugin binary is built for another operating system than the X-Plane. */
    private InspectionResult checkFlavor(Archive archive) {
        List<Path> binaries = archive.getPaths().stream()
                .filter(path -> path.getFileName().toString().endsWith(".xpl"))
                .toList();
        Platform target = targetPlatform();
        // a binary with no platform marker, or an unrecognized X-Plane, is accepted
        if (binaries.isEmpty() || binaries.stream().anyMatch(target::isMatchingPluginPath)) {
            return InspectionResult.empty();
        }
        String builtFor = KNOWN_PLATFORMS.stream()
                .filter(platform -> binaries.stream().anyMatch(binary -> mentions(binary, platform)))
                .map(Platform::displayName)
                .findFirst()
                .orElse("another operating system");
        String archiveName = describe(archive);
        return InspectionResult.of(InspectionMessage.builder()
                .severity(Severity.ERROR)
                .object(archiveName)
                .message(archiveName + " is built for " + builtFor + " and cannot be used with this X-Plane ("
                        + target.displayName() + "). Download " + ARCHIVE_NAMES.get(target) + " instead.")
                .details("Each XPPython3 download is specific to one operating system.")
                .abort(true)
                .build());
    }

    private InspectionResult checkVersion(Archive archive) {
        // House philosophy: a missing probe skips the check rather than blocking the installation
        if (xPlane.getVersion() == null) {
            return InspectionResult.empty();
        }
        String version = XPPython3.archiveVersion(archive);
        int major = majorOf(version);
        if (major < 0) {
            return InspectionResult.empty();
        }
        String object = describe(archive);
        String details = "The installed X-Plane is " + xPlane.getVersion() + ".";
        XPlaneMajorVersion xPlaneMajor = xPlane.getMajorVersion();

        if (major <= 3 && xPlaneMajor == XPlaneMajorVersion.XP12) {
            return InspectionResult.of(InspectionMessage.builder()
                    .severity(Severity.ERROR)
                    .object(object)
                    .message(object + " is for X-Plane 11 and cannot be installed on X-Plane 12. "
                            + "Install XPPython3 v4 instead.")
                    .details(details)
                    .abort(true)
                    .build());
        }
        if (major >= 4 && xPlaneMajor != XPlaneMajorVersion.XP12) {
            return InspectionResult.of(InspectionMessage.builder()
                    .severity(Severity.WARN)
                    .object(object)
                    .message(object + " requires X-Plane 12 and will probably not work on this X-Plane. "
                            + "For X-Plane 11, install XPPython3 v3.1.5 instead.")
                    .details(details)
                    .build());
        }
        return InspectionResult.empty();
    }

    /** The flavor of the X-Plane being installed into, as reported by the installation itself. */
    private Platform targetPlatform() {
        XPlaneVariant variant = xPlane.getVariant();
        return variant == null ? Platforms.UNKNOWN : variant.getPlatform();
    }

    /** Same test as {@link Platform#isMatchingPluginPath}, against one specific platform. */
    private static boolean mentions(Path path, Platform platform) {
        return path.toString().toLowerCase().contains(platform.pluginPathIdentifier());
    }

    private static String describe(Archive archive) {
        String version = XPPython3.archiveVersion(archive);
        return version == null ? XPPython3.FOLDER_NAME : XPPython3.FOLDER_NAME + " v" + version;
    }

    private static int majorOf(String version) {
        if (version == null) {
            return -1;
        }
        Matcher matcher = MAJOR_PATTERN.matcher(version);
        return matcher.find() ? Integer.parseInt(matcher.group(1)) : -1;
    }
}
