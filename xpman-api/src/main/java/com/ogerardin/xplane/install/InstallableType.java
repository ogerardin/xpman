package com.ogerardin.xplane.install;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;

import java.util.Optional;

/**
 * Represents a type of content that can be installed into X-Plane.
 * Each implementation knows how to recognize itself in an archive,
 * check preconditions, and perform installation.
 */
public interface InstallableType {

    String description();

    /**
     * A description tailored to the specific archive, used when reporting "Archive type identified as:".
     * Defaults to {@link #description()}; override when the archive's contents carry extra flavor.
     */
    default String description(Archive archive) {
        return description();
    }

    /** Optional user guidance to show after this archive has been installed. */
    default Optional<PostInstallNotice> postInstallNotice(Archive archive) {
        return Optional.empty();
    }

    record PostInstallNotice(String message, String actionLabel, String actionUrl) {}

    /**
     * Check if the given archive contains content matching this type.
     * 
     * @param archive the archive to check
     * @return true if this archive matches this installable type
     */
    boolean recognizes(Archive archive);
    
    /**
     * Check preconditions for installation.
     * 
     * @param xPlane the X-Plane installation context
     * @param archive the archive to be installed
     * @return inspection result with any errors or warnings
     */
    InspectionResult preconditions(XPlane xPlane, Archive archive);
    
    /**
     * Install the archive contents into X-Plane.
     * 
     * @param xPlane the X-Plane installation context
     * @param archive the archive to install
     * @param progress progress listener for reporting installation progress
     * @throws InstallationException if installation fails
     */
    void install(XPlane xPlane, Archive archive, ProgressListener progress) throws InstallationException;

    /**
     * Install the archive contents into X-Plane with a specific target (e.g. aircraft for mods).
     * 
     * @param xPlane the X-Plane installation context
     * @param archive the archive to install
     * @param target the specific target (e.g. aircraft) to install into, or null if not applicable
     * @param progress progress listener for reporting installation progress
     * @throws InstallationException if installation fails
     */
    default void install(XPlane xPlane, Archive archive, Aircraft target, ProgressListener progress) 
            throws InstallationException {
        install(xPlane, archive, progress);
    }
}
