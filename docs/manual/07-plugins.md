# Plugins

![Plugins panel showing installed plugins and FlyWithLua scripts](assets/screenshots/plugins.png)
*The Plugins panel.*

The Plugins panel lists plugins installed for the selected X-Plane installation. Choose **Reload** to rescan or **Install** to install a plugin from an archive.

## Manage plugins

Use the **Enabled** switch to enable or disable a plugin. Disabled plugins are not loaded by X-Plane and are excluded from update offers. Built-in system plugins cannot be disabled or uninstalled.

Choose **Inspect** to review checks and available updates. Choose **Reveal** to open a plugin's folder. To remove a plugin, right-click it and choose **Uninstall plugin**; review the confirmation before proceeding. XPman moves the plugin folder to the Trash.

## Manage FlyWithLua scripts

Expand FlyWithLua to see its scripts. You can enable or disable a script independently, or quarantine it to move it out of the active scripts folder. To restore a quarantined script, choose **Unquarantine script** from its context menu. Scripts are hidden while FlyWithLua itself is disabled.

FlyWithLua must be installed and enabled before you can install its scripts. Available script updates appear on each script's row. Uninstalling FlyWithLua also removes its scripts; review the confirmation before proceeding.

## Manage Python plugins

XPPython3 runs Python plugins written for X-Plane. Expand XPPython3 to see the Python plugins installed in `Resources/plugins/PythonPlugins`. You can enable or disable each one independently: a disabled plugin is moved to a `disabled` subfolder that XPPython3 ignores. XPPython3 also places sample plugins in a `samples` subfolder; to try one, right-click it and choose **Promote sample**. Python plugins are hidden while XPPython3 itself is disabled.

XPPython3 must be installed and enabled before you can install Python plugins. Unlike FlyWithLua, uninstalling XPPython3 leaves the `PythonPlugins` folder and its contents in place.

## Other actions

Right-click a plugin or script for actions such as **Inspect**, **Properties**, **Links**, and **Manuals** when available. On macOS, **Remove macOS quarantine** can allow a quarantined plugin to load.
