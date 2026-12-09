package com.ogerardin.xpman.install.wizard;

import com.ogerardin.xplane.install.GenericInstaller;
import com.ogerardin.xplane.inspection.OpenUrlFix;
import com.ogerardin.xplane.install.InstallationException;
import com.ogerardin.xpman.util.jfx.ErrorDialog;
import com.ogerardin.xpman.util.jfx.wizard.PageListener;
import com.ogerardin.xpman.util.jfx.wizard.Validating;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.controlsfx.dialog.WizardPane;

import java.util.Objects;

import static com.ogerardin.xpman.util.jfx.wizard.Wizard.disableButton;
import static com.ogerardin.xpman.util.jfx.wizard.Wizard.hideButton;

/**
 * Wizard page 3 controller: performs actual installation with progress display.
 */
@Slf4j
@RequiredArgsConstructor
public class Page3Controller implements Validating, PageListener {

    @NonNull
    private final InstallWizard wizard;

    private final BooleanProperty invalidProperty = new SimpleBooleanProperty(true);

    @Override
    public ReadOnlyBooleanProperty invalidProperty() {
        return invalidProperty;
    }

    @FXML
    private ProgressBar progress;

    @FXML
    private Label fileLabel;

    @FXML
    private Label postInstallInstructions;

    @FXML
    private Hyperlink postInstallAction;

    @Override
    public void onEnteringPage(WizardPane wizardPane) {
        // The page is final; keep navigation back disabled during installation, and the install
        // cannot be interrupted, so only the window's close button remains as a way out.
        disableButton(wizardPane, ButtonData.BACK_PREVIOUS, true);
        disableButton(wizardPane, ButtonData.CANCEL_CLOSE, true);

        // run the installer in new thread while monitoring progress
        GenericInstaller installer = wizard.getInstaller();
        Thread thread = new Thread(() -> {
            try {
                installer.install(this::updateProgress);
                Platform.runLater(() -> {
                    progress.setProgress(1.0);
                    fileLabel.setText("Done!");
                    installer.getPostInstallNotice().ifPresent(notice -> {
                        postInstallInstructions.setText(notice.message());
                        postInstallInstructions.setManaged(true);
                        postInstallInstructions.setVisible(true);
                        postInstallAction.setText(notice.actionLabel());
                        postInstallAction.setOnAction(_ ->
                                new OpenUrlFix(notice.actionLabel(), notice.actionUrl()).apply());
                        postInstallAction.setManaged(true);
                        postInstallAction.setVisible(true);
                    });
                    // nothing left to cancel: Finish is the only way out
                    wizardPane.getButtonTypes().remove(ButtonType.CANCEL);
                    invalidProperty.set(false);
                    // Completing the page makes ControlsFX recompute Previous from its page history and
                    // switch it back on; removing the button is the one thing it does not undo.
                    hideButton(wizardPane, ButtonData.BACK_PREVIOUS);
                });
            } catch (InstallationException e) {
                log.error("Installation failed", e);
                Platform.runLater(() -> {
                    disableButton(wizardPane, ButtonData.CANCEL_CLOSE, false);
                    String message = Objects.requireNonNullElse(ErrorDialog.rootMessage(e), "An unexpected error occurred.");
                    wizardPane.setHeaderText("Installation failed");
                    fileLabel.setText(message);
                    ErrorDialog.showError(e, null, "Installation failed",
                            "The installation could not be completed.", message);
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
                fileLabel.setText(p != null && p == 1.0 ? "Done!" : message);
            }
        });
    }
}
