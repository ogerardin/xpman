package com.ogerardin.xpman.util.test;

import com.ogerardin.xpman.config.XPManPrefs;
import com.ogerardin.xpman.settings.SettingsCategory;
import com.ogerardin.xplane.util.HttpConfig;
import com.ogerardin.xpman.util.JsonFileConfigPersister;
import com.ogerardin.xpman.util.jfx.JfxAppPrefs;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.notNullValue;

class JsonFileConfigPersisterTest {

    private JsonFileConfigPersister<TestPrefs> prefsManager;

    @BeforeEach
    void setUp() {
        prefsManager = new JsonFileConfigPersister<>(TestPrefs.class);
    }

    @AfterEach
    void tearDown() {
        prefsManager.clean();
    }

    @Test
    void testSaveAndLoad() {
        final TestPrefs prefs = prefsManager.getConfig();
        prefs.setBla("hahaha");
        prefs.setBli(Arrays.asList("hihihihi", "huhuhuhu"));

        prefsManager.save();
    }

    @Test
    void themeDefaultsToDarkWhenMissingFromPrefs() throws IOException {
        Path file = Files.createTempFile("XPManPrefs", ".json");
        try {
            Files.writeString(file, "{\"lastXPlanePath\":\"/X-Plane 12\"}");
            JsonFileConfigPersister<XPManPrefs> filePrefsManager = new JsonFileConfigPersister<>(XPManPrefs.class, file);
            XPManPrefs config = filePrefsManager.getConfig();
            assertThat(config.getTheme(), is("dark"));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void confirmQuitDefaultsToTrueWhenMissingFromPrefs() throws IOException {
        Path file = Files.createTempFile("XPManPrefs", ".json");
        try {
            Files.writeString(file, "{\"lastXPlanePath\":\"/X-Plane 12\"}");
            JsonFileConfigPersister<XPManPrefs> filePrefsManager = new JsonFileConfigPersister<>(XPManPrefs.class, file);
            assertThat(filePrefsManager.getConfig().isConfirmQuit(), is(true));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void userAgentDefaultsWhenMissingFromPrefs() throws IOException {
        Path file = Files.createTempFile("XPManPrefs", ".json");
        try {
            // a ~/.xpman saved by an XPman that predates the setting
            Files.writeString(file, "{\"lastXPlanePath\":\"/X-Plane 12\"}");
            XPManPrefs config = new JsonFileConfigPersister<>(XPManPrefs.class, file).getConfig();
            assertThat(config.getUserAgent(), is(HttpConfig.DEFAULT_USER_AGENT));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void confirmQuitRoundTrips() throws IOException {
        Path file = Files.createTempFile("XPManPrefs", ".json");
        try {
            Files.writeString(file, "{}");
            JsonFileConfigPersister<XPManPrefs> saver = new JsonFileConfigPersister<>(XPManPrefs.class, file);
            saver.getConfig().setConfirmQuit(false);
            saver.save();

            JsonFileConfigPersister<XPManPrefs> loader = new JsonFileConfigPersister<>(XPManPrefs.class, file);
            assertThat(loader.getConfig().isConfirmQuit(), is(false));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void settingsCategoryRoundTrips() throws IOException {
        Path file = Files.createTempFile("XPManPrefs", ".json");
        try {
            Files.writeString(file, "{}");
            JsonFileConfigPersister<XPManPrefs> saver = new JsonFileConfigPersister<>(XPManPrefs.class, file);
            saver.getConfig().setSettingsCategory(SettingsCategory.TOOLS);
            saver.save();

            JsonFileConfigPersister<XPManPrefs> loader = new JsonFileConfigPersister<>(XPManPrefs.class, file);
            assertThat(loader.getConfig().getSettingsCategory(), is(SettingsCategory.TOOLS));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void propertiesWindowPositionsRoundTripPerKey() throws IOException {
        Path file = Files.createTempFile("XPManPrefs", ".json");
        try {
            Files.writeString(file, "{}");
            JsonFileConfigPersister<XPManPrefs> saver = new JsonFileConfigPersister<>(XPManPrefs.class, file);
            saver.getConfig().setPropertiesPositions(Map.of(
                    "aircraft", new JfxAppPrefs.WindowPosition(100, 200, 640, 480),
                    "plugin", new JfxAppPrefs.WindowPosition(300, 400, 720, 540)));
            saver.save();

            XPManPrefs loaded = new JsonFileConfigPersister<>(XPManPrefs.class, file).getConfig();
            assertThat(loaded.getPropertiesPositions().get("aircraft").getX(), is(100.0));
            assertThat(loaded.getPropertiesPositions().get("plugin").getY(), is(400.0));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void tableColumnWidthsDefaultToEmptyWhenMissingFromPrefs() throws IOException {
        Path file = Files.createTempFile("XPManPrefs", ".json");
        try {
            Files.writeString(file, "{\"lastXPlanePath\":\"/X-Plane 12\"}");
            XPManPrefs config = new JsonFileConfigPersister<>(XPManPrefs.class, file).getConfig();
            assertThat(config.getTableColumnWidths(), notNullValue());
            assertThat(config.getTableColumnWidths(), anEmptyMap());
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @Test
    void tableColumnWidthsRoundTrip() throws IOException {
        Path file = Files.createTempFile("XPManPrefs", ".json");
        try {
            Files.writeString(file, "{}");
            JsonFileConfigPersister<XPManPrefs> saver = new JsonFileConfigPersister<>(XPManPrefs.class, file);
            saver.getConfig().setTableColumnWidths(new HashMap<>(Map.of("scenery.nameColumn", 250.0)));
            saver.save();

            XPManPrefs loaded = new JsonFileConfigPersister<>(XPManPrefs.class, file).getConfig();
            assertThat(loaded.getTableColumnWidths(), hasEntry("scenery.nameColumn", 250.0));
        } finally {
            Files.deleteIfExists(file);
        }
    }

    @EqualsAndHashCode(callSuper = true)
    @Data
    public static class TestPrefs extends JfxAppPrefs {
        private String bla;
        private List<String> bli;
    }
}
