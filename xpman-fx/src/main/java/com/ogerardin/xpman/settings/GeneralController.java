package com.ogerardin.xpman.settings;

import com.ogerardin.xpman.XPmanFX;
import javafx.fxml.FXML;
import javafx.scene.control.CheckBox;
import lombok.RequiredArgsConstructor;

/**
 * Controller of the General settings pane.
 */
@RequiredArgsConstructor
public class GeneralController implements SettingsPage {

    private final XPmanFX mainController;

    @FXML
    private CheckBox confirmQuitCheckBox;

    @FXML
    private CheckBox ignoreBetaUpdatesCheckBox;

    @FXML
    private void initialize() {
        confirmQuitCheckBox.setSelected(mainController.getConfig().isConfirmQuit());
        ignoreBetaUpdatesCheckBox.setSelected(mainController.getConfig().isIgnoreBetaUpdates());
    }

    @Override
    public void apply() {
        var config = mainController.getConfig();
        boolean wasIgnoringBetas = config.isIgnoreBetaUpdates();
        config.setConfirmQuit(confirmQuitCheckBox.isSelected());
        config.setIgnoreBetaUpdates(ignoreBetaUpdatesCheckBox.isSelected());
        if (config.isIgnoreBetaUpdates() != wasIgnoringBetas) {
            mainController.refreshUpdateDisplays();
        }
    }
}
