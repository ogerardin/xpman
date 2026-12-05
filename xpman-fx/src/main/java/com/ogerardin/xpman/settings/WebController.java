package com.ogerardin.xpman.settings;

import com.ogerardin.xplane.util.HttpConfig;
import com.ogerardin.xpman.XPmanFX;
import javafx.fxml.FXML;
import javafx.scene.control.TextField;
import lombok.RequiredArgsConstructor;

/**
 * Controller of the Web settings pane.
 */
@RequiredArgsConstructor
public class WebController implements SettingsPage {

    private final XPmanFX mainController;

    @FXML
    private TextField userAgentTextField;

    @FXML
    private void initialize() {
        userAgentTextField.setText(mainController.getConfig().getUserAgent());
    }

    @Override
    public void apply() {
        var config = mainController.getConfig();
        String userAgent = userAgentTextField.getText().trim();
        if (userAgent.equals(config.getUserAgent())) return;
        config.setUserAgent(userAgent.isEmpty() ? HttpConfig.DEFAULT_USER_AGENT : userAgent);
        // Update results are computed when a manager loads, so a changed User-Agent must trigger a reload
        mainController.refreshUpdateDisplays();
    }
}
