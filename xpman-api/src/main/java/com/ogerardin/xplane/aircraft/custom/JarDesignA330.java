package com.ogerardin.xplane.aircraft.custom;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.XPlaneMajorVersion;
import com.ogerardin.xplane.XPlaneVariant;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.inspection.Inspection;
import com.ogerardin.xplane.inspection.InspectionMessage;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.inspection.Severity;
import com.ogerardin.xplane.install.InstallTarget;
import com.ogerardin.xplane.install.InstallationException;
import com.ogerardin.xplane.install.inspections.AssertHasSingleRootFolder;
import com.ogerardin.xplane.install.inspections.SkunkcraftsUpdatableInspection;
import com.ogerardin.xplane.install.inspections.WouldOverwriteInspection;
import com.ogerardin.xplane.install.inspections.XPlaneVersionAtLeastInspection;
import com.ogerardin.xplane.install.types.AircraftInstallableType;
import com.ogerardin.xplane.util.IntrospectionHelper;
import com.ogerardin.xplane.util.Versions;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Optional;

/**
 * Specialized {@link Aircraft} for the JARDesign A330-300.
 *
 * <p>Recognition uses the actual ACF name {@code A330} and {@code acf/_author} or
 * {@code acf/_studio} containing {@code JARDESIGN (C)} (case-insensitive).
 * Accepts Carda engine mods (PW4000, GE CF6) designed for the JAR330 airframe.</p>
 */
@SuppressWarnings({"unused", "java:S2160"})
public class JarDesignA330 extends Aircraft {

    public JarDesignA330(XPlane xPlane, AcfFile acfFile) throws InstantiationException {
        super(xPlane, acfFile, "JARDesign A330-300");
        IntrospectionHelper.require(getAcfName().equalsIgnoreCase("A330")
                && (containsJarDesign(getStudio()) || containsJarDesign(getAuthor())));
    }

    private static boolean containsJarDesign(String value) {
        return value != null && value.toUpperCase(Locale.ROOT).contains("JARDESIGN");
    }

    @Override
    public boolean acceptsMod(Archive archive) {
        return CardaEngineModInstaller.recognizes(archive);
    }

    @Override
    public void installMod(Archive archive, ProgressListener progress) throws InstallationException {
        CardaEngineModInstaller.install(archive, getAcfFile().getFile().getParent(), progress);
    }

    /** Installable type for the XP11 and XP12 JARDesign distribution archives. */
    @SuppressWarnings("unused")
    public static class JarDesignA330InstallableType extends AircraftInstallableType {

        private enum PackageLayout {
            XP11("JD330XP1150", "X-Plane 11", XPlaneMajorVersion.XP11),
            XP12("JD330XP1200", "X-Plane 12", XPlaneMajorVersion.XP12);

            final String aircraftFolder;
            final String simulator;
            final XPlaneMajorVersion majorVersion;

            PackageLayout(String aircraftFolder, String simulator, XPlaneMajorVersion majorVersion) {
                this.aircraftFolder = aircraftFolder;
                this.simulator = simulator;
                this.majorVersion = majorVersion;
            }

            Path archiveSubpath() {
                return Path.of("OpenAndReadMe", aircraftFolder);
            }
        }

        @Override
        public String description() {
            return "JARDesign A330";
        }

        @Override
        public String description(Archive archive) {
            return packageLayout(archive)
                    .map(layout -> description() + " for " + layout.simulator)
                    .orElseGet(this::description);
        }

        @Override
        public boolean recognizes(Archive archive) {
            return super.recognizes(archive) && packageLayout(archive).isPresent();
        }

        @Override
        public InspectionResult preconditions(XPlane xPlane, Archive archive) {
            Optional<PackageLayout> layout = packageLayout(archive);
            if (layout.isEmpty()) {
                return InspectionResult.of(InspectionMessage.error(
                        "JARDesign A330 package structure could not be identified.", true));
            }

            var installTarget = xPlane == null ? null : installTarget(xPlane, layout.get());
            InspectionResult result = AssertHasSingleRootFolder.INSTANCE
                    .and(SkunkcraftsUpdatableInspection.INSTANCE)
                    .and(installTarget == null ? Inspection.empty() : new WouldOverwriteInspection(installTarget))
                    .inspectable(archive)
                    .inspect();

            if (!result.isNotAbort() || xPlane == null) {
                return result;
            }
            result = result.append(packageMajorCompatibility(xPlane, layout.get()));
            if (!result.isNotAbort()) {
                return result;
            }
            return result.append(versionCompatibility(xPlane, layout.get(), archive))
                    .append(pathCompatibility(xPlane, layout.get()))
                    .append(platformCompatibility(xPlane, layout.get(), archive));
        }

        @Override
        public void install(XPlane xPlane, Archive archive, ProgressListener progress)
                throws InstallationException {
            PackageLayout layout = packageLayout(archive)
                    .orElseThrow(() -> new InstallationException(
                            "JARDesign A330 package structure could not be identified."));
            if (xPlane == null) {
                throw new InstallationException("An X-Plane installation is required.");
            }
            try {
                installTarget(xPlane, layout).install(archive, progress);
            } catch (IOException e) {
                throw new InstallationException(e);
            }
        }

        @Override
        public Optional<PostInstallNotice> postInstallNotice(Archive archive) {
            return packageLayout(archive).map(layout -> new PostInstallNotice(
                    "After installation, start X-Plane, load the JARDesign A330, and activate it with "
                            + "your purchased serial. "
                            + "Reload the aircraft after activation. \n" +
                            "Install the standard "
                            + "Ground Handling plugin separately; it works with JARDesign 330 without registration (for free). ",
                    "Download standard Ground Handling plugin for " + layout.simulator,
                    "https://main.jardesign.org/GHD.html"));
        }

        private static Optional<PackageLayout> packageLayout(Archive archive) {
            return java.util.Arrays.stream(PackageLayout.values())
                    .filter(layout -> {
                        Path acfPath = layout.archiveSubpath().resolve("a330.acf");
                        if (!archive.getPaths().contains(acfPath)) {
                            return false;
                        }
                        try {
                            String acf = archive.getAsText(acfPath).toUpperCase(Locale.ROOT);
                            return acf.contains("P ACF/_NAME A330")
                                    && acf.contains("P ACF/_STUDIO JARDESIGN (C)")
                                    && acf.contains("P ACF/_AUTHOR JARDESIGN (C)");
                        } catch (IOException _) {
                            return false;
                        }
                    })
                    .findFirst();
        }

        private static InstallTarget installTarget(XPlane xPlane, PackageLayout layout) {
            Path targetFolder = xPlane.getPaths().aircraft().resolve(layout.aircraftFolder);
            Path sourceSubpath = layout.archiveSubpath();
            return new InstallTarget() {
                @Override
                public void unpack(Archive archive, ProgressListener progress) throws IOException {
                    archive.extract(targetFolder, sourceSubpath, progress);
                }

                @Override
                public void reload() {
                    xPlane.getAircraftManager().reload();
                }
            };
        }

        private static InspectionResult versionCompatibility(
                XPlane xPlane, PackageLayout layout, Archive archive) {
            String version = xPlane.getVersion();
            if (version == null) {
                return InspectionResult.empty();
            }
            if (layout == PackageLayout.XP12) {
                return new XPlaneVersionAtLeastInspection(xPlane, "12.00").inspect(archive);
            }
            if (Versions.compare(version, "11.41") < 0 || Versions.compare(version, "11.53") > 0) {
                return InspectionResult.of(InspectionMessage.warn(
                        "JARDesign A330 v4.4 is documented for X-Plane 11.41–11.53; "
                                + "the installed simulator is " + version + "."));
            }
            return InspectionResult.empty();
        }

        private static InspectionResult packageMajorCompatibility(XPlane xPlane, PackageLayout layout) {
            if (xPlane.getVersion() == null || xPlane.getMajorVersion() == layout.majorVersion) {
                return InspectionResult.empty();
            }
            if (layout == PackageLayout.XP12 && xPlane.getMajorVersion() == XPlaneMajorVersion.XP11) {
                return InspectionResult.of(InspectionMessage.error(
                        "JARDesign XP12 package requires X-Plane 12.", true));
            }
            return InspectionResult.empty();
        }

        private static InspectionResult pathCompatibility(XPlane xPlane, PackageLayout layout) {
            Path targetFolder = xPlane.getPaths().aircraft().resolve(layout.aircraftFolder);
            boolean nonAscii = targetFolder.toString().codePoints().anyMatch(character -> character > 127);
            return nonAscii
                    ? InspectionResult.of(InspectionMessage.builder()
                            .severity(Severity.WARN)
                            .message("JARDesign requires an aircraft installation path without non-ASCII characters.")
                            .details(targetFolder.toString())
                            .build())
                    : InspectionResult.empty();
        }

        private static InspectionResult platformCompatibility(XPlane xPlane, PackageLayout layout, Archive archive) {
            Path linuxPlugin = layout.archiveSubpath().resolve("plugins/330/lin.xpl");
            return xPlane.getVariant() == XPlaneVariant.LINUX && !archive.getPaths().contains(linuxPlugin)
                    ? InspectionResult.of(InspectionMessage.warn(
                            "JARDesign A330 does not include its main plugin for Linux; "
                                    + "activation and aircraft functions may be unavailable."))
                    : InspectionResult.empty();
        }
    }
}
