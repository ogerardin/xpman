package com.ogerardin.xpman.install.wizard;

import com.ogerardin.xplane.aircraft.Aircraft;
import com.ogerardin.xplane.inspection.InspectionMessage;
import com.ogerardin.xplane.inspection.Severity;
import com.ogerardin.xplane.install.ArchiveInstallSource;
import com.ogerardin.xplane.install.GenericInstaller;
import com.ogerardin.xpman.diag.SeverityIconCellFactory;
import com.ogerardin.xpman.util.jfx.TableColumnWidthHelper;
import com.ogerardin.xpman.util.jfx.wizard.PageListener;
import com.ogerardin.xpman.util.jfx.wizard.Validating;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.collections.FXCollections;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import lombok.Getter;
import lombok.NonNull;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.controlsfx.dialog.WizardPane;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Wizard page 2b controller: target aircraft selection for aircraft mods.
 *
 * <p>Shown only when an aircraft mod is compatible with multiple installed aircraft.
 * Displays a table of compatible aircraft and requires the user to select one before
 * proceeding to installation.</p>
 *
 * <p>Valid (=Next enabled) only when a row is selected.</p>
 */
@Slf4j
@RequiredArgsConstructor
public class TargetSelectionController implements Validating, PageListener {

    @NonNull
    private final InstallWizard wizard;

    private final BooleanProperty invalidProperty = new SimpleBooleanProperty(true);

    @Override
    public final ReadOnlyBooleanProperty invalidProperty() {
        return invalidProperty;
    }

    @FXML
    private TableView<AircraftRow> aircraftTable;

    @FXML
    private TableColumn<AircraftRow, String> nameColumn;

    @FXML
    private TableColumn<AircraftRow, String> folderColumn;

    @FXML
    public void initialize() {
        TableColumnWidthHelper.setup("installTargetSelection", aircraftTable.getColumns());
        aircraftTable.setPlaceholder(new Label("No compatible aircraft found"));
        nameColumn.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String name, boolean empty) {
                super.updateItem(name, empty);
                if (empty || name == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }

                setText(name);
                AircraftRow row = getTableRow() == null ? null : getTableRow().getItem();
                String warning = row == null ? null : row.getOverwriteWarning();
                if (warning == null) {
                    setGraphic(null);
                } else {
                    var icon = SeverityIconCellFactory.getSeverityIcon(Severity.WARN);
                    icon.setAccessibleText(warning);
                    Tooltip.install(icon, new Tooltip(warning));
                    setGraphic(icon);
                }
            }
        });

        aircraftTable.getSelectionModel().selectedItemProperty().addListener((_, _, newValue) -> {
            if (newValue != null) {
                GenericInstaller installer = wizard.getInstaller();
                if (installer != null) {
                    installer.setTarget(newValue.getAircraft());
                }
            }
            invalidProperty.set(newValue == null);
        });
    }

    @Override
    public void onEnteringPage(WizardPane wizardPane) {
        String sourcePath = (String) wizard.getSettings().get("sourcePathField");
        Path source = Paths.get(sourcePath);
        ArchiveInstallSource archiveSource = ArchiveInstallSource.of(source, wizard.getXPlane());

        List<Aircraft> compatible = wizard.getXPlane().getAircraftManager()
                .getAircraftCompatibleWith(archiveSource);
        Map<String, String> overwriteWarnings = wizard.getInspectionResult().getMessages().stream()
                .filter(message -> message.getSeverity() == Severity.WARN && message.getObject() != null)
                .collect(Collectors.toMap(
                        InspectionMessage::getObject,
                        InspectionMessage::getMessage,
                        (first, _) -> first));
        List<AircraftRow> rows = compatible.stream()
                .map(aircraft -> {
                    String folder = aircraft.getAcfFile().getFile().getParent().toString();
                    return new AircraftRow(
                            aircraft.getName(), folder, aircraft, overwriteWarnings.get(folder));
                })
                .toList();
        aircraftTable.setItems(FXCollections.observableList(rows));

        // Reset selection state
        invalidProperty.set(true);
    }

    /**
     * Row model for the aircraft selection table.
     */
    public static class AircraftRow {
        @Getter
        private final String name;
        @Getter
        private final String folder;
        @Getter
        private final Aircraft aircraft;
        @Getter
        private final String overwriteWarning;

        public AircraftRow(String name, String folder, Aircraft aircraft, String overwriteWarning) {
            this.name = name;
            this.folder = folder;
            this.aircraft = aircraft;
            this.overwriteWarning = overwriteWarning;
        }
    }
}
