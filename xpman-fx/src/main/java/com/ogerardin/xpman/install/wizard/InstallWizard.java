package com.ogerardin.xpman.install.wizard;

import com.ogerardin.xplane.XPlane;
import com.ogerardin.xplane.install.GenericInstaller;
import com.ogerardin.xpman.util.jfx.WindowPositionHelper;
import com.ogerardin.xpman.util.jfx.wizard.Wizard;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.Setter;
import lombok.SneakyThrows;
import org.controlsfx.dialog.WizardPane;

import java.util.stream.Stream;

/** Three-page install wizard that guides the user through selecting and installing an add-on into an X-Plane installation. */
public class InstallWizard extends Wizard {

    @Getter(AccessLevel.PACKAGE)
    private final XPlane xPlane;

    @Getter @Setter(AccessLevel.PACKAGE)
    private GenericInstaller installer;

    public InstallWizard(XPlane xPlane) {
        super("Install wizard");
        this.xPlane = xPlane;
        WizardPane[] wizardPanes = Stream.of(
            "/fxml/install_wizard/page1.fxml",
            "/fxml/install_wizard/page2.fxml",
            "/fxml/install_wizard/page2b.fxml",
            "/fxml/install_wizard/page3.fxml"
        ).map(this::loadWizardPane).toArray(WizardPane[]::new);
        setFlow(new AircraftModFlow(this, wizardPanes[0], wizardPanes[1], wizardPanes[2], wizardPanes[3]));
        WindowPositionHelper.setupInstallWizard(this);
    }
}
