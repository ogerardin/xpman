package com.ogerardin.xpman.test;

import com.ogerardin.xpman.install.wizard.InstallWizard;
import javafx.application.Platform;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.stage.WindowEvent;
import org.controlsfx.dialog.WizardPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Opens the production install wizard and checks that its first page can be dismissed. */
class InstallWizardStartupTest {
    @BeforeAll
    static void startToolkit() {
        assumeTrue(!System.getProperty("os.name").startsWith("Linux") || System.getenv("DISPLAY") != null,
                "JavaFX requires a display");
        try {
            Platform.startup(() -> Platform.setImplicitExit(false));
        } catch (IllegalStateException alreadyStarted) {
            // Another UI test has already started the toolkit.
        }
    }

    @Test
    void opensArchivePickerAndClosesUsingWindowCloseButton() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var wizard = new InstallWizard(null);
            var dialog = wizard.getDialog();
            try {
                assertNotNull(dialog.getDialogPane().lookup("#sourcePathField"),
                        "Startup must display the archive picker rather than an empty dialog");
                dialog.show();
                assertTrue(dialog.isShowing());
                assertTrue(dialog.getDialogPane().getContent().getBoundsInParent().getWidth() > 0);
                var window = dialog.getDialogPane().getScene().getWindow();
                window.fireEvent(new WindowEvent(window, WindowEvent.WINDOW_CLOSE_REQUEST));
                assertFalse(dialog.isShowing(), "The title-bar close button must dismiss the wizard");
            } finally {
                dialog.hide();
            }
            return null;
        });
        Platform.runLater(task);
        task.get(15, TimeUnit.SECONDS);
    }

    @Test
    void cancelButtonClosesArchivePicker() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var dialog = new InstallWizard(null).getDialog();
            try {
                dialog.show();
                var cancel = (Button) dialog.getDialogPane().lookupButton(ButtonType.CANCEL);
                assertNotNull(cancel);
                assertFalse(cancel.isDisabled());
                cancel.fire();
                assertFalse(dialog.isShowing());
            } finally {
                dialog.hide();
            }
            return null;
        });
        Platform.runLater(task);
        task.get(15, TimeUnit.SECONDS);
    }

    @Test
    void installPageIsFinalSoWizardShowsFinish() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var wizard = new InstallWizard(null);
            var flow = wizard.getFlow();
            WizardPane page1 = (WizardPane) wizard.getDialog().getDialogPane();
            WizardPane page2 = flow.advance(page1).orElseThrow();
            WizardPane page3 = flow.advance(page2).orElseThrow();

            assertTrue(flow.canAdvance(page1));
            assertFalse(flow.canAdvance(page3), "The final install page must expose Finish, not Next");
            return null;
        });
        Platform.runLater(task);
        task.get(15, TimeUnit.SECONDS);
    }

    @Test
    void finalInstallPageContainsPostInstallGuidanceControls() throws Exception {
        var task = new FutureTask<Void>(() -> {
            var wizard = new InstallWizard(null);
            var flow = wizard.getFlow();
            WizardPane page1 = (WizardPane) wizard.getDialog().getDialogPane();
            WizardPane page2 = flow.advance(page1).orElseThrow();
            WizardPane page3 = flow.advance(page2).orElseThrow();
            wizard.getDialog().setDialogPane(page3);
            page3.applyCss();

            assertNotNull(page3.lookup("#postInstallInstructions"));
            assertNotNull(page3.lookup("#postInstallAction"));
            return null;
        });
        Platform.runLater(task);
        task.get(15, TimeUnit.SECONDS);
    }
}
