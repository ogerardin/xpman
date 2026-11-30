package com.ogerardin.xplane.aircraft.custom;

import com.ogerardin.xplane.install.InstallationException;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/** Shared Carda engine archive handling for compatible A330 aircraft. */
final class CardaEngineModInstaller {

    private static final Path ARCHIVE_ENGINE_ROOT = Path.of("JAR330 Base Folder", "objects");

    private CardaEngineModInstaller() {}

    static boolean recognizes(Archive archive) {
        return engineMod(archive).isPresent();
    }

    static void install(Archive archive, Path aircraftFolder, ProgressListener progress)
            throws InstallationException {
        CalibraA330.CardaEngineMod mod = engineMod(archive)
                .orElseThrow(() -> new InstallationException("Archive must contain exactly one Carda engine mod"));
        Path archiveFolder = ARCHIVE_ENGINE_ROOT.resolve(mod.folderName);
        Path targetFolder = aircraftFolder.resolve("objects").resolve(mod.folderName);

        try {
            archive.extract(targetFolder, archiveFolder, progress);
        } catch (IOException e) {
            throw new InstallationException(e);
        }
    }

    private static Optional<CalibraA330.CardaEngineMod> engineMod(Archive archive) {
        List<CalibraA330.CardaEngineMod> matches = Arrays.stream(CalibraA330.CardaEngineMod.values())
                .filter(mod -> {
                    Path engineFolder = ARCHIVE_ENGINE_ROOT.resolve(mod.folderName);
                    return archive.getPaths().stream()
                            .anyMatch(path -> path.startsWith(engineFolder)
                                    && path.getNameCount() > engineFolder.getNameCount());
                })
                .toList();
        return matches.size() == 1 ? Optional.of(matches.getFirst()) : Optional.empty();
    }
}
