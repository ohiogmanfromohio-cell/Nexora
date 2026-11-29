# NEXORA — See the game differently.

A cosmetic and informational client mod for Minecraft Java 1.21.11 (Fabric) and 1.8.9 (Forge). No combat automation,
reach, movement changes, packet manipulation or anti-cheat bypasses. Some servers restrict client
mods (including CPS or keystroke displays), so check a server's rules before using it there.

## Supported versions
| Minecraft | Loader | Folder | Java to run | State of 0.3.0 |
|---|---|---|---|---|
| 1.21.11 | Fabric | `platforms/fabric-1.21.11` | 21 | **0.3.0 not yet built or tested in game** (0.2.0 built) |
| 1.8.9 | Forge 11.15.1.2318 | `platforms/forge-1.8.9` | 8 | **0.3.0 not yet built or tested in game** (0.2.0 built) |
| Any other version | | | | **Not supported.** No code for it yet |

The shared core (`core/`) compiles as Java 8 and passes 389 headless checks, run on Java 21 with a
modern Gson. `tools/check_gson.py` looks for Gson calls newer than the 2.2.4 that 1.8.9 ships (a list
check, not a full proof). `tools/check_assets.py` checks that the font is one Minecraft can load.

The images in `docs/preview/` come from a desktop renderer running the real core code with made-up
game data. **They are not in-game screenshots.** The `world-*` images use a rough software projection
with flat ground and no textures, so they only show shape and placement.

## New in 0.3.0
- The motion trail, aura, sword swing, hit and kill effects no longer use Minecraft particles. NEXORA
  draws its own smooth shapes, animated every frame.
- Crypto Coins: spinning 3D Bitcoin and Litecoin coins that orbit your character, with count, size,
  distance, height and speed settings. Kill Effect also has a "Coin Shower" style.
- Refreshed menu: lightning bolt logo (also the mod icon), larger tagline, welcome banner,
  clearer selected page and enabled modules.
- 1.8.9 now draws NEXORA's text in the Inter font, sharp at each size, instead of the scaled game font.

First-person view hides or shrinks whatever is very close to the camera. Press F5 to see the coins,
aura and trail around your character. Vanilla Minecraft's own particles (blocks, potions and so on)
are unchanged.

## New in 0.2.0
- Fixed: every letter showed as a box on 1.21.11 (the bundled font was in a format Minecraft cannot read).
- Bloom dims in the dark ("Night strength"); screen-edge glow is now a separate switch, off by default.
- Aurora, sun rays, mist, jump circles and drifting shapes are drawn in the world, behind terrain.
- Weather: Minecraft's own rain or snow, in any biome.
- Turn Off Clouds replaces the particle clouds. The old Clouds and Rain modules are gone.
- FPS Boost (Potato Mode).
- Crosshair page: 12 ready-made crosshairs and 3 slots you draw yourself.

## Build
Each version is its own Gradle project. First builds need internet access.

| Target | JDKs needed | Command (run inside the folder) | Jar |
|---|---|---|---|
| 1.21.11 | 21 | `./gradlew build` | `build/libs/nexora-fabric-1.21.11-0.3.0.jar` |
| 1.8.9 | 17 to run Gradle, plus 8 installed | `./gradlew build` | `build/libs/nexora-forge-1.8.9-0.3.0.jar` |

On Windows use `gradlew.bat build`. Don't install a `-sources` jar.
For 1.21.11 you also need Fabric Loader 0.18.1+ and Fabric API; 1.8.9 needs only Forge.

No local Java? Push this folder to GitHub; `.github/workflows/build.yml` builds both targets
separately and attaches each jar that succeeds.

Core tests without Minecraft: `GSON_JAR=/path/to/gson.jar tools/verify.sh`

## Differences on 1.8.9
| Area | 1.8.9 behaviour |
|---|---|
| Font | Inter, rasterised by NEXORA; the game font is the fallback and covers other characters |
| Background blur | Not available; the switch is hidden |
| Keybinds | LWJGL 2 codes are translated (`LegacyKeys`) so configs store the same codes on both versions |
| FPS Boost | No entity shadow switch |
| Crosshair | No attack cooldown bar (1.8.9 has no cooldown) |
| Swords | Detected by item class instead of item tag |
| Skins | Player's loaded skin texture, 64x64 layout |

## Adding another version
Create `platforms/<loader>-<version>/` with its own build, add `core/src/main/java` as a source folder,
and implement `Platform` and `Canvas`, then wire input, tick, HUD, attack and world-render events as in an
existing adapter. Keep `core/` at Java 8 and free of Minecraft imports. Build and test it in game
before listing it as supported.

## Controls
- **Right Shift**: open or close NEXORA (in a world)
- **Right Ctrl**: HUD editor. Drag to move, drag the corner square to resize, arrow keys nudge
- Module keybinds: on each module card or in Settings. Esc/Delete/Backspace clears one

Both main keys can be changed in Settings. Config lives in `config/nexora/`; changes auto-save.
An unreadable file is copied to `*.broken` and defaults are used.

## How some features really work
| Feature | What you get | Not included |
|---|---|---|
| Aurora Sky | Curtains in the world's sky, hidden behind terrain; stronger at night | Vanilla sky colour is unchanged. Not tested with shader packs |
| Sun Rays | Beams around the real sun position, hidden at night | Not volumetric light; no shadows |
| Mist | Soft haze rings around you at ground level | Not true volumetric fog |
| Weather | Vanilla rain/snow textures, stops at roofs; hides real rain while on | No sound or splashes; snow does not settle; world and biomes unchanged |
| Turn Off Clouds | Sets Minecraft's own Clouds option to Off, then restores it | |
| FPS Boost | Lowers render distance (never raises it), particles, graphics, smooth lighting, clouds; entity shadows on 1.21.11 only; can pause NEXORA effects | No FPS gain is promised; it has not been measured |
| Crosshair | Replaces the vanilla crosshair in first person; 1.21.11 redraws the cooldown bar | Does not invert colours like vanilla. On 1.21.11 the cooldown bar is NEXORA's own, without the "ready" target icon |
| Bloom | HUD halo and optional screen-edge glow, dimmed by the light around you | No bloom shader |
| Jump Circles, Drift | Smooth shapes in the world | |
| Motion Trail, Hit Effects, Kill Effect | Smooth shapes in the world, hidden behind terrain | |
| Crypto Coins | 3D coins around your own character, drawn only on your screen | Other players cannot see them. Decoration only; no real currency |
| Glow | Orbs, rings or helix on **your own** character | No entity outlines (could reveal players through walls) |
| Blade Cosmetics | Swing trail while holding a sword | Item model and texture are unchanged |
| Hit Effects, Hit Marker | Fire when you attack a living entity | Not proof the server accepted damage |
| Kill Effect | Fires when a target you attacked within 5 s dies | Cannot tell who landed the final blow |
| Ping | Latency from the server's player list | Updates only as often as the server sends it |
| Friends | Local name list; "online" means on your current server | No global presence. Heads only for players on the server |
| Skin | Flat front view, outer-layer preview, copy name | Does not change or upload skins |
| Language | Navigation and main interface labels in English, Spanish, Russian | Module names/descriptions, most setting names and some messages stay English |

While FPS Boost or Turn Off Clouds is on, your own video values are saved in
`config/nexora/video-backup.json` and restored when you switch the feature off. Switch them off before
removing the mod. While on, they override the matching options in Minecraft's video settings.

No mixins are used. In-game performance has not been measured.

On 1.8.9, input comes from Forge events. On 1.21.11, keyboard and mouse are observed by chaining LWJGL (GLFW) callbacks *after* Minecraft's own, rather
than Fabric's key-binding API, so NEXORA's keybinds live in its own profiles (they do not appear in
Minecraft's Controls menu and are not checked for conflicts with it).

## In-game test checklist (run on each version)
1. Game reaches the title screen; log shows `NEXORA initialised`.
2. Right Shift opens and closes the window. Try several GUI Scale values, then resize the window.
3. Text is aligned and fits its boxes (Inter on both versions; on 1.8.9 check small HUD labels such as CPS). Scroll a long page: content stays clipped inside the window
   (if not, check that version's `McCanvas.pushClip`).
4. Click each navigation item, a switch, slider, choice, colour picker, keybind and search result.
5. HUD: hold W/A/S/D and both mouse buttons; compare CPS while clicking.
6. HUD editor: move and resize, restart the game, confirm positions return.
7. Skin page and player heads show correct textures, with wide and slim models.
8. Turn on each effect one at a time. Test blur (1.21.11 only) and UI sounds.
   - Aurora, sun rays, mist: look behind a hill or from indoors; terrain should hide them. Turn around: they stay put.
   - Weather: try Rain and Snow, walk under a roof, then switch it off and check real weather returns.
   - Coins, aura, trail: check in first person and with F5, both ways round. Walk behind a wall: it should hide them.
   - Hit and Kill effects: try each style, including Coin Shower.
   - FPS Boost: note your video settings, switch it on and off, and confirm they come back. Repeat with a restart in between.
   - Crosshair: pick a preset, draw one, try F5 third person (no custom crosshair), then switch it off.
   - Compare the HUD glow at noon and at night.
9. Create, load and delete a profile. Compare FPS with all modules off and on.

## Layout
    core/src/main/java/dev/nexora/core/   shared, Java 8, no Minecraft imports
        (root)  modules, settings, themes, config, search, languages, key codes
        gui/    Canvas, Widgets, NexoraScreen (all pages), Icons
        hud/    HUD elements, renderer, editor
        fx/     world, body, coin and screen effects, elimination tracking
    core/src/test/                        headless tests
    platforms/fabric-1.21.11/             entry point, drawing, input, game data
    platforms/forge-1.8.9/                the same for 1.8.9
    tools/                                desktop preview renderer, Gson check, verify.sh

Bundled font (both versions): Inter, SIL Open Font License; see the `INTER-LICENSE.txt` beside it.
