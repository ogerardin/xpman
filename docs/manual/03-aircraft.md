# Aircraft

![Aircraft panel showing aircraft cards and available actions](assets/screenshots/aircraft.png)
*The Aircraft panel.*

## Find and install aircraft

Choose **Reload** to rescan aircraft. Use **Search** to filter by name, author, or studio, and **Filter** to show a category or studio. Choose **Install** to install an aircraft from an archive; see [Installing add-ons](09-installing-addons.md).

Each card shows the aircraft name, author or studio, version, and available update action. Expand the livery section to browse liveries. Double-click a card to inspect the aircraft's ACF properties.

## Inspect and edit an aircraft

Hover over a card to reveal its actions. Choose **Inspect** to review findings, **Reveal** to open the aircraft folder, or **Properties** from the context menu to edit details such as the callsign, tail number, ICAO code, and notes.

## Switch ACF configurations

Some aircraft include alternate `.acf` configurations in subfolders, such as a VR setup. An alternate can also be a `.zip` archive that holds a single `.acf` file, such as the variants in the `CUSTOMIZE` folder of the Colimata Concorde. XPman keeps these files out of the aircraft list and makes them available from the aircraft card.

1. Right-click the aircraft card and open **ACF alternatives**.
2. Choose **Switch to** and the desired alternate, for example `ACF for VR/a330.acf`.
3. Reload or reselect the aircraft in X-Plane to use the selected configuration.

XPman switches only the selected aircraft variant, leaves the alternate files in place, and keeps a backup of the original ACF. For a zipped alternate, XPman extracts the `.acf` and leaves the archive unchanged. Choose **Switch back to standard ACF** to restore it. While an alternate is active, XPman shows no updates for the aircraft, because the publisher's files then differ from yours on purpose. Switch back to the standard ACF to check for and install updates. If the active ACF was changed outside XPman or a backup conflict is found, XPman refuses to restore rather than overwrite files. Editing the active ACF while an alternate is active, for example in **Properties** or in Plane Maker, has the same effect: XPman no longer recognizes the alternate, shows updates for the aircraft again, and installing one replaces the edited file.

## Uninstall an aircraft

Choose **Uninstall** on the card and review the confirmation before proceeding. If multiple aircraft variants share a folder, use **Uninstall this variant** to remove only the selected variant. Shared files and liveries remain in place. Use **Uninstall aircraft** to remove the aircraft and review the items listed in the confirmation.

## Other actions

Right-click a card or livery to reveal its folder, inspect it, open available links or manuals, or edit properties. On macOS, **Remove macOS quarantine** is available for quarantined aircraft and can allow bundled plugins to load.
