package com.ogerardin.xplane.util;

import lombok.experimental.UtilityClass;

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * Process-wide settings of the HTTP requests XPman makes; the UI bridges its preferences here (read live).
 */
@UtilityClass
public class HttpConfig {

    // Some update CDNs (e.g. cdn.colimata.com) answer 403 to any non-browser User-Agent
    public static final String DEFAULT_USER_AGENT = "Mozilla/5.0 (Windows NT 6.1; WOW64) AppleWebKit/537.11 (KHTML, like Gecko) Chrome/23.0.1271.95 Safari/537.11";

    /** The User-Agent of every HTTP request. */
    public static final AtomicReference<Supplier<String>> userAgent = new AtomicReference<>(() -> DEFAULT_USER_AGENT);
}
