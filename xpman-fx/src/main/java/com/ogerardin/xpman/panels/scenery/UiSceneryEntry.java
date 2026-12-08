package com.ogerardin.xpman.panels.scenery;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.Versioned;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.scenery.SceneryEntry;
import com.ogerardin.xplane.scenery.SceneryEntryStatus;
import com.ogerardin.xplane.util.platform.Platforms;
import com.ogerardin.xpman.scenery_organizer.SceneryClass;
import com.ogerardin.xpman.util.jfx.PropertiesStage;
import com.ogerardin.xpman.util.jfx.cell_factory.SwitchRow;
import com.ogerardin.xpman.util.jfx.menu.annotation.*;
import lombok.Data;
import lombok.experimental.Delegate;

import java.io.IOException;
import java.net.URL;

/** UI wrapper around a {@link SceneryEntry} that exposes context-menu actions and a {@link SwitchRow}-compatible enable toggle for the scenery table. */
@SuppressWarnings({"unused"})
@Data
public class UiSceneryEntry implements SwitchRow {

    @Delegate
    private final SceneryEntry sceneryEntry;

    private final XPlane xPlane;

    private final SceneryClass sceneryClass;

    public String getSceneryClassName() {
        if (getStatus() == SceneryEntryStatus.FOLDER_MISSING) {
            return "Folder missing";
        }
        return sceneryClass.getName();
    }

    public boolean isUpdateAvailable() {
        return sceneryEntry.getSceneryPackage() != null
                && sceneryEntry.getSceneryPackage().isUpdateAvailable();
    }

    // not @Override: it replaces the Lombok-generated delegate so the version column shows the display form
    public String getVersion() { return Versioned.display(sceneryEntry.getVersion()); }

    @Override
    public void setEnabled(boolean enabled) throws IOException {
        var manager = xPlane.getSceneryManager();
        if (enabled) manager.enable(getSceneryEntry());
        else manager.disable(getSceneryEntry());
    }

    @Override
    public boolean isSwitchLocked() {
        return getIniItem() == null;
    }

    @Order(10)
    @Label("T(com.ogerardin.xplane.util.platform.Platforms).getCurrent().revealLabel()")
    @EnabledIf("sceneryPackage != null")
    public void reveal() {
        Platforms.getCurrent().reveal(getSceneryPackage().getFolder());
    }

    @Order(20)
    @Label("'Enable Scenery Package'")
    @EnabledIf("iniItem != null && iniItem.disabled")
    @OnSuccess("refreshTable()")
    public void enable() {
        xPlane.getSceneryManager().enable(getSceneryEntry());
    }

    @Order(30)
    @Label("'Disable Scenery Package'")
    @EnabledIf("iniItem != null && ! iniItem.disabled")
    @OnSuccess("refreshTable()")
    public void disable() {
        xPlane.getSceneryManager().disable(getSceneryEntry());
    }

    @Order(40)
    @Label("'Add to scenery_packs.ini'")
    @EnabledIf("iniItem == null && sceneryPackage != null && ! sceneryPackage.system")
    @OnSuccess("syncAndRefresh()")
    public void addToIni() {
        xPlane.getSceneryManager().addToIni(getSceneryEntry());
    }

    @Order(50)
    @Label("'Remove from scenery_packs.ini'")
    @EnabledIf("iniItem != null && sceneryPackage == null")
    @OnSuccess("syncAndRefresh()")
    public void removeFromIni() {
        xPlane.getSceneryManager().removeFromIni(getSceneryEntry());
    }

    @Order(60)
    @Label("'Uninstall'")
    @EnabledIf("sceneryPackage != null && ! sceneryPackage.system && ! token")
    @Confirm("""
            'The entire folder "' + xPlane.baseFolder.relativize(sceneryPackage.folder) + '" will be uninstalled.

Press OK to continue.'
            """)
    public void uninstall() {
        xPlane.getSceneryManager().uninstallSceneryPackage(getSceneryPackage());
    }

    @Order(70)
    @ForEach(group = "Links", iterable = "links.entrySet()", itemLabel = "#item.key")
    public void openLink(@Value("#item.value") URL url) {
        Platforms.getCurrent().openUrl(url);
    }

    @Order(80)
    @EnabledIf("sceneryPackage != null")
    @OnSuccess("displayInspectionResults(#result)")
    public InspectionResult inspect() {
        return getSceneryPackage().inspect();
    }

    @SuppressWarnings("unused")
    @Order(90)
    @Label("updateActionLabel")
    @EnabledIf("updateAvailable")
    public void update() {
        if (getSceneryPackage() != null) com.ogerardin.xpman.util.jfx.UpdateUtil.showUpdates(
                getSceneryPackage(), () -> xPlane.getSceneryManager().reload());
    }

    public String getUpdateActionLabel() {
        return getSceneryPackage() == null ? "Update…" : com.ogerardin.xpman.util.jfx.UpdateUtil.actionLabel(getSceneryPackage());
    }

    @SuppressWarnings("unused")
    @Order(100)
    @Label("'Skunkcrafts: Locked by developer'")
    @EnabledIf("sceneryPackage != null && sceneryPackage.updateLocked")
    public void showUpdateLock() {
        new javafx.scene.control.Alert(javafx.scene.control.Alert.AlertType.INFORMATION,
                "This scenery is currently locked by the developer. " +
                "The developer may be uploading files. Please try again later.")
                .showAndWait();
    }

    @SuppressWarnings("unused")
    @Order(110)
    public void properties() {
        PropertiesStage.show("scenery", getName(), sceneryEntry);
    }
}
