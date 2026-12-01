# NX Moonlight

[NX Redux Mobile](https://github.com/nx-redux/nx-mobile) with [Moonlight](https://github.com/moonlight-stream/moonlight-android) built in: stream games from your own PC (Sunshine or NVIDIA GameStream) through NX Redux's own menus, lists, dialogs and settings. Only the video stream is Moonlight's own screen. The app installs as `com.nxredux.moonlight`, beside the original NX Redux Mobile, with its own data and its own update feed.

## NX Redux Mobile

NX Redux for Android phones, tablets and Android handhelds. The same pick-up-and-play retro launcher as the [NX Redux](https://github.com/nx-redux/nx-handheld) handheld firmware: pick up, pick a game, play. The app uses the handheld's `Roms/`, `Bios/` and `Collections/` folders, so one library works on both, and [Device Sync](https://nxredux.com/mobile/device-sync/) carries games, saves and save states between a phone and an NX Redux handheld.

📖 **User documentation: [nxredux.com/mobile](https://nxredux.com/mobile/getting-started/)**: setup, guides for every feature, each emulator, and the settings, illustrated with screenshots from the app.


## Moonlight

**Tools → Moonlight** lists the PCs Moonlight finds on your network. Add one by address, pair it with the PIN the app shows (Sunshine: web UI → PIN), wake it, see its details, test the network, remove it. A PC opens its apps with their box art: start, resume, quit, hide. Pad and touch both drive it.

**Settings → Moonlight** holds every Moonlight option (video, audio, gamepad, input, on-screen controls, host, interface, advanced) as NX rows over the preferences Moonlight's engine reads. The resolution and frame rate lists follow your display and decoders, and a new resolution or frame rate resets the bitrate, as in Moonlight.

**The bottom screen.** While a stream runs, a handheld's second screen (Settings → Second screen on), or the lower half of a half-folded phone, becomes a trackpad with Left, Middle and Right buttons under it, and a Keys tab of keyboard buttons and macros. The stream's own screen then touches the PC directly, with native multi-touch (Sunshine; a PC without touch support gets the mouse). Make the buttons in **Tools → Moonlight → Bottom screen** (or Settings → Moonlight → Keys and macros): a label, then keys such as `Ctrl+Shift+Esc`, or a macro such as `down:Shift, "hello", 250ms, click` (Y on that page explains the words). Settings → Moonlight → Bottom screen holds the trackpad's speed, tapping and scrolling direction, and Input → Native touch turns native touch off. With the on-screen controller on, a half-folded phone hides it for the panel.

Where it lives:

- `moonlight/`: moonlight-android 12.2 as an Android library, its screens removed (`moonlight/UPSTREAM.md` lists what differs). `Game`, the stream, is the one activity kept.
- `shared/.../moonlight/`: `MoonlightController` and `MoonlightSettings`, the contract the UI talks to. `ui/MoonlightScreen*.kt` are the NX screens.
- `androidApp/.../moonlight/`: `AndroidMoonlight` and `AndroidMoonlightSettings`, the engine behind that contract.
- `tools/mock-sunshine/`: a fake host (pairing, app list, box art) to try the app on an emulator without a gaming PC.

## Build

1. `git clone --recurse-submodules` this repo.
2. Install JDK 21 and, with `sdkmanager`, `platforms;android-37.0`, `build-tools;37.0.0` and `ndk;29.0.14206865`; put the SDK path in `local.properties` as `sdk.dir=...`.
3. Get the emulator cores into `androidApp/src/main/jniLibs/arm64-v8a/`: build them (`gmake -C cores all`, see `cores/README.md`), or unzip `lib/arm64-v8a/` and `assets/system/` from an NX Redux Mobile release APK into that folder and `androidApp/src/main/assets/system/`.
4. `./gradlew :androidApp:assembleGithubDebug`, then install `androidApp/build/outputs/apk/github/debug/androidApp-github-debug.apk`.

## Requirements

- Android 8.0 or later, on a 64-bit ARM (arm64) device.
- Your own games and, for the consoles that need them, BIOS files. The app ships none.

Build it as above, or take the APK from this fork's [Releases](https://github.com/raphasouthall/nx-moonlight/releases). For the original app's setup guide, see [Getting Started](https://nxredux.com/mobile/getting-started/).

## What's in it

Every feature has its own page on [nxredux.com](https://nxredux.com/mobile/getting-started/);
this list is the map, not the manual.

- A tabbed [main menu](https://nxredux.com/mobile/main-menu/) (Home, Consoles, Collections, Tools) in List, Grid, Carousel or Backdrop [layouts](https://nxredux.com/mobile/layouts/), with [search](https://nxredux.com/mobile/main-menu/#search), an on-screen pad, and any Android controller.
- [Emulators](https://nxredux.com/mobile/emulators/) from the Game Boy to the Dreamcast, Nintendo 3DS and Wii & GameCube, with an [in-game menu](https://nxredux.com/mobile/in-game-menu/) for save states, options, shaders and [cheats](https://nxredux.com/mobile/cheats/).
- [Netplay](https://nxredux.com/mobile/netplay/) with another phone or a handheld, and [local multiplayer](https://nxredux.com/mobile/multiplayer/) for up to four controllers.
- [RetroAchievements](https://nxredux.com/mobile/retroachievements/) (offline unlocks, synced later), [artwork](https://nxredux.com/mobile/artwork/), a [Game Switcher](https://nxredux.com/mobile/game-switcher/) and a [Game Tracker](https://nxredux.com/mobile/game-tracker/).
- Use it as your phone's [home screen](https://nxredux.com/mobile/launcher/), with your Android games beside the rest, and [foldables](https://nxredux.com/mobile/foldables/) get Flex mode.

## Supported consoles

Every emulator is built from source with our patches (`cores/`). Where a console has two, the first is the default and the
other is chosen per console or per game. BIOS files go in `Bios/`; [each emulator's page](https://nxredux.com/mobile/emulators/)
lists the file names.

| Console | Emulator | BIOS |
| :--- | :--- | :--- |
| **Nintendo 3DS** | [Azahar](https://github.com/azahar-emu/azahar) | None (decrypted games) |
| **Nintendo Wii** | [Dolphin](https://github.com/libretro/dolphin) | None |
| **Nintendo GameCube** | [Dolphin](https://github.com/libretro/dolphin) | None |
| **Nintendo DS** | [melonDS DS](https://github.com/JesseTG/melonds-ds) | Optional (free one built in) |
| **Nintendo 64** | [Mupen64Plus-Next](https://github.com/libretro/mupen64plus-libretro-nx) | None |
| **Game Boy Advance** | [gpSP](https://github.com/libretro/gpsp), [mGBA](https://github.com/libretro/mgba) | Optional (open one built in) |
| **Game Boy / Game Boy Color** | [Gambatte](https://github.com/libretro/gambatte-libretro) | None |
| **Super Game Boy** | [mGBA](https://github.com/libretro/mgba) | None |
| **Super Nintendo** | [Snes9x](https://github.com/libretro/snes9x), [Supafaust](https://github.com/libretro/supafaust) | None |
| **NES / Famicom** | [FCEUmm](https://github.com/libretro/libretro-fceumm) | None |
| **Famicom Disk System** | [FCEUmm](https://github.com/libretro/libretro-fceumm) | Required |
| **Virtual Boy** | [Beetle VB](https://github.com/libretro/beetle-vb-libretro) | None |
| **Pokémon mini** | [PokeMini](https://github.com/libretro/PokeMini) | Optional (free one built in) |
| **PlayStation 2** | [ARMSX2](https://github.com/ARMSX2/ARMSX2) | Required |
| **PlayStation Portable** | [PPSSPP](https://github.com/hrydgard/ppsspp) | None |
| **PlayStation** | [PCSX-ReARMed](https://github.com/libretro/pcsx_rearmed), [SwanStation](https://github.com/libretro/swanstation) | Optional on PCSX-ReARMed, required on SwanStation |
| **Sega Dreamcast** | [Flycast](https://github.com/flyinghead/flycast) | Required |
| **Arcade (NAOMI / Atomiswave)** | [Flycast](https://github.com/flyinghead/flycast) | In the set |
| **Arcade** | [FinalBurn Neo](https://github.com/libretro/FBNeo) | In the set |
| **Sega Genesis / Mega Drive** | [PicoDrive](https://github.com/irixxxx/picodrive), [Genesis Plus GX](https://github.com/libretro/Genesis-Plus-GX) | None |
| **Sega CD / Mega CD** | [PicoDrive](https://github.com/irixxxx/picodrive), [Genesis Plus GX](https://github.com/libretro/Genesis-Plus-GX) | Required |
| **Sega 32X** | [PicoDrive](https://github.com/irixxxx/picodrive) | None |
| **Sega Master System / Game Gear / SG-1000** | [PicoDrive](https://github.com/irixxxx/picodrive), [Genesis Plus GX](https://github.com/libretro/Genesis-Plus-GX) | None |
| **TurboGrafx-16 / PC Engine** | [Beetle PCE Fast](https://github.com/libretro/beetle-pce-fast-libretro) | CD games only |
| **Neo Geo Pocket / Color** | [RACE](https://github.com/libretro/race) | None |
| **WonderSwan / Color** | [Beetle WonderSwan](https://github.com/libretro/beetle-wswan-libretro) | None |
| **Atari 2600** | [Stella 2014](https://github.com/libretro/stella2014-libretro) | None |
| **Atari 5200** | [a5200](https://github.com/libretro/a5200) | Optional (Altirra OS built in) |
| **Atari 7800** | [ProSystem](https://github.com/libretro/prosystem-libretro) | Optional |
| **Atari Lynx** | [Handy](https://github.com/libretro/libretro-handy) | Required |
| **ColecoVision** | [Gearcoleco](https://github.com/drhelius/Gearcoleco) | Required |
| **PICO-8** | [fake-08](https://github.com/jtothebell/fake-08) | None |
| **Doom** | [PrBoom](https://github.com/libretro/libretro-prboom) | Bundled (your own IWADs) |

## AI-assisted development

NX Redux Mobile is developed with the help of [Claude](https://claude.ai), Anthropic's AI model. The maintainer's own contributions are written by Claude from the maintainer's requirements and feedback, then tested on real devices and reviewed before shipping. This does not cover the bundled emulators, the LibretroDroid code the runner is built on, or other people's work. Full details on the [disclaimer page](https://nxredux.com/reference/disclaimer/).

## Credits

- [Filippo Scognamiglio](https://github.com/Swordfish90) for [LibretroDroid](https://github.com/Swordfish90/LibretroDroid), the libretro frontend the runner in `libretrodroid/` is forked from.
- [Cameron Gutman](https://github.com/cgutman), [Moonlight](https://moonlight-stream.org) and its contributors for [moonlight-android](https://github.com/moonlight-stream/moonlight-android) and moonlight-common-c, and [LizardByte](https://github.com/LizardByte/Sunshine) for Sunshine, the host it streams from.
- The authors of every emulator core the app runs (licences on [nxredux.com/reference/licenses](https://nxredux.com/reference/licenses/)), and [RetroAchievements](https://retroachievements.org/) / [rcheevos](https://github.com/RetroAchievements/rcheevos) for the achievements ecosystem.
- [Kenney](https://kenney.nl/assets/input-prompts) for the PlayStation button symbols, and [GameTDB](https://www.gametdb.com) for the Wii controller database.
- Full list: [nxredux.com/reference/credits](https://nxredux.com/reference/credits/).

## License

Licensed under **GNU GPL v3.0**. See the [LICENSE](LICENSE) file, and [LICENSES/](LICENSES) and [THIRD_PARTY_ART.md](THIRD_PARTY_ART.md) for third-party terms.
