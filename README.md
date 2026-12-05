<p align="center">
  <img src=".github/readme/hero.png" width="100%" alt="NX Redux Mobile. Emulators built in. Just add games. No RetroArch tinkering, no extra emulator apps to install: play solo or together, out of the box. For Android 8.0 and later, shown on a Galaxy Z Fold with Home above the on-screen pad">
</p>

<p align="center">
  The Android version of <a href="https://github.com/nx-redux/nx-handheld">NX Redux</a>, the pick-up-and-play front end for TrimUI handhelds.<br>
  Guides for every feature: <b><a href="https://nxredux.com/mobile/getting-started/">nxredux.com</a></b>
</p>

## Play in minutes, without configuring emulators

No frontend wiring, no RetroArch cores to hunt down, and no separate emulator apps. Everything is built in and ready out of the box.

<table>
  <tr>
    <td width="33%" valign="top"><b>①&nbsp; Download one app</b><br>All 40 systems, from NES to PS2, Saturn, GameCube, Wii, Wii U and 3DS, are inside one APK.</td>
    <td width="33%" valign="top"><b>②&nbsp; Point to your ROMs folder</b><br>Pick your existing folder. It's scanned in place, without moving or renaming files.</td>
    <td width="33%" valign="top"><b>③&nbsp; Start playing</b><br>Per-console pad skins, controllers, local multiplayer, shaders and auto-save already work.</td>
  </tr>
</table>

## Play together in the same room: no internet, no accounts

Every console connects the way its games expect: one-copy Download Play, Wii U online races on local Wi-Fi, link cables, rollback netplay and four-controller couch co-op.

<table>
  <tr>
    <td width="33%" valign="top"><sub>DS · 3DS</sub><br><b><a href="https://nxredux.com/mobile/local-wireless/#ds-download-play">One copy with Download Play</a></b><br>Only one person owns Mario Party DS or Mario Kart 7? Friends join nearby with no game file, BIOS or system files on their phone.</td>
    <td width="33%" valign="top"><sub>DS · 3DS · PSP</sub><br><b><a href="https://nxredux.com/mobile/local-wireless/">Console local wireless</a></b><br>Games meet inside their own wireless or ad hoc menus over Wi-Fi, one phone's hotspot or a direct USB-C cable.</td>
    <td width="33%" valign="top"><sub>Wii U</sub><br><b><a href="https://nxredux.com/mobile/emulators/wii-u/#local-online">Wii U Local Online</a></b><br>Play Mario Kart 8's Worldwide, Regional and Friends modes across phones on the same Wi-Fi. One phone runs the server automatically.</td>
  </tr>
  <tr>
    <td width="33%" valign="top"><sub>Lockstep & Rollback</sub><br><b><a href="https://nxredux.com/mobile/netplay/">Console netplay</a></b><br>Press Y to host or join another phone or a TrimUI handheld: lockstep from NES to GameCube and Wii, plus Dreamcast GGPO rollback.</td>
    <td width="33%" valign="top"><sub>GB · GBC · GBA</sub><br><b><a href="https://nxredux.com/mobile/netplay/#cable-link-over-wi-fi">Game Boy & GBA link cables</a></b><br>Trade and battle over Wi-Fi or a USB-C cable, or run any two-player GBA cable game between two phones with Cable Link.</td>
    <td width="33%" valign="top"><sub>Up to 4 controllers</sub><br><b><a href="https://nxredux.com/mobile/multiplayer/">Couch co-op on one screen</a></b><br>Stand the phone up or plug into a TV, and press a button on each Bluetooth or USB controller to join, each with its own rumble.</td>
  </tr>
</table>

## Built for hinges and second screens

<p align="center">
  <img src=".github/readme/foldable.webp" width="720" alt="Mario Kart 7 split across two screens: on a half-folded phone, and on a dual-screen Android handheld">
</p>

One rule everywhere: the bottom screen is where you act, and the top screen shows you things.

Half-fold a phone like a real handheld, play on a dual-screen Android console, or plug in a USB-C display, and everything splits into place by itself. DS, 3DS and Wii U games get a screen each. Other games get a panel with your play time, achievements and save states.

[Foldables & Large Screens](https://nxredux.com/mobile/foldables/) · [Dual Screens & External Displays](https://nxredux.com/mobile/dual-screen/)


## What comes built in

- **Resume any game:** dinner's ready? Just quit. Your game saves itself, and Home brings it back right where you left off.
- **A pad skin for every console:** no controller? No problem. The on-screen pad is a handheld shell made for each console, with every button movable and resizable.
- **Achievements, even offline:** earn RetroAchievements on flights or commutes. Unlocks queue up and sync the next time you're online. Save states, cheats and shaders are in the same menu.
- **Kids Mode:** handing the phone over? Games open only during the play times a parent sets, and everything else stays behind a PIN.
- **Sync your devices:** start on a TrimUI handheld and continue on your phone. [Device Sync](https://nxredux.com/mobile/device-sync/) moves saves, save states and optionally ROMs over local Wi-Fi, with no cloud account.
- **Cheats, no computer needed:** download a game's cheats in the app and switch them on mid-game.
- **Artwork and 5 layouts:** get box art and screenshots for a whole system in one go, then pick Carousel, Grid, List, Backdrop or Minimal for each tab.
- **Track your play time:** total time, average session and play count for every game, plus your monthly highlights on Home.
- **Your phone's home screen:** make NX Redux your Android home screen, with your Android games and apps beside your retro library.

## Requirements

- Android 8.0 or later, on a 64-bit ARM (arm64) device.
- Your own games and, for the consoles that need them, BIOS files. The app ships none.

Download the APK from [Releases](https://github.com/nx-redux/nx-mobile/releases/latest) and see [Getting Started](https://nxredux.com/mobile/getting-started/).

## Supported consoles

Every emulator is built from source with our patches (`cores/`). Where a console has two, the first is the default and the
other is chosen per console or per game. BIOS files go in `Bios/`; [each emulator's page](https://nxredux.com/mobile/emulators/)
lists the file names.

|  | Console | Emulator | BIOS |
| :---: | :--- | :--- | :--- |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/wiiu-dark.svg"><img src=".github/readme/logos/wiiu-light.svg" width="120" height="40" alt="Nintendo Wii U"></picture> | **Nintendo Wii U** | [Cemu](https://github.com/WizzardSK/cemu-libretro) | None (Vulkan GPU and a fast phone needed) |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/3ds-dark.svg"><img src=".github/readme/logos/3ds-light.svg" width="120" height="40" alt="Nintendo 3DS"></picture> | **Nintendo 3DS** | [Azahar](https://github.com/azahar-emu/azahar) | None (decrypted games) |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/wii-dark.svg"><img src=".github/readme/logos/wii-light.svg" width="120" height="40" alt="Nintendo Wii"></picture> | **Nintendo Wii** | [Dolphin](https://github.com/libretro/dolphin) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/gc-dark.svg"><img src=".github/readme/logos/gc-light.svg" width="120" height="40" alt="Nintendo GameCube"></picture> | **Nintendo GameCube** | [Dolphin](https://github.com/libretro/dolphin) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/nds-dark.svg"><img src=".github/readme/logos/nds-light.svg" width="120" height="40" alt="Nintendo DS"></picture> | **Nintendo DS** | [melonDS DS](https://github.com/JesseTG/melonds-ds) | Optional (free one built in) |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/n64-dark.svg"><img src=".github/readme/logos/n64-light.svg" width="120" height="40" alt="Nintendo 64"></picture> | **Nintendo 64** | [Mupen64Plus-Next](https://github.com/libretro/mupen64plus-libretro-nx) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/gba-dark.svg"><img src=".github/readme/logos/gba-light.svg" width="120" height="40" alt="Game Boy Advance"></picture> | **Game Boy Advance** | [gpSP](https://github.com/libretro/gpsp), [mGBA](https://github.com/libretro/mgba) | Optional (open one built in) |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/gbc-dark.svg"><img src=".github/readme/logos/gbc-light.svg" width="120" height="40" alt="Game Boy / Game Boy Color"></picture> | **Game Boy / Game Boy Color** | [Gambatte](https://github.com/libretro/gambatte-libretro) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/sgb-dark.svg"><img src=".github/readme/logos/sgb-light.svg" width="120" height="40" alt="Super Game Boy"></picture> | **Super Game Boy** | [mGBA](https://github.com/libretro/mgba) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/sfc-dark.svg"><img src=".github/readme/logos/sfc-light.svg" width="120" height="40" alt="Super Nintendo"></picture> | **Super Nintendo** | [Snes9x](https://github.com/libretro/snes9x), [Supafaust](https://github.com/libretro/supafaust) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/fc-dark.svg"><img src=".github/readme/logos/fc-light.svg" width="120" height="40" alt="NES / Famicom"></picture> | **NES / Famicom** | [FCEUmm](https://github.com/libretro/libretro-fceumm) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/fds-dark.svg"><img src=".github/readme/logos/fds-light.svg" width="120" height="40" alt="Famicom Disk System"></picture> | **Famicom Disk System** | [FCEUmm](https://github.com/libretro/libretro-fceumm) | Required |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/vb-dark.svg"><img src=".github/readme/logos/vb-light.svg" width="120" height="40" alt="Virtual Boy"></picture> | **Virtual Boy** | [Beetle VB](https://github.com/libretro/beetle-vb-libretro) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/pkm-dark.svg"><img src=".github/readme/logos/pkm-light.svg" width="120" height="40" alt="Pokémon mini"></picture> | **Pokémon mini** | [PokeMini](https://github.com/libretro/PokeMini) | Optional (free one built in) |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/ps2-dark.svg"><img src=".github/readme/logos/ps2-light.svg" width="120" height="40" alt="PlayStation 2"></picture> | **PlayStation 2** | [ARMSX2](https://github.com/ARMSX2/ARMSX2) | Required |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/psp-dark.svg"><img src=".github/readme/logos/psp-light.svg" width="120" height="40" alt="PlayStation Portable"></picture> | **PlayStation Portable** | [PPSSPP](https://github.com/hrydgard/ppsspp) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/ps-dark.svg"><img src=".github/readme/logos/ps-light.svg" width="120" height="40" alt="PlayStation"></picture> | **PlayStation** | [PCSX-ReARMed](https://github.com/libretro/pcsx_rearmed), [SwanStation](https://github.com/libretro/swanstation) | Optional on PCSX-ReARMed, required on SwanStation |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/dc-dark.svg"><img src=".github/readme/logos/dc-light.svg" width="120" height="40" alt="Sega Dreamcast"></picture> | **Sega Dreamcast** | [Flycast](https://github.com/flyinghead/flycast) | Recommended (built-in one for most games) |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/dc-dark.svg"><img src=".github/readme/logos/dc-light.svg" width="120" height="40" alt="Arcade (NAOMI / Atomiswave)"></picture> | **Arcade (NAOMI / Atomiswave)** | [Flycast](https://github.com/flyinghead/flycast) | Board BIOS zip required |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/saturn-dark.svg"><img src=".github/readme/logos/saturn-light.svg" width="120" height="40" alt="Sega Saturn"></picture> | **Sega Saturn** | [YabaSanshiro](https://github.com/libretro/yabause) | Recommended (built-in one for most games) |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/fbn-dark.svg"><img src=".github/readme/logos/fbn-light.svg" width="120" height="40" alt="Arcade"></picture> | **Arcade** | [FinalBurn Neo](https://github.com/libretro/FBNeo) | In the set |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/md-dark.svg"><img src=".github/readme/logos/md-light.svg" width="120" height="40" alt="Sega Genesis / Mega Drive"></picture> | **Sega Genesis / Mega Drive** | [PicoDrive](https://github.com/irixxxx/picodrive), [Genesis Plus GX](https://github.com/libretro/Genesis-Plus-GX) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/segacd-dark.svg"><img src=".github/readme/logos/segacd-light.svg" width="120" height="40" alt="Sega CD / Mega CD"></picture> | **Sega CD / Mega CD** | [PicoDrive](https://github.com/irixxxx/picodrive), [Genesis Plus GX](https://github.com/libretro/Genesis-Plus-GX) | Required |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/s32x-dark.svg"><img src=".github/readme/logos/s32x-light.svg" width="120" height="40" alt="Sega 32X"></picture> | **Sega 32X** | [PicoDrive](https://github.com/irixxxx/picodrive) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/sms-dark.svg"><img src=".github/readme/logos/sms-light.svg" width="120" height="40" alt="Sega Master System / Game Gear / SG-1000"></picture> | **Sega Master System / Game Gear / SG-1000** | [PicoDrive](https://github.com/irixxxx/picodrive), [Genesis Plus GX](https://github.com/libretro/Genesis-Plus-GX) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/pce-dark.svg"><img src=".github/readme/logos/pce-light.svg" width="120" height="40" alt="TurboGrafx-16 / PC Engine"></picture> | **TurboGrafx-16 / PC Engine** | [Beetle PCE Fast](https://github.com/libretro/beetle-pce-fast-libretro) | CD games only |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/ngpc-dark.svg"><img src=".github/readme/logos/ngpc-light.svg" width="120" height="40" alt="Neo Geo Pocket / Color"></picture> | **Neo Geo Pocket / Color** | [RACE](https://github.com/libretro/race) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/wsc-dark.svg"><img src=".github/readme/logos/wsc-light.svg" width="120" height="40" alt="WonderSwan / Color"></picture> | **WonderSwan / Color** | [Beetle WonderSwan](https://github.com/libretro/beetle-wswan-libretro) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/a2600-dark.svg"><img src=".github/readme/logos/a2600-light.svg" width="120" height="40" alt="Atari 2600"></picture> | **Atari 2600** | [Stella 2014](https://github.com/libretro/stella2014-libretro) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/a5200-dark.svg"><img src=".github/readme/logos/a5200-light.svg" width="120" height="40" alt="Atari 5200"></picture> | **Atari 5200** | [a5200](https://github.com/libretro/a5200) | Optional (Altirra OS built in) |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/a7800-dark.svg"><img src=".github/readme/logos/a7800-light.svg" width="120" height="40" alt="Atari 7800"></picture> | **Atari 7800** | [ProSystem](https://github.com/libretro/prosystem-libretro) | Optional |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/lynx-dark.svg"><img src=".github/readme/logos/lynx-light.svg" width="120" height="40" alt="Atari Lynx"></picture> | **Atari Lynx** | [Handy](https://github.com/libretro/libretro-handy) | Required |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/coleco-dark.svg"><img src=".github/readme/logos/coleco-light.svg" width="120" height="40" alt="ColecoVision"></picture> | **ColecoVision** | [Gearcoleco](https://github.com/drhelius/Gearcoleco) | Required |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/x68000-dark.svg"><img src=".github/readme/logos/x68000-light.svg" width="120" height="40" alt="Sharp X68000"></picture> | **Sharp X68000** | [PX68K](https://github.com/libretro/px68k-libretro) | Required |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/p8-dark.svg"><img src=".github/readme/logos/p8-light.svg" width="120" height="40" alt="PICO-8"></picture> | **PICO-8** | [fake-08](https://github.com/jtothebell/fake-08) | None |
| <picture><source media="(prefers-color-scheme: dark)" srcset=".github/readme/logos/prboom-dark.svg"><img src=".github/readme/logos/prboom-light.svg" width="120" height="40" alt="Doom"></picture> | **Doom** | [PrBoom](https://github.com/libretro/libretro-prboom) | Bundled (your own IWADs) |

## AI-assisted development

NX Redux Mobile is developed with the help of [Claude](https://claude.ai), Anthropic's AI model. The maintainer's own contributions are written by Claude from the maintainer's requirements and feedback, then tested on real devices and reviewed before shipping. This does not cover the bundled emulators, the LibretroDroid code the runner is built on, or other people's work. Full details on the [disclaimer page](https://nxredux.com/reference/disclaimer/).

## Credits

- [Filippo Scognamiglio](https://github.com/Swordfish90) for [LibretroDroid](https://github.com/Swordfish90/LibretroDroid), the libretro frontend the runner in `libretrodroid/` is forked from.
- The authors of every emulator core the app runs (licences on [nxredux.com/reference/licenses](https://nxredux.com/reference/licenses/)), and [RetroAchievements](https://retroachievements.org/) / [rcheevos](https://github.com/RetroAchievements/rcheevos) for the achievements ecosystem.
- Dan Patrick for the [redrawn console logos](https://archive.org/details/console-logos-professionally-redrawn-plus-official-versions), [Kenney](https://kenney.nl/assets/input-prompts) for the PlayStation button symbols, and [GameTDB](https://www.gametdb.com) for the Wii controller database.
- Full list: [nxredux.com/reference/credits](https://nxredux.com/reference/credits/).

## License

Licensed under **GNU GPL v3.0**. See the [LICENSE](LICENSE) file, and [LICENSES/](LICENSES) and [THIRD_PARTY_ART.md](THIRD_PARTY_ART.md) for third-party terms.
