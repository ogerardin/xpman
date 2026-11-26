package com.ogerardin.xplane.aircraft;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.install.InstallTarget;
import com.ogerardin.xplane.manager.Manager;
import com.ogerardin.xplane.manager.ManagerEvent;
import com.ogerardin.xplane.util.AsyncHelper;
import com.ogerardin.xplane.util.FileUtils;
import com.ogerardin.xplane.util.IntrospectionHelper;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;
import lombok.Getter;
import lombok.NonNull;
import lombok.SneakyThrows;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;

import static com.ogerardin.xplane.manager.ManagerEvent.Type.LOADED;
import static com.ogerardin.xplane.manager.ManagerEvent.Type.LOADING;

/**
 * Manager for the collection of {@link Aircraft} present in an X-Plane installation.
 *
 * <p>Extends {@link Manager} with lazy synchronous loading on first access and asynchronous
 * reload via {@link #reload()}. Fires {@link ManagerEvent}s of type {@code LOADING} and
 * {@code LOADED} around each scan. Implements {@link InstallTarget} so that archive-based
 * installation extracts into the Aircraft folder.</p>
 *
 * <p>Uses {@link com.ogerardin.xplane.util.IntrospectionHelper} to pick the best
 * {@link Aircraft} subclass for each discovered {@code .acf} file. AI variant files
 * ({@code *_AI.acf}) are filtered out.</p>
 */
@Slf4j
@ToString
public class AircraftManager extends Manager<Aircraft> implements InstallTarget {

    @NonNull
    @Getter
    private final Path aircraftFolder;

    public AircraftManager(@NonNull XPlane xPlane) {
        super(xPlane);
        this.aircraftFolder = xPlane.getPaths().aircraft();
    }

    /**
     * Returns an unmodifiable list of all Aircrafts available in the X-Plane folder.
     * If the list has not already been loaded, this method will trigger a synchronous load.
     */
    public List<Aircraft> getAircrafts() {
        if (items == null) {
            loadAircrafts();
        }
        return Collections.unmodifiableList(items);
    }

    /**
     * Trigger an asynchronous reload of the aircraft list.
     */
    @Override
    public void reload() {
        AsyncHelper.runAsync(this::loadAircrafts);
    }

    @SneakyThrows
//    @Synchronized
    private void loadAircrafts() {
        Instant t0 = Instant.now();

        log.info("Loading aircraft...");
        fireEvent(ManagerEvent.<Aircraft>builder().source(this).type(LOADING).build());

        // find all .acf files under the Aircraft folder. These are aircraft variants.
        Predicate<Path> isAcfPredicate = f -> f.getFileName().toString().endsWith(".acf");
        List<Path> acfFiles = FileUtils.findFiles(aircraftFolder, isAcfPredicate);
        // *_AI.acf are AI aircraft (non-flyable)
        acfFiles = acfFiles.stream()
                .filter(f -> !f.getFileName().toString().matches(".*_AI\\.acf$"))
                .toList();

        log.debug("Found {} acf files", acfFiles.size());

        // build Aircraft object for each applicable file
        items = acfFiles.parallelStream()
                .map(AcfFile::new)
                .map(this::getAircraft)
                .toList();

        // Discover before LOADED so card rendering only reads cached provider results.
        items.parallelStream().forEach(a -> a.getUpdateProvider().ifPresent(
                com.ogerardin.xplane.update.UpdateProvider::checkForUpdates));

        Instant t1 = Instant.now();
        long duration = Duration.between(t0, t1).toMillis();

        log.info("Loaded {} aircraft in {} ms", items.size(), duration);
        fireEvent(ManagerEvent.<Aircraft>builder().type(LOADED).source(this).items(items).build());
    }

    @SneakyThrows
    private Aircraft getAircraft(AcfFile acfFile) {
        return IntrospectionHelper.getBestSubclassInstance(Aircraft.class, xPlane, acfFile);
    }

    @SneakyThrows
    public void uninstallAircraft(Aircraft aircraft) {
        aircraft.uninstall();
        reload();
    }

    /** Uninstall a single variant ({@code .acf} and related files), preserving the folder and files shared with other variants. */
    @SneakyThrows
    public void uninstallAircraftVariant(Aircraft aircraft) {
        aircraft.uninstallVariant();
        reload();
    }

    @Override
    public void unpack(Archive archive, ProgressListener progressListener) throws IOException {
        // Detect sim-layout-mirroring archives: if all .acf files sit under an "Aircraft/" element,
        // extract only the subtree from that element onward (preserves publisher's directory structure).
        Path aircraftSubpath = findAircraftSubpath(archive);
        
        if (aircraftSubpath != null) {
            archive.extract(getAircraftFolder(), aircraftSubpath, progressListener);
        } else {
            // Normal archive: extract everything under Aircraft/, skipping root-level files
            archive.extract(getAircraftFolder(), p -> p.getNameCount() > 1, progressListener);
        }
    }

    /**
     * Returns the path prefix up to and including the outermost "Aircraft" folder element if all
     * .acf files share it (indicating a sim-layout-mirroring archive), or null otherwise.
     */
    private Path findAircraftSubpath(Archive archive) {
        List<Path> acfPaths = archive.getPaths().stream()
                .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".acf"))
                .toList();
        
        if (acfPaths.isEmpty()) {
            return null;
        }
        
        // Find the outermost "Aircraft" element in the first .acf path
        Path samplePath = acfPaths.get(0);
        for (int i = 0; i < samplePath.getNameCount() - 1; i++) {
            if (samplePath.getName(i).toString().equalsIgnoreCase("Aircraft")) {
                Path prefix = samplePath.subpath(0, i + 1);
                
                // Verify all .acf paths share this exact prefix
                boolean allShare = acfPaths.stream()
                        .allMatch(p -> p.getNameCount() >= prefix.getNameCount() &&
                                       p.subpath(0, prefix.getNameCount()).equals(prefix));
                
                if (allShare) {
                    return prefix;
                }
            }
        }
        
        return null;
    }

    @SneakyThrows
    public void uninstallLivery(Livery livery) {
        Path folder = livery.getAircraft().getLiveriesFolder().resolve(livery.getFolder());
        com.sun.jna.platform.FileUtils.getInstance().moveToTrash(folder.toFile());
        reload();
    }

    public List<Aircraft> getAircraftByFolder(Path folder) {
        return getAircrafts().stream()
                .filter(a -> a.getAcfFile().getFile().getParent().equals(folder))
                .toList();
    }

    /**
     * Returns the list of all distinct studios from all available aircraft
     */
    public List<String> getStudios() {
        return getAircrafts().stream().map(Aircraft::getStudio).distinct().toList();
    }

    /**
     * Returns the list of aircraft that accept the given mod archive.
     * 
     * @param archive the mod archive to check
     * @return list of compatible aircraft
     */
    public List<Aircraft> getAircraftCompatibleWith(Archive archive) {
        return getAircrafts().stream()
            .filter(a -> a.acceptsMod(archive))
            .toList();
    }
}
