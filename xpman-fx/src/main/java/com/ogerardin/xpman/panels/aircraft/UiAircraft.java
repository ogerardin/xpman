package com.ogerardin.xpman.panels.aircraft;

import com.ogerardin.xplane.Uninstallable;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.aircraft.AlternateFileManager;
import com.ogerardin.xplane.inspection.Inspectable;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.util.platform.Platforms;
import com.ogerardin.xpman.panels.aircraft.details.AcfTreeController;
import com.ogerardin.xpman.util.jfx.PropertiesStage;
import com.ogerardin.xpman.util.jfx.menu.annotation.*;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.layout.Pane;
import javafx.stage.Stage;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import lombok.experimental.Delegate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/** UI wrapper around {@link Aircraft} that exposes context-menu actions (reveal, uninstall, inspect, properties, etc.) via annotations. */
@Data
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@ToString(includeFieldNames = false, onlyExplicitlyIncluded = true)
public class UiAircraft {

    /** An entry of the Alternatives submenu: switching to {@code alternate}, or back to the standard file when it is null. */
    public record AlternateAction(String label, AlternateFileManager manager, Path alternate) {
        public void run() throws IOException {
            if (alternate == null) {
                manager.restoreStandard();
            } else {
                manager.switchTo(alternate);
            }
        }
    }

    @Delegate(excludes = {Inspectable.class, Uninstallable.class})
    @ToString.Include
    @EqualsAndHashCode.Include
    protected final Aircraft aircraft;

    @SuppressWarnings("unused")
    @Order(10)
    @Label("T(com.ogerardin.xplane.util.platform.Platforms).getCurrent().revealLabel()")
    public void reveal() {
        Platforms.getCurrent().reveal(aircraft.getAcfFile().getFile());
    }

    public boolean isQuarantined() {
        return Platforms.getCurrent().isQuarantined(aircraft.getAcfFile().getFile().getParent());
    }

    @SuppressWarnings("unused")
    @Order(12)
    @Label("'Remove macOS quarantine'")
    @EnabledIf("quarantined")
    public void removeQuarantine() {
        Platforms.getCurrent().removeQuarantine(aircraft.getAcfFile().getFile().getParent());
    }

    @SuppressWarnings("unused")
    @Order(15)
    @Label("'Uninstall this variant'")
    @EnabledIf("isMultiVariant")
    @Confirm(value = """
            'Only variant "' + aircraft.name + '" (' + aircraft.acfFile.file.fileName + ') will be uninstalled. ' +
            'Files shared with the other variants of this aircraft, including liveries, will be preserved.

            Press OK to continue.'
            """, alertType = Alert.AlertType.WARNING)
    public void uninstallVariant() {
        getXPlane().getAircraftManager().uninstallAircraftVariant(aircraft);
    }

    /** True when other variants visible in the aircraft panel share this aircraft's folder.
     * Named with the {@code is} prefix so the menu introspection skips it (not a menu action). */
    public boolean isMultiVariant() {
        return getXPlane().getAircraftManager()
                .getAircraftByFolder(aircraft.getAcfFile().getFile().getParent())
                .size() > 1;
    }

    @SuppressWarnings("unused")
    @Order(14)
    @ForEach(group = "Alternatives", iterable = "alternateActions", itemLabel = "#item.label")
    public void runAlternateAction(@Value("#item") AlternateAction action) throws IOException {
        action.run();
        getXPlane().getAircraftManager().reload();
    }

    /** For each kind of file that has alternates: switching back to the standard file when XPman holds its backup, then switching to each alternate. */
    public List<AlternateAction> getAlternateActions() {
        Path aircraftFolder = aircraft.getAcfFile().getFile().getParent();
        return aircraft.getAlternateFileManagers().stream()
                .flatMap(manager -> {
                    String kind = manager.type().getDisplayName();
                    Stream<AlternateAction> switchBack = manager.canRestore()
                            ? Stream.of(new AlternateAction("Switch back to standard " + kind, manager, null))
                            : Stream.empty();
                    Stream<AlternateAction> switchTo = manager.findAlternates().stream()
                            .map(alternate -> new AlternateAction(
                                    "Switch to " + kind + ": "
                                            + aircraftFolder.relativize(alternate).toString().replace('\\', '/'),
                                    manager, alternate));
                    return Stream.concat(switchBack, switchTo);
                })
                .toList();
    }

    @SuppressWarnings("unused")
    @Order(20)
    @Label("'Uninstall aircraft'")
    @Confirm(value = """
            'The entire folder "' + xPlane.baseFolder.relativize(aircraft.acfFile.file.parent) + '" will be uninstalled. ' +
            'This will impact the following variants: ' + xPlane.aircraftManager.getAircraftByFolder(aircraft.acfFile.file.parent) +
            '

Press OK to continue.'
            """, alertType = Alert.AlertType.WARNING)
    public void uninstall() {
        getXPlane().getAircraftManager().uninstallAircraft(aircraft);
    }

    @SuppressWarnings("unused")
    @Order(30)
    @ForEach(group = "Links", iterable = "links.entrySet()", itemLabel = "#item.key")
    public void openLink(@Value("#item.value") URL url) {
        Platforms.getCurrent().openUrl(url);
    }

    @Order(40)
    @ForEach(group = "Manuals", iterable = "manuals.entrySet()", itemLabel = "#item.key", sort = true)
    public void openManual(@Value("#item.value") Path path) {
        Platforms.getCurrent().openFile(path);
    }

    @SuppressWarnings("unused")
    @Order(50)
    @OnSuccess("displayInspectionResults(#result)")
    public InspectionResult inspect() {
        return aircraft.inspect();
    }

    @SuppressWarnings("unused")
    @Order(60)
    @Label("'Explore ACF property tree'")
    public void details() throws IOException {
        FXMLLoader loader = new FXMLLoader(this.getClass().getResource("/fxml/acftree.fxml"));
        Pane pane = loader.load();
        AcfTreeController controller = loader.getController();
        controller.setAircraft(aircraft);
        Stage stage = new Stage();
        stage.setTitle("Aircraft details");
        stage.setScene(new Scene(pane));
        stage.show();
    }

    @SuppressWarnings("unused")
    @Order(70)
    @Label("updateActionLabel")
    @EnabledIf("updateAvailable")
    public void update() {
        com.ogerardin.xpman.util.jfx.UpdateUtil.showUpdates(aircraft, () -> getXPlane().getAircraftManager().reload());
    }

    public String getUpdateActionLabel() { return com.ogerardin.xpman.util.jfx.UpdateUtil.actionLabel(aircraft); }

    @SuppressWarnings("unused")
    @Order(75)
    @Label("'Trim binaries to ' + xPlane.variant.platform.displayName")
    @EnabledIf("hasNonApplicableBinaries")
    @Confirm(value = """
            'The following files will be removed:\n\n' + nonApplicableFilesList + '\n\n' +
            (aircraft.skunkcraftsManaged ?
                'These files will also be added to skunkcrafts_updater_ignore.txt so the updater does not restore them.\n' +
                'To restore all files, delete skunkcrafts_updater_ignore.txt and run the updater.' : '')
            """, alertType = Alert.AlertType.CONFIRMATION)
    @OnSuccess("reload()")
    public void trimPluginBinaries() throws IOException {
        aircraft.trimPluginBinaries(aircraft.getXPlane().getVariant());
    }

    public boolean isHasNonApplicableBinaries() {
        return !aircraft.getNonApplicablePlatformBinaries(aircraft.getXPlane().getVariant()).isEmpty();
    }

    public String getNonApplicableFilesList() {
        var files = aircraft.getNonApplicablePlatformBinaries(aircraft.getXPlane().getVariant());
        if (files.isEmpty()) {
            return "";
        }
        return files.stream()
                .map(path -> aircraft.getAcfFile().getFile().getParent().relativize(path).toString())
                .sorted()
                .reduce((a, b) -> a + "\n" + b)
                .orElse("");
    }

    @SuppressWarnings("unused")
    @Order(80)
    @Label("'Skunkcrafts: Locked by developer'")
    @EnabledIf("updateLocked")
    public void showUpdateLock() {
        new Alert(Alert.AlertType.INFORMATION,
                "This aircraft is currently locked by the developer. " +
                "The developer may be uploading files. Please try again later.")
                .showAndWait();
    }

    @SuppressWarnings("unused")
    @Order(90)
    @OnSuccess("reload()")
    public void properties() {
        Map<String, String> editableProperties = new HashMap<>(Map.of(
                "name", "acf/_name",
                "callsign", "acf/_callsign",
                "tailNumber", "acf/_tailnum",
                "icaoCode", "acf/_ICAO",
                "description", "acf/_descrip",
                "author", "acf/_author",
                "studio", "acf/_studio",
                "notes", "acf/_notes"
        ));
        if (!aircraft.isAcfNameEditable()) {
            editableProperties.remove("name");
        }
        PropertiesStage.show("aircraft", getName(), aircraft, editableProperties,
                changes -> aircraft.getAcfFile().save(changes)
        );
    }
}
