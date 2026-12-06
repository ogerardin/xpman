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
import java.io.InputStream;
import java.net.URL;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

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

    /** Alternate configurations nested below this aircraft folder: ACF files, or zip archives holding a single ACF. */
    @SneakyThrows
    public List<Path> getAlternateAcfFiles() {
        Path aircraftFolder = getAcfFile().getFile().getParent();
        return FileUtils.findFiles(aircraftFolder,
                        file -> !file.getParent().equals(aircraftFolder) && isAlternateAcf(file))
                .stream()
                .sorted()
                .toList();
    }

    private static boolean isAlternateAcf(Path file) {
        String name = file.getFileName().toString();
        return name.endsWith(".zip") ? zippedAcfEntry(file) != null : isAlternateAcfName(name);
    }

    private static boolean isAlternateAcfName(String name) {
        return name.endsWith(".acf") && !name.matches(".*_AI\\.acf$");
    }

    /** The ACF of a zip archive, or null when the archive cannot be read or does not hold that ACF alone. */
    private static ZipEntry zippedAcfEntry(Path zipFile) {
        try (ZipFile zip = new ZipFile(zipFile.toFile())) {
            return zippedAcfEntry(zip);
        } catch (IOException _) {
            return null;
        }
    }

    // shortcut: the ACF must be the zip's only file, so __MACOSX junk hides it; relax if a real aircraft ships that way
    private static ZipEntry zippedAcfEntry(ZipFile zip) {
        var files = zip.stream().filter(Predicate.not(ZipEntry::isDirectory)).toList();
        ZipEntry only = files.size() == 1 ? files.getFirst() : null;
        return only != null && !only.getName().contains("/") && isAlternateAcfName(only.getName()) ? only : null;
    }

    /** True when XPman has a standard ACF backup and the active file still matches a known alternate. */
    public boolean canRestoreStandardAcf() {
        Path backup = standardAcfBackup();
        Path active = getAcfFile().getFile();
        if (!Files.isRegularFile(backup) || !Files.isRegularFile(active)) {
            return false;
        }
        try {
            return matchesAlternateAcf(active);
        } catch (IOException _) {
            return false;
        }
    }

    /** Whether an alternate ACF is active, taken once like the update status it filters. */
    @Getter(lazy = true, value = AccessLevel.PRIVATE)
    private final boolean alternateAcfActive = canRestoreStandardAcf();

    /** Hides update offers while an alternate ACF is active: the publisher's ACF then differs on purpose, and updating would overwrite the alternate. */
    @Override
    public UpdateStatus getUpdateStatus() {
        UpdateStatus status = Updatable.super.getUpdateStatus();
        // shortcut: every update stays hidden until the user switches back, instead of updating around the alternate; upgrade if that proves annoying
        return status.offers().isEmpty() || !isAlternateAcfActive() ? status
                : new UpdateStatus(UpdateStatus.State.CURRENT, status.installedVersion(), status.latestVersion(), List.of(),
                        "an alternate ACF is active. Switch back to the standard ACF to update.");
    }

    /**
     * Replaces this aircraft variant's ACF with a nested alternate, keeping the original in a hidden sibling backup.
     * The nested source remains untouched, and a pre-existing backup is never overwritten.
     */
    public void switchToAlternateAcf(Path alternateAcf) throws IOException {
        Path active = getAcfFile().getFile().toAbsolutePath().normalize();
        Path alternate = alternateAcf.toAbsolutePath().normalize();
        if (!getAlternateAcfFiles().stream()
                .map(Path::toAbsolutePath)
                .map(Path::normalize)
                .anyMatch(alternate::equals)) {
            throw new IOException("The selected ACF is not an alternate of this aircraft.");
        }
        if (!Files.isRegularFile(active) || !Files.isRegularFile(alternate)) {
            throw new IOException("The active or selected ACF file is missing.");
        }

        Path backup = standardAcfBackup();
        boolean createdBackup = false;
        Path replacement = Files.createTempFile(active.getParent(), ".xpman-acf-", ".tmp");
        try {
            stageReplacement(alternate, replacement, active);
            if (Files.exists(backup)) {
                if (!Files.isRegularFile(backup) || !matchesAlternateAcf(active)) {
                    throw new IOException("The standard ACF backup conflicts with the active aircraft file.");
                }
            } else {
                Files.copy(active, backup, StandardCopyOption.COPY_ATTRIBUTES);
                createdBackup = true;
            }
            moveReplacing(replacement, active);
        } catch (IOException e) {
            if (createdBackup && Files.exists(backup) && Files.mismatch(active, backup) == -1) {
                Files.deleteIfExists(backup);
            }
            throw e;
        } finally {
            Files.deleteIfExists(replacement);
        }
    }

    /** Restores the original ACF, refusing to overwrite an active file changed outside XPman. */
    public void restoreStandardAcf() throws IOException {
        Path active = getAcfFile().getFile().toAbsolutePath().normalize();
        Path backup = standardAcfBackup();
        if (!Files.isRegularFile(backup) || !Files.isRegularFile(active) || !matchesAlternateAcf(active)) {
            throw new IOException("The active ACF or its XPman standard backup is missing or has changed.");
        }

        Path replacement = Files.createTempFile(active.getParent(), ".xpman-acf-", ".tmp");
        try {
            Files.copy(backup, replacement, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            moveReplacing(replacement, active);
            Files.delete(backup);
        } finally {
            Files.deleteIfExists(replacement);
        }
    }

    private Path standardAcfBackup() {
        Path active = getAcfFile().getFile();
        return active.resolveSibling("." + active.getFileName() + ".xpman-standard");
    }

    private boolean matchesAlternateAcf(Path active) throws IOException {
        byte[] activeBytes = Files.readAllBytes(active);
        for (Path alternate : getAlternateAcfFiles()) {
            if (Files.isRegularFile(alternate) && Arrays.equals(activeBytes, readAlternateAcf(alternate))) {
                return true;
            }
        }
        return false;
    }

    /** The ACF content of an alternate: the file itself, or the ACF entry of a zip archive. */
    private static byte[] readAlternateAcf(Path alternate) throws IOException {
        if (!alternate.getFileName().toString().endsWith(".zip")) {
            return Files.readAllBytes(alternate);
        }
        try (ZipFile zip = new ZipFile(alternate.toFile());
             InputStream input = zip.getInputStream(Objects.requireNonNull(zippedAcfEntry(zip)))) {
            return input.readAllBytes();
        }
    }

    private static void stageReplacement(Path source, Path replacement, Path active) throws IOException {
        // seeded from the active file so the replacement keeps its permissions
        Files.copy(active, replacement, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        Files.write(replacement, readAlternateAcf(source));
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException _) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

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
