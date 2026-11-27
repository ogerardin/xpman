package com.ogerardin.xpman.install.wizard;

import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import lombok.extern.slf4j.Slf4j;
import org.controlsfx.dialog.Wizard;
import org.controlsfx.dialog.WizardPane;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Optional;

/**
 * Custom flow for the install wizard that conditionally includes the target selection page
 * (page 2b) when an aircraft mod is compatible with multiple installed aircraft.
 *
 * <p>Flow: page1 → page2 → page2b (if multiple compatible aircraft) → page3</p>
 */
@Slf4j
public class AircraftModFlow implements Wizard.Flow {

    private final InstallWizard wizard;
    private final WizardPane page1;
    private final WizardPane page2;
    private final WizardPane page2b;
    private final WizardPane page3;

    public AircraftModFlow(InstallWizard wizard, WizardPane page1, WizardPane page2,
                           WizardPane page2b, WizardPane page3) {
        this.wizard = wizard;
        this.page1 = page1;
        this.page2 = page2;
        this.page2b = page2b;
        this.page3 = page3;
    }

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
            String sourcePath = (String) wizard.getSettings().get("sourcePathField");
            if (sourcePath != null) {
                Path source = Paths.get(sourcePath);
                try {
                    ArchiveInstallSource archiveSource = ArchiveInstallSource.of(source, wizard.getXPlane());
                    List<Aircraft> compatible = wizard.getXPlane().getAircraftManager()
                            .getAircraftCompatibleWith(archiveSource);
                    
                    if (compatible.size() == 1) {
                        // Auto-select the single compatible aircraft
                        wizard.getInstaller().setTarget(compatible.get(0));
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
        return true;
    }
}
