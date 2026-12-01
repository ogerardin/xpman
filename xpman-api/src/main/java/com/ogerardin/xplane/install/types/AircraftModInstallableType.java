package com.ogerardin.xplane.install.types;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.inspection.InspectionMessage;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.inspection.Severity;
import com.ogerardin.xplane.install.InstallableType;
import com.ogerardin.xplane.install.InstallationException;
import com.ogerardin.xplane.install.inspections.SkunkcraftsUpdatableInspection;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

/**
 * Installable type for aircraft mods (engine mods, livery packs, etc.).
 *
 * <p>Recognizes archives that contain content meant to be merged into an existing aircraft's
 * folder, but which are not standalone aircraft themselves (no .acf file). Delegates compatibility
 * checking to the aircraft via {@link Aircraft#acceptsMod(Archive)}.</p>
 *
 * <p>When multiple compatible aircraft exist, the user is prompted to choose a target during
 * installation.</p>
 */
@Slf4j
public class AircraftModInstallableType implements InstallableType {

    @Override
    public String description() {
        return "aircraft mod (engine mod, livery pack, …)";
    }

    @Override
    public boolean recognizes(Archive archive) {
        // Reject if archive contains .acf files (those are aircraft, not mods)
        boolean hasAcf = archive.getPaths().stream()
                .anyMatch(path -> path.getFileName().toString().toLowerCase().endsWith(".acf"));
        if (hasAcf) {
            return false;
        }

        boolean hasPluginOutsideAircraftPluginsFolder = archive.getPaths().stream()
                .filter(path -> path.getFileName().toString().endsWith(".xpl"))
                .anyMatch(path -> !AircraftInstallableType.isAircraftLocalPlugin(path));
        if (hasPluginOutsideAircraftPluginsFolder) {
            return false;
        }

        // Accept if archive contains objects/ or liveries/ directories
        return archive.getPaths().stream().anyMatch(path -> {
            String pathStr = path.toString().toLowerCase();
            return pathStr.contains("/objects/") || pathStr.contains("/liveries/");
        });
    }

    @Override
    public InspectionResult preconditions(XPlane xPlane, Archive archive) {
        // Aircraft mods can legitimately contain multiple top-level folders.
        InspectionResult baseResult = SkunkcraftsUpdatableInspection.INSTANCE.inspect(archive);

        if (!baseResult.isNotAbort()) {
            return baseResult;
        }

        if (xPlane == null) {
            return baseResult;
        }

        // Check for compatible aircraft
        List<Aircraft> compatible = xPlane.getAircraftManager().getAircraftCompatibleWith(archive);

        if (compatible.isEmpty()) {
            return baseResult.append(InspectionResult.of(InspectionMessage.error(
                    "No compatible aircraft found for this mod.")));
        } else if (compatible.size() == 1) {
            return baseResult.append(InspectionResult.of(InspectionMessage.info(
                    "Compatible aircraft: " + compatible.get(0).getName())));
        } else {
            return baseResult.append(InspectionResult.of(InspectionMessage.info(
                    "Compatible with " + compatible.size() + " aircraft. You will be asked to choose a target.")));
        }
    }

    @Override
    public void install(XPlane xPlane, Archive archive, ProgressListener progress) throws InstallationException {
        throw new IllegalStateException("AircraftModInstallableType requires a target aircraft for installation");
    }

    @Override
    public void install(XPlane xPlane, Archive archive, Aircraft target, ProgressListener progress) throws InstallationException {
        if (target == null) {
            throw new IllegalStateException("AircraftModInstallableType requires a target aircraft for installation");
        }
        if (!target.acceptsMod(archive)) {
            throw new InstallationException("Selected aircraft does not accept this mod");
        }

        target.installMod(archive, progress);
        xPlane.getAircraftManager().reload();
    }
}
