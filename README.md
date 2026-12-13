# Celeritas/Nothirium Extra

Celeritas/Nothirium Extra is an unofficial client-side add-on **for Celeritas and Nothirium** that aims to bring a wide range of quality-of-life and optimization video options, similar to OptiFine and Angelica, to Celeritas/Nothirium.

If you use Actinium, please use [this one](https://github.com/Actinium-Dev/Actinium-Extra) instead. (Thanks for supporting Actinium and Cleanroom 0.6.x in our place.)

## Description

Here is a quick overview of the in-game options this mod adds. The following seven pages are added to the video settings.

- **Animations** — Turn texture animations for water, lava, fire, Nether portals, and other blocks on or off, all at once or by type
- **Particles** — Toggle all particles, rain splashes, and block breaking/mining particles. Adjust the spawn rate (0–100%) of each particle type, including those from other mods
- **Sky & Clouds** — Toggle the sky, stars (and their count), sun, moon, and sky colors. Adjust cloud height, render distance, scale, and translucency, and optionally use the new cloud texture from 1.21.6+ (Modern Clouds)
- **Weather & Fog** — Toggle rain and snow, and culling of rain and snow outside your view. Adjust fog start and distance and void fog, with optional per-dimension settings (blindness, underwater, and lava fog are always kept)
- **Rendering & Optimization** — Control rendering of item frames, armor stands, paintings, name tags, pistons, beacons, enchanting table books, and more. Includes entity/tile entity render distance limits, item frame and sign culling, disabling light updates, and an experimental static item vertex cache
- **HUD & Information** — Show FPS (average / 1% low / 0.1% low), coordinates, memory, local time, world age, session time, entity counts, and biome on screen. Change the position, text contrast, and per-line colors. Also adjusts the F3 screen refresh interval
- **Screen & Controls** — FPS limits for menus, unfocused, and minimized windows, toast notification toggles, mod names in item tooltips, preventing screen shaders, and switching the settings GUI style and search engine

In addition, the "Fullscreen" and "VSync" options in Celeritas's standard video settings are replaced with three-way choices: **Screen Mode (Windowed / Borderless / Fullscreen)** and **VSync (Off / On / Adaptive)**.

See "Features" below for details on each feature.

## Requirements

### Required

- [Cleanroom Loader](https://download.cleanroommc.com/) 0.7.14-alpha or newer
- [Celeritas](https://github.com/kappa-maintainer/Celeritas-auto-build) 2.5.0-dev.2 or [Nothirium](https://www.curseforge.com/minecraft/mc-mods/nothirium) 0.4.9-beta


### Optional

- [AssetMover](https://www.curseforge.com/minecraft/mc-mods/assetmover) 2.5 or newer — used to download the texture for the Modern Clouds feature

## Features

### Animations

- Toggle all texture animations

### Particles

- Toggle all particles
- Adjust the spawn rate of each particle class
- Automatically discover vanilla and modded particle classes

### Sky, Weather, and Colors

- Toggle sky rendering
- Toggle star rendering
- Adjust the number of stars
- Toggle sun rendering
- Toggle moon rendering
- Toggle rain and snow rendering
- Rain and snow culling
- Toggle biome-specific colors
- Toggle biome-specific sky colors
- Toggle void fog

### Clouds

- Toggle cloud rendering
- Adjust cloud height and render distance
- Adjust cloud scale
- Select cloud translucency mode
- Modern Clouds: replace clouds with the new cloud texture from Minecraft 1.21.6+

### Fog

- Toggle fog
- Adjust where fog begins
- Adjust fog distance
- Enable or disable per-dimension overrides
- Toggle fog for individual dimensions
- Adjust where fog begins for individual dimensions
- Adjust fog distance for individual dimensions


### Entities and Item Frames

- Toggle item frame rendering
- Toggle armor stand rendering
- Toggle painting rendering
- Toggle player name tags
- Toggle item frame name tags
- Limit entity render distance
- Limit tile entity render distance
- Item frame LOD
- Item frame three-face culling
- Back-face culling for maps in item frames
- Experimental static item vertex cache

### Block Rendering, Lighting, and Screen Effects

- Toggle piston extension and retraction animation rendering
- Toggle beacon beam rendering
- Limit beacon beam height to the world height
- Toggle enchanting table book rendering
- Toggle back-face culling for sign text
- Toggle light updates
- Prevent vanilla screen shaders from loading, such as special spectator-mode views

### HUD and Overlays

- Display FPS
- Display extended FPS info (average / 1% low / 0.1% low)
- Display coordinates
- Option to display coordinates even when debug information is restricted
- Display memory usage percentage
- Display detailed memory usage
- Display local time, with an optional 12-hour clock
- Display world age
- Display session time
- Display loaded entity count
- Display rendered entity count
- Display current biome
- Set text color (RGB) for each HUD line
- Select the overlay position (top left, top right, bottom left, or bottom right)
- Select overlay text contrast (none, background, or shadow)


### Debugging, Tooltips, and Notifications

- Adjust the F3 debug screen refresh interval
- Display renderer names in the F3 profiler pie chart
- Display the source mod's name in item tooltips
- Toggle all toast notifications or individual types (advancement, recipe, tutorial, system)

### Window and FPS Controls

- Select the screen mode (windowed, borderless, or fullscreen)
- Select VSync (off, on, or adaptive)
- Limit FPS while the window is unfocused
- Limit FPS while the window is minimized
- Limit FPS on menu screens

### Settings Screen and Controls

- Extra categories: Animations, Particles, Sky & Clouds, Weather & Fog, Rendering & Optimization, HUD & Information, and Screen & Controls
- Switch between the new GUI (default) and the original Celeritas GUI independently of the search engine
- Collapsible HUD color settings, dimension fog, and per-mod particle controls in the new GUI; collapsed settings remain searchable
- Reese's Sodium Options GUI adapted for Celeritas, with a wide layout, mod icons/version labels, scrolling tabs, and tooltips
- Search settings
- Keep search results in their original mod pages and cycle through ranked results with `Enter` / `Shift+Enter` or `Tab` / `Shift+Tab`
- Use RSO search by default, or switch to Celeritas's built-in search when available
- Per-option Undo and Reset to Default buttons, with separate visibility settings
- Display the number of search results
- Focus the search field with `Ctrl+F`
- Clear the search with `Esc` or the clear button
- Hold `Shift` and scroll over a slider row to adjust its value by the configured step


## Credits

- FlashyReese — Creator of Sodium Extra and Reese's Sodium Options
- dima_dencep — Creator of Rubidium/Embeddium Extra
- Txni — Creator of Sodium Extras
- anviaan — Creator of Sodium Extra Information
- FxMorin — Creator of MoreCulling
- GTNHteam — Creator of Angelica
- Embeddedt — Creator of Celeritas and Embeddium
- Everyone who provided translation keys
- Claude — Development assistance
