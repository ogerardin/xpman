package com.ogerardin.xplane.aircraft;

import com.ogerardin.xplane.Uninstallable;
import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.XPlaneObject;
import com.ogerardin.xplane.XPlaneVariant;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xplane.inspection.Inspectable;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.inspection.impl.AircraftSpecInspection;
import com.ogerardin.xplane.inspection.impl.UpdateAvailableInspection;
import com.ogerardin.xplane.install.InstallationException;
import com.ogerardin.xplane.plugins.PlatformTrimmer;
import com.ogerardin.xplane.skunkcrafts.SkunkcraftsUpdater;
import com.ogerardin.xplane.update.*;
import com.ogerardin.xplane.skunkcrafts.SkunkcraftsUpdateProvider;
import com.ogerardin.xplane.util.FileUtils;
import com.ogerardin.xplane.util.progress.ProgressListener;
import com.ogerardin.xplane.util.zip.Archive;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.io.FilenameUtils;
import org.apache.commons.text.WordUtils;

import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Stream;

/**
 * An X-Plane aircraft, identified by its {@code .acf} file.
 *
 * <p>Provides access to aircraft metadata extracted from the ACF file (name, studio,
 * category, description, callsign, etc.), associated liveries, thumbnail/icon images,
 * manuals, and links. Implements {@link Inspectable} to check spec compatibility and
 * available updates, {@link Uninstallable} to move the aircraft folder to trash, and
 * {@link Updatable} for provider-based updates.</p>
 *
 * <p>The concrete subclass may be refined at runtime via
 * {@link com.ogerardin.xplane.util.IntrospectionHelper} (e.g. ZiboMod738).</p>
 */
@Slf4j
@Getter
@EqualsAndHashCode(callSuper = false, onlyExplicitlyIncluded = true)
public class Aircraft extends XPlaneObject implements Inspectable, Uninstallable, Updatable {

    @EqualsAndHashCode.Include
    private final AcfFile acfFile;

    private final String name;

    @Getter(lazy = true)
    @ToString.Exclude
    private final List<Livery> liveries = loadLiveries();

    public Aircraft(XPlane xPlane, AcfFile acfFile) {
        this(xPlane, acfFile, null);
    }

    public Aircraft(XPlane xPlane, AcfFile acfFile, String name) {
        super(xPlane);
        this.acfFile = acfFile;
        this.name = name;
    }

    @Override
    public String toString() {
        return getName();
    }

    private String getProperty(String name) {
        return (acfFile != null) ? acfFile.getProperty(name) : null;
    }

    public String getStudio() {
        return getProperty("acf/_studio");
    }

    public String getName() {
        return (name != null) ? name : getAcfName();
    }

    public boolean isAcfNameEditable() {
        return true;
    }

    public String getAcfName() {
        String property = getProperty("acf/_name");
        if (property != null) {
            return property;
        }
        return getAcfFile().getFile().getFileName().toString().replace(".acf", "");
    }

    public String getDescription() {
        return getProperty("acf/_descrip");
    }

    public String getCallsign() {
        return getProperty("acf/_callsign");
    }

    public String getTailNumber() {
        return getProperty("acf/_tailnum");
    }

    public String getIcaoCode() {
        return getProperty("acf/_ICAO");
    }

    public String getAuthor() {
        return getProperty("acf/_author");
    }

    public String getManufacturer() {
        return getProperty("acf/_manufacturer");
    }

    public String getNotes() {
        return getProperty("acf/_notes");
    }

    public String getVersion() {
        return getProperty("acf/_version");
    }

    @Getter(lazy = true)
    private final Optional<UpdateProvider> updateProvider = loadUpdateProvider();

    /** Creates the cached provider; subclasses may supply a fallback when no protocol is assigned. */
    protected Optional<UpdateProvider> loadUpdateProvider() {
        Path folder = getAcfFile().getFile().getParent();
        return SkunkcraftsUpdateProvider.discover(() -> folder, this::getVersion, () -> true);
    }

    public boolean isExtraAircraft() {
        return getAcfFile().getFile().getParent().getFileName().toString().equals("Extra Aircraft");
    }

    /** One manager per aircraft file that can be switched to an alternate kept below the aircraft folder. */
    @Getter(lazy = true)
    private final List<AlternateFileManager> alternateFileManagers = Arrays.stream(AlternateFileType.values())
            .map(type -> new AlternateFileManager(type, getAcfDerivedFile(type.getSuffix())))
            .filter(manager -> Files.isRegularFile(manager.rootFile()))
            .toList();

    public Category getCategory() {
        return Arrays.stream(Category.values())
                .filter(category -> Objects.equals(getProperty(category.property), "1"))
                .findAny()
                .orElse(null);
    }

    @SneakyThrows
    private List<Livery> loadLiveries() {
        Path liveriesFolder = getLiveriesFolder();
        if (! Files.isDirectory(liveriesFolder)) {
            return Collections.emptyList();
        }
        try (var stream = Files.list(liveriesFolder)) {
            return stream
                    .filter(Files::isDirectory)
                    .map(path -> new Livery(this, acfFile.getFile().relativize(path)))
                    .toList();
        }
    }

    public Path getLiveriesFolder() {
        return getAcfFile().getFile().resolveSibling("liveries");
    }

    /** Aircraft category classification based on ACF file properties. */
    @AllArgsConstructor
    public enum Category {
        ULTRALIGHT("acf/_is_ultralight"),
        EXPERIMENTAL("acf/_is_experimental"),
        GENERAL_AVIATION("acf/_is_general_aviation"),
        AIRLINER("acf/_is_airliner"),
        MILITARY("acf/_is_military"),
        CARGO("acf/_is_cargo"),
        GLIDER("acf/_is_glider"),
        SEAPLANE("acf/_is_seaplane"),
        HELICOPTER("acf/_is_helicopter"),
        VTOL("acf/_is_vtol"),
        SCIENCE_FICTION("acf/_is_sci_fi");

        final String property;

        @Override
        public String toString() {
            return WordUtils.capitalizeFully(name().replace("_", " "));
        }
    }

    @SuppressWarnings("unused")
    public Path getThumb() {
        return getAcfDerivedFileIfExists("_icon11_thumb.png");
    }

    @SuppressWarnings("unused")
    public Path getIcon() {
        return getAcfDerivedFileIfExists("_icon11.png");
    }

    private Path getAcfDerivedFile(String suffix) {
        Path file = getAcfFile().getFile();
        String acfFilename = file.getFileName().toString();
        String derivedFilename = FilenameUtils.removeExtension(acfFilename) + suffix;
        return file.resolveSibling(derivedFilename);
    }

    private Path getAcfDerivedFileIfExists(String suffix) {
        Path file = getAcfDerivedFile(suffix);
        return Files.exists(file) ? file : null;
    }

    @SneakyThrows
    public Map<String, URL> getLinks() {
        return new HashMap<>();
    }

    @SuppressWarnings("unused")
    @Getter(lazy = true)
    private final Map<String, Path> manuals = computeManuals();

    @SneakyThrows
    private Map<String, Path> computeManuals() {
        Map<String, Path> foundManuals = new HashMap<>();
        try (Stream<Path> paths = Files.walk(getAcfFile().getFile().getParent())) {
            paths.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().toLowerCase().endsWith(".pdf"))
                    .forEach(p -> foundManuals.put(p.getFileName().toString(), p));
        }
        return foundManuals;
    }

    @Override
    public InspectionResult inspect() {
        return AircraftSpecInspection.INSTANCE.inspect(this)
                .append(UpdateAvailableInspection.INSTANCE.inspect(this));
    }

    /**
     * Returns true if this aircraft accepts the given mod archive (e.g. engine mod, livery pack).
     * Subclasses override this to declare compatibility with specific mod types.
     * 
     * @param archive the mod archive to check
     * @return true if this aircraft accepts the mod
     */
    public boolean acceptsMod(Archive archive) {
        return false;
    }

    /**
     * Installs a compatible mod into this aircraft. Aircraft that accept mods override this method
     * to extract only the files and paths appropriate for them. Implementations must write only
     * through the given archive's extraction methods so
     * {@link com.ogerardin.xplane.util.zip.DryRunArchive} can safely inspect overwrites.
     */
    public void installMod(Archive archive, ProgressListener progress) throws InstallationException {
        throw new InstallationException("This aircraft does not support automatic mod installation");
    }

    /**
     * The files that belong to this variant alone: the {@code .acf} file and its derived icon files.
     * Folder-level files shared with other variants of the same aircraft (objects, liveries) are excluded.
     */
    public List<Path> getVariantFiles() {
        return Stream.of(
                        getAcfFile().getFile(),
                        getAcfDerivedFileIfExists("_icon11.png"),
                        getAcfDerivedFileIfExists("_icon11_thumb.png"))
                .filter(Objects::nonNull)
                .toList();
    }

    /**
     * Returns true if the aircraft folder is managed by Skunkcrafts (has a skunkcrafts_updater.cfg).
     */
    public boolean isSkunkcraftsManaged() {
        return SkunkcraftsUpdater.findConfig(getAcfFile().getFile().getParent()) != null;
    }

    /**
     * Returns the platform-specific binary files in the aircraft folder that are NOT applicable for the given X-Plane variant.
     * Non-applicable files are those whose platform is different from the variant's platform.
     * Includes .xpl files, .dylib (macOS), .dll (Windows), and .so (Linux) files.
     */
    public List<Path> getNonApplicablePlatformBinaries(XPlaneVariant variant) {
        return PlatformTrimmer.nonApplicablePlatformBinaries(getAcfFile().getFile().getParent(), variant);
    }

    /**
     * Trims the aircraft's plugin binaries by removing all .xpl files that are not applicable
     * for the given X-Plane variant. Files are moved to trash.
     * For Skunkcrafts-managed aircraft, the removed files are first added to
     * {@code skunkcrafts_updater_ignore.txt} so the updater does not restore them.
     *
     * @param variant the target X-Plane variant
     * @return the list of files that were removed
     */
    @SneakyThrows
    public List<Path> trimPluginBinaries(XPlaneVariant variant) {
        return PlatformTrimmer.trim(
                getAcfFile().getFile().getParent(),
                variant,
                isSkunkcraftsManaged() ? getAcfFile().getFile().getParent() : null);
    }

    /**
     * Uninstall this variant only, by moving {@link #getVariantFiles()} to the trash;
     * the aircraft folder and files shared with other variants are preserved.
     */
    public void uninstallVariant() throws IOException {
        for (Path file : getVariantFiles()) {
            com.sun.jna.platform.FileUtils.getInstance().moveToTrash(file.toFile());
        }
    }

    @Override
    public void uninstall() throws IOException {
        Path folder = acfFile.getFile().getParent();
        // move the folder containing the .acf file to the trash
        com.sun.jna.platform.FileUtils.getInstance().moveToTrash(folder.toFile());
    }
}
