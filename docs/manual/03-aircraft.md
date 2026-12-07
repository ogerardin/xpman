# Aircraft

![Aircraft panel showing aircraft cards and available actions](assets/screenshots/aircraft.png)
*The Aircraft panel.*

## Find and install aircraft

Choose **Reload** to rescan aircraft. Use **Search** to filter by name, author, or studio, and **Filter** to show a category or studio. Choose **Install** to install an aircraft from an archive; see [Installing add-ons](09-installing-addons.md).

Each card shows the aircraft name, author or studio, version, and available update action. Expand the livery section to browse liveries. Double-click a card to inspect the aircraft's ACF properties.

## Inspect and edit an aircraft

Hover over a card to reveal its actions. Choose **Inspect** to review findings, **Reveal** to open the aircraft folder, or **Properties** from the context menu to edit details such as the callsign, tail number, ICAO code, and notes.

## Switch ACF and VR configurations

Some aircraft include alternate versions of the aircraft's files in subfolders, such as a VR setup. XPman handles two kinds of files this way:

- The `.acf` file. An alternate is an `.acf` file in a subfolder, such as `ACF for VR/a330.acf`, or a `.zip` archive that holds exactly one `.acf` file, such as the variants in the `CUSTOMIZE` folder of the Colimata Concorde.
- The VR configuration file, named after the aircraft and ending in `_vrconfig.txt`. An alternate is a file ending in `_vrconfig.txt` in a subfolder, or a `.zip` archive that holds exactly one such file, such as `Alternative_vrconfig.zip` in the `CUSTOMIZE` folder of the Colimata Concorde.

Other files in an archive, such as a copyright notice, are ignored. XPman keeps alternate `.acf` files out of the aircraft list and makes all alternates available from the aircraft card.

1. Right-click the aircraft card and open **Alternatives**.
2. Choose the entry starting with **Switch to ACF:** or **Switch to VR config:** for the desired alternate, for example `Switch to ACF: ACF for VR/a330.acf`.
3. Reload or reselect the aircraft in X-Plane to use the selected configuration.

XPman replaces only the selected file, leaves the alternate files in place, and keeps a backup of the original. For a zipped alternate, XPman extracts the file and leaves the archive unchanged. While an alternate is active, **Alternatives** also offers **Switch back to standard ACF** or **Switch back to standard VR config** to restore the original.

Updates keep working while an alternate is active. XPman compares the publisher's files with the original it backed up, so an update is offered only when the publisher changed that file. Installing an update replaces the active file with the publisher's standard version, which reverts the alternate. The update window lists the customised files it will revert, and XPman discards their backups, so there is nothing left to switch back to.

If the active file was changed outside XPman or a backup conflict is found, XPman refuses to restore rather than overwrite files. Editing the active ACF while an alternate is active, for example in **Properties** or in Plane Maker, has a similar effect: the file no longer matches a known alternate, so XPman stops offering to switch back.

For aircraft updated through Skunkcrafts, the version shown on the card is the one recorded by the updater, so it does not change when you switch alternates.

## Uninstall an aircraft

Choose **Uninstall** on the card and review the confirmation before proceeding. If multiple aircraft variants share a folder, use **Uninstall this variant** to remove only the selected variant. Shared files and liveries remain in place. Use **Uninstall aircraft** to remove the aircraft and review the items listed in the confirmation.

## Other actions

Right-click a card or livery to reveal its folder, inspect it, open available links or manuals, or edit properties. On macOS, **Remove macOS quarantine** is available for quarantined aircraft and can allow bundled plugins to load.
