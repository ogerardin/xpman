package com.ogerardin.xpman.install.wizard;

import com.ogerardin.xpman.util.jfx.ErrorDialog;
import com.ogerardin.xpman.util.jfx.UpdateUtil;
import com.ogerardin.xpman.util.jfx.wizard.PageListener;
import com.ogerardin.xpman.util.jfx.wizard.Validating;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.fxml.FXML;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.controlsfx.dialog.WizardPane;

import static com.ogerardin.xpman.util.jfx.wizard.Wizard.disableButton;
import static com.ogerardin.xpman.util.jfx.wizard.Wizard.hideButton;

/**
 * Controller for the second page of the Skunkcrafts update wizard.
 * Displays progress during the update process. While the update runs, Finish and Cancel are
 * unavailable because the update cannot be interrupted; a successful update leaves Finish as
 * the only way out, a failed one re-enables Cancel.
 */
@Slf4j
@RequiredArgsConstructor
public class SkunkcraftsPage2Controller implements Validating, PageListener {

    private final SkunkcraftsUpdateWizard wizard;

    private final BooleanProperty invalidProperty = new SimpleBooleanProperty(true);

    @Override
    public ReadOnlyBooleanProperty invalidProperty() {
        return invalidProperty;
    }

    @FXML
    private ProgressBar progress;

    @FXML
    private Label fileLabel;

    @Override
    public void onEnteringPage(WizardPane wizardPane) {
        // The update cannot be interrupted: leave only the window's close button as a way out
        disableButton(wizardPane, ButtonData.BACK_PREVIOUS, true);
        disableButton(wizardPane, ButtonData.NEXT_FORWARD, true);
        disableButton(wizardPane, ButtonData.CANCEL_CLOSE, true);

        // Run update in background thread
        Thread thread = new Thread(() -> {
            try {
                var offer = wizard.getUpdatable().getStatus().offers().stream()
                        .filter(o -> o.channel() == wizard.getChannel()).findFirst()
                        .orElseThrow(() -> new java.io.IOException("Update is no longer available"));
                ((com.ogerardin.xplane.update.UpdateAction.Direct) offer.action()).apply(this::updateProgress);
                Platform.runLater(() -> {
                    progress.setProgress(1.0);
                    // nothing left to cancel: Finish is the only way out
                    wizardPane.getButtonTypes().remove(ButtonType.CANCEL);
                    invalidProperty.set(false);
                    // Completing the page makes ControlsFX recompute Previous from its page history and
                    // switch it back on; removing the button is the one thing it does not undo.
                    hideButton(wizardPane, ButtonData.BACK_PREVIOUS);
                    wizard.getOnUpdated().run();
                });
            } catch (Exception e) {
                log.error("Skunkcrafts update failed", e);
                Platform.runLater(() -> {
                    disableButton(wizardPane, ButtonData.CANCEL_CLOSE, false);
                    String message = UpdateUtil.friendlyUpdateFailureMessage(e);
                    wizardPane.setHeaderText("Update failed");
                    fileLabel.setText(message);
                    ErrorDialog.showError(e, null, "Update failed",
                            "The update of “" + wizard.getAddonName() + "” could not be applied.", message);
                });
            }
        });
        thread.start();
    }

    private void updateProgress(Double p, String message) {
        Platform.runLater(() -> {
            if (p != null) {
                progress.setProgress(p);
            }
            if (message != null) {
                fileLabel.setText(message);
            }
        });
    }
}
