package com.ogerardin.xplane.install;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.util.progress.ProgressListener;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.Setter;

import java.util.Optional;

/**
 * An installer that is able to process any type of X-Plane installation archive
 * defined by {@link InstallableType} implementations.
 */
@RequiredArgsConstructor
public class GenericInstaller {

    @NonNull
    private final XPlane xPlane;

    @NonNull
    private final ArchiveInstallSource installSource;

    @Setter
    @Getter
    private Aircraft target;

    public InspectionResult inspect() {
        return installSource.inspect();
    }

    public Optional<InstallableType.PostInstallNotice> getPostInstallNotice() {
        return installSource.getInstallableType()
                .flatMap(type -> type.postInstallNotice(installSource));
    }

    @SuppressWarnings("java:S1130") // ArchiveInstallSource uses Lombok @SneakyThrows for its installable-specific checked exception.
    public void install(ProgressListener progressListener) throws InstallationException {
        // assumes that inspect() has been called and returned no error
        InstallableType type = installSource.getInstallableType()
            .orElseThrow(() -> new IllegalStateException("No installable type identified"));
        type.install(xPlane, installSource, target, progressListener);
    }

}
