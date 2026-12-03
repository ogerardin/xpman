package com.ogerardin.xpman.install.wizard;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.inspection.InspectionResult;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import com.ogerardin.xplane.install.GenericInstaller;
import com.ogerardin.xpman.util.jfx.WindowPositionHelper;
import com.ogerardin.xpman.util.jfx.wizard.Wizard;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.controlsfx.dialog.WizardPane;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Optional;

/** Three-page install wizard that guides the user through selecting and installing an add-on into an X-Plane installation. */
@Slf4j
public class InstallWizard extends Wizard {

    @Getter(AccessLevel.PACKAGE)
    private final XPlane xPlane;

    @Getter @Setter(AccessLevel.PACKAGE)
    private GenericInstaller installer;

    @Getter @Setter(AccessLevel.PACKAGE)
    private InspectionResult inspectionResult;

    public InstallWizard(XPlane xPlane) {
        super("Install wizard");
        this.xPlane = xPlane;
        setFlow(new InstallWizardFlow());
        WindowPositionHelper.setupInstallWizard(this);
    }

    /**
     * Custom flow for the install wizard that conditionally includes the target selection page
     * (page2b) when an aircraft mod is compatible with multiple installed aircraft.
     *
     * <p>Flow: page1 → page2 → page2b (if multiple compatible aircraft) → page3</p>
     */
    private class InstallWizardFlow implements Wizard.Flow {

        private final WizardPane page1 = loadWizardPane("/fxml/install_wizard/page1.fxml");
        private final WizardPane page2 = loadWizardPane("/fxml/install_wizard/page2.fxml");
        private final WizardPane page2b = loadWizardPane("/fxml/install_wizard/page2b.fxml");
        private final WizardPane page3 = loadWizardPane("/fxml/install_wizard/page3.fxml");

        @Override
        public Optional<WizardPane> advance(WizardPane currentPage) {
            // ControlsFX calls advance(null) on startup to get the first page
            if (currentPage == null) {
                return Optional.of(page1);
            }
            if (currentPage == page1) {
                return Optional.of(page2);
            }
            if (currentPage == page2) {
                // Check if we need to show page2b (target selection)
                String sourcePath = (String) getSettings().get("sourcePathField");
                if (sourcePath != null) {
                    Path source = Paths.get(sourcePath);
                    try {
                        ArchiveInstallSource archiveSource = ArchiveInstallSource.of(source, xPlane);
                        List<Aircraft> compatible = xPlane.getAircraftManager()
                                .getAircraftCompatibleWith(archiveSource);
                        
                        if (compatible.size() == 1) {
                            // Auto-select the single compatible aircraft
                            installer.setTarget(compatible.get(0));
                            return Optional.of(page3);
                        } else if (compatible.size() > 1) {
                            return Optional.of(page2b);
                        }
                    } catch (Exception e) {
                        log.warn("Failed to determine compatible aircraft count", e);
                    }
                }
                return Optional.of(page3);
            }
            if (currentPage == page2b) {
                return Optional.of(page3);
            }
            return Optional.empty();
        }

        @Override
        public boolean canAdvance(WizardPane currentPage) {
            return currentPage != page3;
        }
    }
}
