package com.ogerardin.xplane.aircraft;

import lombok.Getter;

/**
 * A kind of aircraft file that can be replaced by an alternate kept below the aircraft folder: a file of that kind,
 * or a zip archive holding exactly one such file.
 */
@Getter
public enum AlternateFileType {
    /** The aircraft's {@code .acf} file; {@code *_AI.acf} files describe AI aircraft and are not alternates. */
    ACF(".acf", "ACF") {
        @Override
        public boolean isAlternateName(String filename) {
            return filename.endsWith(".acf") && !filename.endsWith("_AI.acf");
        }
    },
    VR_CONFIG("_vrconfig.txt", "VR config");

    /** What the name of a file of this kind ends with. */
    private final String suffix;

    /** How the kind is named in the UI. */
    private final String displayName;

    AlternateFileType(String suffix, String displayName) {
        this.suffix = suffix;
        this.displayName = displayName;
    }

    /** Whether a file named {@code filename} is a file of this kind and eligible as an alternate. */
    public boolean isAlternateName(String filename) {
        return filename.endsWith(suffix);
    }
}
