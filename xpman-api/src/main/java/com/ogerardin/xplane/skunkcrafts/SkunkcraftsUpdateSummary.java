package com.ogerardin.xplane.skunkcrafts;

import java.util.List;

/**
 * Summary of the files that need to be downloaded for a Skunkcrafts-managed addon.
 *
 * @param fileCount number of files to update
 * @param totalSizeBytes total download size in bytes (sizes not provided in the whitelist count as 0)
 * @param revertedFiles relative paths of the files to update whose customised version, an alternate XPman switched to, the update will replace
 */
public record SkunkcraftsUpdateSummary(int fileCount, long totalSizeBytes, List<String> revertedFiles) {

    public SkunkcraftsUpdateSummary(int fileCount, long totalSizeBytes) {
        this(fileCount, totalSizeBytes, List.of());
    }
}
