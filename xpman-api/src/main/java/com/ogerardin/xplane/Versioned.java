package com.ogerardin.xplane;

/** An object that has a version string. */
public interface Versioned {

    String getVersion();

    /** The display form of a version: a leading "v" is dropped only when a digit follows ("v2.0.5" → "2.0.5"). */
    static String display(String version) {
        return version == null ? null : version.strip().replaceFirst("(?i)^v(?=\\d)", "");
    }

}
