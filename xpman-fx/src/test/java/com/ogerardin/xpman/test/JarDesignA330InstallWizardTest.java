package com.ogerardin.xpman.test;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xpman.install.wizard.InstallWizard;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import org.controlsfx.dialog.WizardPane;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/** Runs a small JARDesign package through the real install wizard and checks its completion guidance. */
class JarDesignA330InstallWizardTest {

    @TempDir
    Path tempDir;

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
    void successfulInstallShowsActivationStepsAndGroundHandlingLink() throws Exception {
        Path xPlaneFolder = tempDir.resolve("X-Plane");
        Files.createDirectories(xPlaneFolder.resolve("Aircraft"));
        Path zip = createXP12Package();
        XPlane xPlane = new XPlane(xPlaneFolder);
        CountDownLatch installed = new CountDownLatch(1);
        AtomicReference<InstallRun> installRun = new AtomicReference<>();

        var start = new FutureTask<Void>(() -> {
            InstallWizard wizard = new InstallWizard(xPlane);
            wizard.getSettings().put("sourcePathField", zip.toString());
            WizardPane page1 = (WizardPane) wizard.getDialog().getDialogPane();
            WizardPane page2 = wizard.getFlow().advance(page1).orElseThrow();
            page2.onEnteringPage(wizard);
            WizardPane page3 = wizard.getFlow().advance(page2).orElseThrow();
            wizard.invalidProperty().addListener((_, _, invalid) -> {
                if (!invalid) {
                    installed.countDown();
                }
            });
            new Scene(page3);
            page3.onEnteringPage(wizard);
            installRun.set(new InstallRun(wizard, page3));
            return null;
        });
        Platform.runLater(start);
        start.get(15, TimeUnit.SECONDS);

        try {
            assertTrue(installed.await(15, TimeUnit.SECONDS), "Install should complete successfully");

            var verify = new FutureTask<Void>(() -> {
                InstallRun run = installRun.get();
                WizardPane page = run.page();
                page.applyCss();
                Label instructions = (Label) page.lookup("#postInstallInstructions");
                Hyperlink action = (Hyperlink) page.lookup("#postInstallAction");

                assertNotNull(instructions);
                assertTrue(instructions.isVisible());
                String instructionsText = instructions.getText().toLowerCase(java.util.Locale.ROOT);
                assertTrue(instructionsText.contains("serial"));
                assertTrue(instructionsText.contains("reload"));
                assertTrue(instructionsText.contains("ground handling"));
                assertNotNull(action);
                assertTrue(action.isVisible());
                assertEquals("Download standard Ground Handling plugin for X-Plane 12", action.getText());
                assertTrue(Files.exists(xPlaneFolder.resolve("Aircraft/JD330XP1200/a330.acf")));

                run.wizard().getDialog().hide();
                return null;
            });
            Platform.runLater(verify);
            verify.get(15, TimeUnit.SECONDS);
        } finally {
            var hide = new FutureTask<Void>(() -> {
                if (installRun.get() != null) installRun.get().wizard().getDialog().hide();
                return null;
            });
            Platform.runLater(hide);
            hide.get(15, TimeUnit.SECONDS);
        }
    }

    private Path createXP12Package() throws Exception {
        Path zip = tempDir.resolve("JD330XP1200.zip");
        String root = "OpenAndReadMe/JD330XP1200/";
        try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(zip.toFile()))) {
            addEntry(out, "OpenAndReadMe/!!! Installation.txt", "outer readme");
            addEntry(out, root + "!!! Installation.txt", "activate with a purchased serial");
            addEntry(out, root + "a330.acf", """
                    I
                    1200 Version
                    ACF
                    PROPERTIES_BEGIN
                    P acf/_name A330
                    P acf/_studio JARDESIGN (C)
                    P acf/_author JARDESIGN (C)
                    P acf/_version 4.4
                    PROPERTIES_END
                    """);
            addEntry(out, root + "plugins/330/mac.xpl", "plugin");
        }
        return zip;
    }

    private static void addEntry(ZipOutputStream out, String name, String content) throws Exception {
        out.putNextEntry(new ZipEntry(name));
        out.write(content.getBytes());
        out.closeEntry();
    }

    private record InstallRun(InstallWizard wizard, WizardPane page) {}
}
