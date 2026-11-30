package com.ogerardin.xpman.test;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.file.AcfFile;
import com.ogerardin.xpman.panels.aircraft.UiAircraft;
import com.ogerardin.xpman.util.jfx.menu.ForEachMenuItem;
import com.ogerardin.xpman.util.jfx.menu.MethodMenuItem;
import com.ogerardin.xpman.util.jfx.menu.annotation.ForEach;
import javafx.scene.control.MenuItem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertTrue;

class UiAircraftAlternateAcfTest {

    @TempDir
    Path tempDir;

    @Test
    void showsRelativeAlternateActionsAndRestoresOnlyTheSelectedVariant() throws Exception {
        Path aircraftFolder = Files.createDirectories(tempDir.resolve("Aircraft/Plane"));
        Path standard = Files.writeString(aircraftFolder.resolve("plane.acf"), "standard");
        Path siblingVariant = Files.writeString(aircraftFolder.resolve("plane_cargo.acf"), "cargo");
        Path alternate = Files.writeString(
                Files.createDirectories(aircraftFolder.resolve("VR")).resolve("plane.acf"), "vr");
        UiAircraft uiAircraft = new UiAircraft(new Aircraft(new XPlane(tempDir), new AcfFile(standard)));

        var method = UiAircraft.class.getMethod("switchToAlternateAcf", Path.class);
        var alternateMenu = new ForEachMenuItem<>(
                null, method.getAnnotation(ForEach.class), method, uiAircraft);
        assertThat(alternateMenu.getItems().stream().map(MenuItem::getText).toList(),
                contains("Switch to VR/plane.acf"));
        var restoreMethod = UiAircraft.class.getMethod("switchBackToStandardAcf");
        var restoreItem = new MethodMenuItem<>(null, "Switch back to standard ACF", restoreMethod, uiAircraft);
        restoreItem.refresh();
        assertThat(restoreItem.isVisible(), is(false));
        var manager = uiAircraft.getXPlane().getAircraftManager();
        var firstReload = new CountDownLatch(1);
        manager.registerListener(event -> {
            if (event.getType() == com.ogerardin.xplane.manager.ManagerEvent.Type.LOADED) {
                firstReload.countDown();
            }
        });

        uiAircraft.switchToAlternateAcf(alternate);
        assertTrue(firstReload.await(5, TimeUnit.SECONDS));
        assertThat(Files.readString(standard), is("vr"));
        assertThat(Files.readString(siblingVariant), is("cargo"));
        assertThat(uiAircraft.isCanRestoreStandardAcf(), is(true));
        restoreItem.refresh();
        assertThat(restoreItem.isVisible(), is(true));

        var secondReload = new CountDownLatch(1);
        manager.registerListener(event -> {
            if (event.getType() == com.ogerardin.xplane.manager.ManagerEvent.Type.LOADED) {
                secondReload.countDown();
            }
        });
        uiAircraft.switchBackToStandardAcf();
        assertTrue(secondReload.await(5, TimeUnit.SECONDS));
        assertThat(Files.readString(standard), is("standard"));
        restoreItem.refresh();
        assertThat(restoreItem.isVisible(), is(false));
    }
}
