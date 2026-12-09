# Installing add-ons

Use the universal installer to install aircraft, scenery, plugins, navigation data, FlyWithLua scripts, XPPython3 and its Python plugins, and supported tools from `.zip` or `.7z` archives. XPman detects the archive contents and checks them before installing.

## Install from an archive

1. Choose **File → Universal installer**, or choose **Install** in a management panel.
2. Select the `.zip` or `.7z` archive and choose **Next**.
3. Review the inspection results. Errors block installation; warnings explain potential problems but still allow you to continue. For aircraft, XPman reports when the aircraft requires a newer X-Plane version.
4. Choose **Next** to install. When the operation completes, choose **Finish**.

If installation fails, the dialog shows the failed file and an error message. Expand the error details for technical information.

## XPPython3

XPman checks an XPPython3 archive against the selected X-Plane installation before installing it. Each XPPython3 download is specific to one operating system, so an archive built for a different operating system than that installation is refused, and XPman names the archive to download instead. An XPPython3 v3 archive is refused on X-Plane 12, and an XPPython3 v4 archive is flagged with a warning on any other version, because v4 requires X-Plane 12. On macOS, XPman also removes the quarantine attribute from the installed plugin so that X-Plane can load it.

After installation, start X-Plane and load any aircraft to complete the setup; XPPython3 creates the `PythonPlugins` folder on its first run. Archives of Python plugins are installed into that folder. See [Plugins](07-plugins.md).

## Scenery packages

XPman adds installed scenery packages to `scenery_packs.ini` when that file exists, so they appear in the Scenery panel immediately. If X-Plane has not yet created the file, the package is installed and X-Plane registers it on its first launch. To set the load order, use **Organize scenery_pack.ini**, review the result, then choose **Save**. See [Scenery](04-scenery.md).

XPman can also unpack archives that preserve X-Plane folder structure, such as a versioned folder containing `Aircraft/...`. Check the inspection results before proceeding; XPman shows whether the archive can be installed.
