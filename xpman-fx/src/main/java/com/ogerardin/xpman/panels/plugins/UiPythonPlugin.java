package com.ogerardin.xpman.panels.plugins;

import com.ogerardin.xplane.Uninstallable;
import com.ogerardin.xplane.Versioned;
import com.ogerardin.xplane.inspection.Inspectable;
import com.ogerardin.xplane.plugins.custom.python.PythonPlugin;
import com.ogerardin.xplane.util.platform.Platforms;
import com.ogerardin.xpman.util.jfx.PropertiesStage;
import com.ogerardin.xpman.util.jfx.menu.annotation.Confirm;
import com.ogerardin.xpman.util.jfx.menu.annotation.EnabledIf;
import com.ogerardin.xpman.util.jfx.menu.annotation.Label;
import com.ogerardin.xpman.util.jfx.menu.annotation.OnSuccess;
import com.ogerardin.xpman.util.jfx.menu.annotation.Order;
import javafx.scene.control.Alert;
import lombok.Data;
import lombok.experimental.Delegate;

import java.io.IOException;

/** UI wrapper around a {@link PythonPlugin} that exposes context-menu actions (enable, disable, promote, uninstall, etc.) for the plugins tree table. */
@SuppressWarnings({"unused", "ClassCanBeRecord"})
@Data
public class UiPythonPlugin implements PluginRow {

    @Delegate(excludes = {Inspectable.class, Uninstallable.class})
    final PythonPlugin plugin;

    @Override
    public boolean getSystem() {
        return false;
    }

    @Override
    public boolean isScript() {
        return true;
    }

    @Override
    public boolean isUpdateAvailable() {
        return false;
    }

    @Override public String getVersion() { return Versioned.display(plugin.getVersion()); }

    @Override
    public String getLatestVersion() {
        return null;
    }

    @Order(10)
    @Label("'Enable Python plugin'")
    @EnabledIf("disabled")
    @OnSuccess("reload()")
    public void enablePlugin() throws IOException {
        plugin.setEnabled(true);
    }

    @Order(20)
    @Label("'Promote sample'")
    @EnabledIf("sample")
    @OnSuccess("reload()")
    public void promoteSample() throws IOException {
        plugin.setEnabled(true);
    }

    @Order(30)
    @Label("'Disable Python plugin'")
    @EnabledIf("enabled")
    @OnSuccess("reload()")
    public void disablePlugin() throws IOException {
        plugin.setEnabled(false);
    }

    @Order(40)
    @Label("T(com.ogerardin.xplane.util.platform.Platforms).getCurrent().revealLabel()")
    public void reveal() {
        Platforms.getCurrent().reveal(plugin.getPath());
    }

    /** Offered only for single-file plugins: a folder plugin has no single file to open. */
    @Order(50)
    @EnabledIf("path.toFile().isFile()")
    public void openInTextEditor() {
        Platforms.getCurrent().openInTextEditor(plugin.getPath());
    }

    @Order(60)
    @Label("'Uninstall Python plugin'")
    @Confirm(value = """
            'The Python plugin "' + plugin.path.fileName + '" will be uninstalled.' +
            '

Press OK to continue.'
            """, alertType = Alert.AlertType.WARNING)
    public void uninstallPlugin() {
        try {
            plugin.uninstall();
            plugin.getXPlane().getPluginManager().reload();
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    @SuppressWarnings("unused")
    @Order(70)
    public void properties() {
        PropertiesStage.show("script", plugin.getName(), plugin);
    }
}
