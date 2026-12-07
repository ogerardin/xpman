package com.ogerardin.xplane.aircraft;

import com.ogerardin.xplane.util.FileUtils;
import lombok.SneakyThrows;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Manages the alternates of one aircraft file of a given {@link AlternateFileType}: files or zip archives kept
 * below the folder of the aircraft's own file, any of which can replace it.
 * Switching keeps the original as a hidden sibling backup until the standard file is switched back to.
 *
 * @param type the kind of file managed
 * @param rootFile the aircraft's own file, which the alternates replace
 */
public record AlternateFileManager(AlternateFileType type, Path rootFile) {

    /** The alternates of the root file found below its folder, sorted by path. */
    @SneakyThrows
    public List<Path> findAlternates() {
        Path folder = rootFile.getParent();
        return FileUtils.findFiles(folder, file -> !file.getParent().equals(folder) && isAlternate(file))
                .stream()
                .sorted()
                .toList();
    }

    /**
     * Replaces the root file with an alternate, keeping the original in a hidden sibling backup.
     * The alternate itself is left untouched, and a pre-existing backup is never overwritten.
     */
    public void switchTo(Path alternate) throws IOException {
        Path active = rootFile.toAbsolutePath().normalize();
        Path selected = alternate.toAbsolutePath().normalize();
        String name = rootFile.getFileName().toString();
        if (!findAlternates().stream()
                .map(Path::toAbsolutePath)
                .map(Path::normalize)
                .anyMatch(selected::equals)) {
            throw new IOException("The selected file is not an alternate of " + name + ".");
        }
        if (!Files.isRegularFile(active) || !Files.isRegularFile(selected)) {
            throw new IOException("The active " + name + " or the selected alternate is missing.");
        }

        Path backup = standardBackup(rootFile);
        boolean createdBackup = false;
        Path replacement = Files.createTempFile(active.getParent(), ".xpman-alt-", ".tmp");
        try {
            stageReplacement(selected, replacement, active);
            if (Files.exists(backup)) {
                if (!Files.isRegularFile(backup) || !matchesAnAlternate(active)) {
                    throw new IOException("The standard backup of " + name + " conflicts with the active file.");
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

    /** Restores the original root file from its backup, refusing to overwrite a file changed outside XPman. */
    public void restoreStandard() throws IOException {
        Path active = rootFile.toAbsolutePath().normalize();
        Path backup = standardBackup(rootFile);
        if (!Files.isRegularFile(backup) || !Files.isRegularFile(active) || !matchesAnAlternate(active)) {
            throw new IOException("The active " + rootFile.getFileName()
                    + " or its XPman standard backup is missing or has changed.");
        }

        Path replacement = Files.createTempFile(active.getParent(), ".xpman-alt-", ".tmp");
        try {
            Files.copy(backup, replacement, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            moveReplacing(replacement, active);
            Files.delete(backup);
        } finally {
            Files.deleteIfExists(replacement);
        }
    }

    /** True when XPman holds a backup of the standard file and the root file still matches a known alternate. */
    public boolean canRestore() {
        Path backup = standardBackup(rootFile);
        if (!Files.isRegularFile(backup) || !Files.isRegularFile(rootFile)) {
            return false;
        }
        try {
            return matchesAnAlternate(rootFile);
        } catch (IOException _) {
            return false;
        }
    }

    private boolean isAlternate(Path file) {
        String name = file.getFileName().toString();
        return name.endsWith(".zip") ? zippedEntry(file) != null : type.isAlternateName(name);
    }

    /** The sole file of the managed kind at the top level of a zip archive, or null when the archive cannot be read or holds zero or several. */
    private ZipEntry zippedEntry(Path zipFile) {
        try (ZipFile zip = new ZipFile(zipFile.toFile())) {
            return zippedEntry(zip);
        } catch (IOException _) {
            return null;
        }
    }

    // shortcut: files nested in a subfolder of the archive are ignored, which also skips __MACOSX junk; relax if a real aircraft ships its file that way
    private ZipEntry zippedEntry(ZipFile zip) {
        var matches = zip.stream()
                .filter(Predicate.not(ZipEntry::isDirectory))
                .filter(entry -> !entry.getName().contains("/"))
                .filter(entry -> type.isAlternateName(entry.getName()))
                .toList();
        return matches.size() == 1 ? matches.getFirst() : null;
    }

    /** The hidden sibling that holds the standard version of {@code rootFile} while an alternate is active. */
    public static Path standardBackup(Path rootFile) {
        return rootFile.resolveSibling("." + rootFile.getFileName() + ".xpman-standard");
    }

    private boolean matchesAnAlternate(Path active) throws IOException {
        byte[] activeBytes = Files.readAllBytes(active);
        for (Path alternate : findAlternates()) {
            if (Files.isRegularFile(alternate) && Arrays.equals(activeBytes, readAlternate(alternate))) {
                return true;
            }
        }
        return false;
    }

    /** The content of an alternate: the file itself, or the matching entry of a zip archive. */
    private byte[] readAlternate(Path alternate) throws IOException {
        if (!alternate.getFileName().toString().endsWith(".zip")) {
            return Files.readAllBytes(alternate);
        }
        try (ZipFile zip = new ZipFile(alternate.toFile());
             InputStream input = zip.getInputStream(Objects.requireNonNull(zippedEntry(zip)))) {
            return input.readAllBytes();
        }
    }

    private void stageReplacement(Path source, Path replacement, Path active) throws IOException {
        // seeded from the active file so the replacement keeps its permissions
        Files.copy(active, replacement, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        Files.write(replacement, readAlternate(source));
    }

    private static void moveReplacing(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException _) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
