# TODO

## Aircraft
- restore the "disabled aircraft" concept (by using disabled folder, similar to plugins)
- Improve property browser: shortcuts to common items, help, sort, filter
- Fly aircraft directly?
- single aircraft panel (aircraft zoom in)  

## Liveries
- Install livery from ZIP
- install Carda add-on engines from ZIP (warning: designed for JAR330, can also be used by Calibra A330-200)

## Nav data
- Automatically update navdata set?
- navigraph utilities as tools?

## Scenery
- R2 https://r2.flightsim.cz/

## Plugins
-  inspect plugin binary Mach-O architectures for Apple Silicon (arm64) vs Intel compatibility
- the Plugins panel filters plugin binaries by the operating system XPman runs on (`PluginManager.loadPlugins` uses `Platforms.getCurrent()`), so an X-Plane installation built for another OS shows none of its plugins; filter by the installation's own `XPlaneVariant` instead, as the XPPython3 install checks already do

## Installer
- Install from URL
- Manage update, not just install: report versions instead of only overwrites
- converge with tools install method

## Misc
- XPman self-update?
- Generate flight plan for FMS / ATC (simbrief integration?)
- X-Plane MCP?
- Expert mode: tree-based explorer
