# NEXORA — See the game differently.

A cosmetic and informational client mod for Minecraft Java 1.21.11 (Fabric) and 1.8.9 (Forge). No combat automation,
reach, movement changes, packet manipulation or anti-cheat bypasses. Some servers restrict client
mods (including CPS or keystroke displays), so check a server's rules before using it there.

## Supported versions
| Minecraft | Loader | Folder | Java to run | State |
|---|---|---|---|---|
| 1.21.11 | Fabric | `platforms/fabric-1.21.11` | 21 | Source complete, **not yet built or run** |
| 1.8.9 | Forge 11.15.1.2318 | `platforms/forge-1.8.9` | 8 | Source complete, **not yet built or run** |
| Any other version | | | | **Not supported.** No code for it yet |

The shared core (`core/`) compiles as Java 8 and passes 239 headless checks, run on Java 21 with a
modern Gson. It has not been run on a Java 8 runtime or inside either game. `tools/check_gson.py`
also looks for a list of Gson calls newer than the 2.2.4 that 1.8.9 ships (a list check, not a full proof).

The images in `docs/preview/` come from a desktop (Java2D) renderer running the real GUI code with
made-up game data. **They are not in-game screenshots.** Expect the first real builds to need fixes
in the version-specific folders.

## Build
Each version is its own Gradle project. First builds need internet access.

| Target | JDKs needed | Command (run inside the folder) | Jar |
|---|---|---|---|
| 1.21.11 | 21 | `./gradlew build` | `build/libs/nexora-fabric-1.21.11-0.1.0.jar` |
| 1.8.9 | 17 to run Gradle, plus 8 installed | `./gradlew build` | `build/libs/nexora-forge-1.8.9-0.1.0.jar` |

On Windows use `gradlew.bat build`. Don't install a `-sources` jar.
For 1.21.11 you also need Fabric Loader 0.18.1+ and Fabric API; 1.8.9 needs only Forge.

No local Java? Push this folder to GitHub; `.github/workflows/build.yml` builds both targets
separately and attaches each jar that succeeds.

Core tests without Minecraft: `GSON_JAR=/path/to/gson.jar tools/verify.sh`

## Differences on 1.8.9
| Area | 1.8.9 behaviour |
|---|---|
| Font | Vanilla Minecraft font (no TTF provider) |
| Background blur | Not available; the switch is hidden |
| Keybinds | LWJGL 2 codes are translated (`LegacyKeys`) so configs store the same codes on both versions |
| Particles | Redstone dust effects added client-side; not limited by the Particles video setting |
| Swords | Detected by item class instead of item tag |
| Skins | Player's loaded skin texture, 64x64 layout |

## Adding another version
Create `platforms/<loader>-<version>/` with its own build, add `core/src/main/java` as a source folder,
and implement `Platform` and `Canvas`, then wire input, tick, HUD, attack and particle events as in an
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
| Sky | Aurora/colour overlay that fades in as you look up | Vanilla sky is not recoloured. Overlay can cover terrain |
| Sun Rays, Mist | Screen overlays | Not depth-aware, not tied to the real sun |
| Bloom | Screen-edge glow and HUD halo | No bloom shader |
| Clouds, Rain | Client-side particles near you | Vanilla clouds and weather are unchanged |
| Glow | Particle aura on **your own** character | No entity outlines (could reveal players through walls) |
| Blade Cosmetics | Swing trail while holding a sword | Item model and texture are unchanged |
| Hit Effects, Hit Marker | Fire when you attack a living entity | Not proof the server accepted damage |
| Kill Effect | Fires when a target you attacked within 5 s dies | Cannot tell who landed the final blow |
| Ping | Latency from the server's player list | Updates only as often as the server sends it |
| Friends | Local name list; "online" means on your current server | No global presence. Heads only for players on the server |
| Skin | Flat front view, outer-layer preview, copy name | Does not change or upload skins |
| Language | Navigation and main interface labels in English, Spanish, Russian | Module names/descriptions, most setting names and some messages stay English |

Particle effects follow Minecraft's Particles video setting and are mainly visible nearby.
World effects use vanilla particles and no mixins are used: less visual control, fewer things
that can break between versions. In-game performance has not been measured.

On 1.8.9, input comes from Forge events. On 1.21.11, keyboard and mouse are observed by chaining LWJGL (GLFW) callbacks *after* Minecraft's own, rather
than Fabric's key-binding API, so NEXORA's keybinds live in its own profiles (they do not appear in
Minecraft's Controls menu and are not checked for conflicts with it).

## In-game test checklist (run on each version)
1. Game reaches the title screen; log shows `NEXORA initialised`.
2. Right Shift opens and closes the window. Try several GUI Scale values, then resize the window.
3. Text is aligned and fits its boxes (Inter on 1.21.11, vanilla font on 1.8.9). Scroll a long page: content stays clipped inside the window
   (if not, check that version's `McCanvas.pushClip`).
4. Click each navigation item, a switch, slider, choice, colour picker, keybind and search result.
5. HUD: hold W/A/S/D and both mouse buttons; compare CPS while clicking.
6. HUD editor: move and resize, restart the game, confirm positions return.
7. Skin page and player heads show correct textures, with wide and slim models.
8. Turn on each effect one at a time. Test blur (1.21.11 only) and UI sounds.
9. Create, load and delete a profile. Compare FPS with all modules off and on.

## Layout
    core/src/main/java/dev/nexora/core/   shared, Java 8, no Minecraft imports
        (root)  modules, settings, themes, config, search, languages, key codes
        gui/    Canvas, Widgets, NexoraScreen (all pages), Icons
        hud/    HUD elements, renderer, editor
        fx/     world and screen effects, elimination tracking
    core/src/test/                        headless tests
    platforms/fabric-1.21.11/             entry point, drawing, input, game data
    platforms/forge-1.8.9/                the same for 1.8.9
    tools/                                desktop preview renderer, Gson check, verify.sh

Bundled font (1.21.11): Inter, SIL Open Font License; see the `INTER-LICENSE.txt` beside it.
