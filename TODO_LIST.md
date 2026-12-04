# TODO list

## Scraper matches, tabbed Change art, square art (feat/scraper-matches): checks and follow-ups owed

- [ ] Device review by the user first (Nova, then Fold and AYANEO): Change art tabs per kind (L1/R1, the hint row,
      ≡ Delete, Y Which game is this?, a MATCHED row, Search another name), the full-screen panel in landscape and
      portrait, Reset artwork by kind (Delete and turn off), the SteamGridDB key tip and its Get a key link, square
      Grid and Carousel tiles (narrower game Carousel cards: spacing, swipe), wide Home tiles taking square art.
- [ ] ScreenScraper: confirm the live API answers a game lookup by gameid (sent together with romnom + systemeid).
- [ ] After a Change art pick that rewrites a file at the same path, check other screens (game list, Home) show the
      new picture, not a cached old one.
- [ ] Layouts pictures `onboarding_games_carousel*` re-captured with square cards, only after the user's device review.
- [ ] Docs (nx-redux-docs): Artwork pages (TheGamesDB gone, SteamGridDB key recommended and what it adds), Change art
      (tabs, Which game is this?, Delete), Reset artwork by kind, square art in Grid and Carousel; the docs Carousel
      pictures re-captured after the device review.
- [ ] Minor follow-ups from review: the Fetch missing count can exceed what a bulk run queues (counts ignore deleted
      and picked kinds); the ScreenScraper game list shows its first name with no region preference; a deleted 2D box
      stops a missing 3D box being fetched; the tip's key prompt returns to Settings on B.

## Multi-disc playlists (fix/ps-disc-sets): device checks and decisions owed

- [ ] A PS1 set with disc 1 already played (back up its save, state and resume pointer first): after a rescan it lists
      once, Continue resumes disc 1's state, the memory card holds disc 1's saves, the in-game Disc row swaps to disc 2.
- [ ] The same in an extra folder (the .m3u is written there; art comes from the home mirror), and in a read-only extra
      (one game, discs swap through the launch-time playlist).
- [ ] A Saturn or Dreamcast set: the written .m3u boots and swaps discs; the DC VMU and Saturn .bkr follow it.
- [ ] Device Sync to the Brick: the .m3u and the renamed saves arrive, and the Brick lists the game once.
- [ ] Decide: disc 2's own memory card and states (from when each disc was a game) are left under disc 2's names and
      not shown; use the newest card instead, or tell the user?
- [ ] Left open: a launch of disc 1 from a list already on screen while a scan moves its data can start without it
      (the scan waits for games running or launching, not for a tap that comes during it).
- [ ] Not moved: art in an extra folder's own .media, art picks and the art/info logs, cheat files named after disc 1's
      file name, RetroAchievements game pointers (they follow the next launch).
- [ ] Docs (nx-redux-docs): a loose (Disc N) set gets its own .m3u, in extra folders too (the one thing written there).

## Home revamp (feat/home-revamp): checks and follow-ups owed

Checked on the Nova (one screen) and on the emulator at the Nova's size: every Home layout, the Games tab and a
console's list in every layout, the Tools grid and drawer, This month, SELECT + Left / Right, L2 / R2, Page title off.

- [ ] The Fold (cover and unfolded) and the AYANEO: Home in all four layouts, a console's list, the Tools grid.
- [ ] A tablet (Tab S10 FE) on its side and upright: Home's dock and chips, the Games tab's Grid top block.
- [ ] Upright tablets 600-771 dp wide: the dock fits only "+N" beside the two chips (the chips also start off the
      page under about 672 dp). Needs a design: stack the chips, or drop them when they don't fit.
- [ ] Not seen on screen: the Android games picker in colour, the Game Switcher's header on the icon line, the
      Settings pages after App icons moved to Layouts -> Tools.
- [ ] Minor, left open: Carousel Home's UP from the strip can land on This month instead of Continue when the first
      stats arrive while the strip holds the selection (the card it remembers is an index).
- [ ] Minor, left open: the Calm grid doesn't scroll back to the selection after a finger drag when the d-pad moves
      within the same row.
- [ ] Docs (nx-redux-docs): Home's four layouts, the Games tab and game lists' new top and Grid, the Tools grid,
      SELECT + Left / Right for layouts, L2 / R2 letter jumps, Layouts -> Tools -> App icons, Unselected art's reach.
      The Layouts pictures are re-captured on the Nova (full-size 1280x960 PNGs kept in
      `.claude/keep/home-revamp/layout-captures-2026-12-03/` for the docs).
- [ ] The three Consoles Background pictures (`*_background`) are still the older look: the Nova has no console
      bg.png, so Background draws as None there.

## DS sprite fix on Adreno 6xx: checks owed

Checked: the #276 reporter's Retroid Pocket 5 (Adreno 650) draws New Super Mario Bros.' sprites clean in OpenGL with
this fix; the AYANEO (Mali) and the Nova (Adreno 740) unchanged, 60 fps at 3x.

- [ ] A DS game in OpenGL with mosaic sprites and rotated / scaled sprites (e.g. a boss intro or Mario Kart DS's
      menus), on the Nova and the AYANEO: drawn as before.
- [ ] Offer the sprite-shader change to upstream melonDS (desktop build checked first).

## 3DS Disable Right Eye Render, Accurate Multiplication off: device checks owed

Checked on the Nova: the option reads back from the probe; Mario Kart 7 holds 60 fps on both APIs at 1x and 3x.

- [x] Disable Right Eye Render on vs off, Mario Kart 7 race on the AYANEO (OpenGL ES): about 50 fps -> 60 at 1x and 2x.
- [ ] Disable Right Eye Render on by default: no flicker in Super Mario 3D Land, New Super Mario Bros. 2, Mario Kart 7,
      Pokémon Ultra Sun and a few others, watched on screen.
- [ ] A stereo 3D mode on with Disable Right Eye Render on: both eyes still drawn.
- [ ] A game with Accurate Multiplication off: no new lighting or shadow glitches (saved per-game configs keep it on).
- [ ] Graphics API Auto on an Adreno phone (system driver, then a custom one): the 3DS starts on Vulkan; a game that
      fails there falls back to OpenGL ES.

## Shrunk release build: device checks owed

The release build is now shrunk (not renamed) and ships a baseline profile. Checked on the Nova on the perf build: the
menus, and one launch, picture and quit for 20 consoles (`tools/device-tests/launch_sweep.sh`). Still open on a
shrunk build:

- [x] In a game (Nova, Game Boy): the Options tab lists the core's options and a choice applies; a shader applies; a
      save and a load from a slot; fast forward; reset. Not checked: rewind, an option kept by Save Changes.
- [x] RetroAchievements (Nova): a game's list loads in the game menu, the profile page loads, Sync now reaches the
      server. Not checked: signing in from scratch, an unlock.
- [ ] Netplay (one Wi-Fi session), Device Sync, a cable link.
- [x] The Details panel, search, Game Tracker, All Apps, the Artwork, Cheats & Patches and Device Sync pages open.
      Not checked: scraping a game that has no art, a collection, Kids Mode's PIN.
- [x] A release build's menu and game process tell each other alive (Nova, shrunk build): with a game suspended
      behind the menu, picking it again brings it back as it was, and picking another ends it and starts the new one.
      Not checked: an update does not install over a running game; play time is not closed while a game runs; a game
      that is hung or crashing still reads as alive.
- [x] An archive unpack, zip and 7z (Nova, Game Boy). Not checked: a BIOS import, a custom GPU driver install, a save
      transfer.
- [ ] The in-app update on the signed github release, and a first start on a clean install (onboarding).
- [ ] The Fold and the AYANEO: start, both menus, one game each.
- [ ] After a core or library bump that adds a Java callback from native code: its class is in
      `libretrodroid/consumer-rules.pro`.

## Menu memory and layout rule: device checks owed

Passed on the Nova (one screen, 2026-12-01/02): memory after browsing 240 MB -> 167 MB, 145 MB hidden behind another app
(debug build); cold start about 1.15 s -> 0.85 s; List stepping smoother; the two-line game list header, the solid genre
tag, the Grid tile with its name alone, the dimmer Backdrop and Consoles List controller, tabs and hints with Page title
off. Passed on the Fold: unfold / rotate / refold with the pad skin, no hitch.

- Memory under a running game, in three states: plain, Kids Mode locked, a scrape or Device Sync running (the release
  5 s after the last menu screen stops); the same with the dual-screen attachment while an app holds one screen.
- Home and straight back, then scroll a Grid: pictures refill, generated art is kept (cache/abstract), pads prefetch.
- The layout rule, each setting toggled on every layout of every tab, a console's list and the Game Switcher, on a
  handheld and a phone: Page title, Button hints, Extra info, Home stats; touch only versus a controller on a phone
  (game lists keep the bar's row); two screens: Consoles vertical Carousel keeps its spacing, Games <-> Consoles in List
  keep their rows.
- Game list Carousel and horizontal Backdrop: Extra info off and two screens never move the selected card.
- Game Switcher, List view: the header's one line, same as a console's list.
- Fold: a List background larger than the screen through unfold and rotate (no blink); fold and unfold within the
  first second after launch; Appearance -> Pad skin stepped through every pack (memory settles near one pack).
- A flip phone, if lent: its three boards, about 35 MB of skin.
- Android 8 / 9, if available: Continue cards with trimmed resume frames.
- Grid on a long back-and-forth scroll is a little rougher than before with the 20 MB picture cache (accepted).
- New art is stored smaller (3D box 768, grid 512x768, hero 1440x480): a game with a hero and no save state in the
  Game Switcher and on the Continue card; the Fold's List art boxes.

## Menu polish pass: device checks owed

Passed on the Nova (one screen, 2026-12-01): the options menu's group names in one column (7 and 8 items) and two
(9, the right column starting a group), nothing scrolling; the Details panel opening on Details, its screenshot with
the 3D box on the corner, the facts beside it, both tabs' gutters, L1 / R1 in the tab row; the game list header
("0 of 27 · Next: Midway", "Today, 18s total" under it); the Games tab's hints (Options, Netplay, Details) and none
under the Search keyboard; Home's Grid ending level with the Games Grid; the Title and hints pictures in Settings.

- [ ] Options menu long enough to scroll (the fade, the selection clear of it, a column keeping its place when the
  selection leaves it); the pill wrapping round past the first group's name; a 360 dp-high phone; "This list" on a
  recent and in a collection; the pad stepping past the names.
- [ ] Options menu on an Android game and a tool.
- [ ] Netplay sheet on a DS, 3DS and PSP game: the Local Wireless note under the name, two lines, on both
  Connection tabs; none on other consoles; a 360 dp-high phone with Wi-Fi off (the card may scroll a little).
- [ ] "Pin to Home" / "Unpin from Home" on a game, a tool and an app; none of them with the Home tab hidden
  (Layouts → Home → Visible off).
- [ ] Emulator from the Games tab, a search and a collection (a Game Boy Advance game): the list stays on the game,
  no flicker, the choice holds after a restart; the eleven-row collection menu at a large Text size.
- [ ] Details panel: a game with a wheel only, with a screenshot only, with no screenshot; a large Text size (the
  facts wrapping beside the box); scrolling the Details tab; the box and wheel after a rotation or an unfold.
- [ ] Details panel after a real sign-out: no Achievements tab, prompt or error; a game with details shows them
  alone; with the panel open, stepping through games not visited yet keeps it open on those with details and closes
  on one without; no achievement count or "Next:" in the captions.
- [ ] Details panel: a game with neither (no panel); an Android game (no icon, hint or X).
- [ ] Known: signed out, the X hint and the info icon come a moment after each newly highlighted game (its stored
  details are read after the highlight lands), and X does nothing until then.
- [ ] Known: the Games tab's hints draw one frame after the row (their room is measured first).
- [ ] Known: signed out, X on the DS / 3DS Download Play row opens the Details panel and it closes at once.
- [ ] Two screens, an empty DS or 3DS console: the top screen's stats line (may read "1 game").
- [ ] Game list header signed out, in a list where only some games have details: the list stays put.
- [ ] An empty DS or 3DS console (no games of its own): "DS Download Play" / "3DS Download Play" in the Grid's title
  and under the Carousel's logo.
- [ ] In-game menu on a short glass (a 3DS top screen under a skin): the selected word clear of the fade; a long
  option description fading where it scrolls.
- [ ] Details panel, two screens: achievements only, "X Achievements", no row in the menu for a game without a set.
- [ ] Details panel's tab row: L / R badges under a pad skin with no controller; nothing on touch alone; a phone
  upright and the Fold's cover screen, where the panel stays under 360 dp.
- [ ] Games tab hints at a large Text size, upright and with long tab words (fewer than three); Jump taking a free
  slot; Search on Home, Tools and a console's list, and Rename, with Button hints on.
- [ ] Play time in narrow captions: the vertical Carousel and a Grid tile cut "…, 17m 43s total" short.
- [ ] Game stats in Backdrop and the vertical layouts with a long next goal; the Game Switcher's row in portrait.
- [ ] Home Grid: a tap centring its row; the taller tiles on a phone upright; the last row's ring unclipped.
- [ ] Scroll fades (20 dp) in Settings, the in-game options and the side panels; rows of different heights.
- [ ] Settings pages and the tools with Button hints hidden (no bar, no row kept for it); Device Sync and the
  RetroAchievements download page then show no key cues: keep, or always show theirs?
- [ ] Game list title: a long console name beside the place; the Minimal title lands before the place shows.
- [ ] Tools' right sides and one-pane pages end right on the hint bar's row (16 dp up with hints hidden): Settings and
  Emulation rows, a Layouts group's picture, RetroAchievements' lists, profile and settings, Game Tracker's list and
  sessions, Artwork's pages; scrolled to the end the last row whole, mid-list a part row under the fade; no line
  between the columns of RetroAchievements and Game Tracker.
- [ ] Word blocks sit right on the hint bar's row (no gap) with hints shown and 16 dp up with them hidden: Settings and
  Artwork wide and narrow, RetroAchievements beside the profile, as the dimmed pane beside a level and one pane, Cheats
  & Patches, Device Sync (its message pages' last line on the row); under a pad skin; a short screen where they scroll.
- [ ] Tools pages, right side and one pane: lists and rows end right on the hint bar's row (16 dp up with hints
  hidden): RetroAchievements consoles / games / settings and the profile, Game Tracker, Settings sections, Artwork;
  the first row under a title in its old place; DOWN to the last row and a fling end the same, no fade over it; no
  line between the columns; the file picker and the first-run pages unchanged.
- [ ] Settings narrow form; the narrow Layouts group and Android games picker still fill their height.
- [ ] Minimal: a cut title slides when selected, its tag still shown; no jump as the slide starts; its edges at the
  standard fade.
- [ ] Layout menu by d-pad; Home (four); the vertical glyphs' size on a phone.
- [ ] No touchscreen (TV build): no top-right icons, the Kids Parent icon kept, Recent and Search hints shown.
- [ ] Layouts pictures: Collections (five) and Consoles with a background picture (three) still show the older look.
- [ ] Docs (nx-redux-docs): App Settings → NX Settings, the options menu's labels and group names, the layout menu
  and switcher screenshots, the Details panel, "Today, 3h 16m total", the Games tab's hints.

## GameCube / Wii Patches tab: device checks owed

Passed on the Nova (Super Mario Sunshine, Kirby's Return to Dream Land): the core's list, the Patches tab with the
60 FPS / widescreen codes (gone from Cheats), Save for game (codes in `nx_cheats`, no deviations, no aspect line) and a
relaunch, the GameCube "Takes effect at the next area or a fresh start" note, Dolphin's own patch row (Kirby).

- [ ] The 60 FPS code actually doubles the frame rate (Dolphin logs no frame rate here: needs a visual or OSD check).
- [ ] A game with a patch Dolphin turns on by default: shows on; switched off + saved stays off after a relaunch
  (none on the Nova).
- [ ] The Wii notes ("Takes effect after Save for game and a fresh start" / "…when the game starts fresh") on a Wii
  game with a widescreen code (3 Wii games ship one).
- [ ] A cheat toggle with a patch code on leaves the code applied.
- Known limit: a Wii widescreen patch Dolphin turns on by default would show a "starts fresh" note that never clears
  (none ship); fixing it needs the core to mark defaults in its list.

## PS2 Patches tab: device checks owed

Passed on the AYANEO (God of War II; DBZ BT3 zipped under another name; scripted with the GAME_PATCH / GAME_SAVE_OPTIONS hooks):
the list (live and boot-only groups), Widescreen on from the old console option (also under a game file without that line),
Widescreen off live back to 4:3, the Reset note and Reset applying a boot-only group, Save Changes → For game (`nx_patches`)
coming back on the next launch, no carry-over to a second game, a zipped disc's list under its unpacked name, and a
console save keeping the old Widescreen line, and a resume with Widescreen on reaching 16:9 before the resume cover
fades (three runs).

Passed on the Nova (Ace Combat 5, God of War II): the list, both switches by controller in the tab (applied as the
game resumes), a switch off live, and Widescreen on live over a resume.

60 FPS passed on the Nova (2026-11-29): Need for Speed Underground 2's `60 FPS` group, switched in the tab, ran the
race at 58-60 FPS on Vulkan with Stable Turnip v2, 1x and EE 180% (the patch's own note asks for the overclock). On
OpenGL at 2x / EE 100% the race stayed at 30 either way: the emulator already ran at ~40 of 60 frames a second.

Fixed in this branch (patches/armsx2/0013), checked on the Nova: on OpenGL a widescreen picture was letterboxed inside
the core's fixed 640x448 frame, about 7% too tall. The canvas now follows the aspect as on Vulkan (1593x896 shown at
1280x720, at the internal resolution; GoW2 58 fps), back to 4:3 when turned off, and a resume settles at 16:9.

Fixed after the merge: a switch sends its one group; the list file is watched all session (another disc, a slow boot).

## PSP ad hoc over the USB cable

To fix (both reproduce with `tools/device-tests/psp_cable.py`, checks `late` and `replug`):

- [ ] A cable plugged into a running Wi-Fi lobby drops the lobby: as the cable starts the link logs `left`, `serve off`, `log in again`, though a running session should be kept. Looks like Android's USB dialog pausing the game; not traced in code.
- [ ] A pull and a re-plug within about 10 s: the host-side phone reports `cable up` 2 s after the plug on a cable that is not linked yet, moves onto it and serves alone, then goes back to the Wi-Fi about 20 s later. For PSP count only a peer in link shape as up (`AndroidUsbCable.peer()`).

Still owed:

- [ ] Quit crash seen once on the Fold: SIGSEGV in PPSSPP's `DrawEngineGLES` constructor under `retro_unload_game`, a quit before the game finished booting behind a USB dialog.
- [ ] After a pull, both phones re-enter the lobby and meet over the Wi-Fi (not run: the phones were on different subnets).
- [ ] From review, not seen on a device: the Wi-Fi lost mid-game is never told to the runner (`LaunchPipeline` `onLost` only clears `pspWifi`; `pspWifiUpdate` sends nothing for no address), so with a cable coming the election may serve alone on the old Wi-Fi address after the hold.

## Skin review pass (DS / 3DS SWAP in the strip, every device's boxes): device checks owed

- [ ] DS / 3DS: SWAP sits in the middle of the touch shortcut strip and swaps the screens; no SWAP left on the pad.
- [ ] A nudge saved on the DS / 3DS row (MENU, SELECT, START) before the upgrade still applies after it.
- [ ] Fold 8 Ultra inner screen sideways, flat: every console on the dual-screen board (game over the hinge, controls under it), the menu too; half-folded the same with the hinge drawn.
- [ ] Fold inner screen upright, flat and half-folded: controls 12 dp up, DS columns, the GameCube's two-pad blocks; 3DS / Wii U bottom screens as the N64's / GameCube's.
- [ ] Flip cover screen sideways (near square, no crease): one-screen games keep the landscape shell, not the dual-screen board.
- [ ] Phone, tablet, Fold cover, Flip inner, each way up: a console of each kind looks as on its review sheet (nx-skins `renders/review/`).
- [ ] Known limit: a non-folding tablet upright of 1.33–1.4 aspect gets the inner screen's 12 dp lift.

## Per-console Button Mapping (Controller Layout removed): device checks owed

- [x] Nova in Nintendo ABXY mode, Marvel Super Heroes (PS1): ○ on the bottom key by default, ✕ after binding it in Default Settings; the refused key keeps the wait; the list re-reads on open.
- [x] In-game Button Mapping: bind, swap, Reset to default; Save for game writes the game cfg, Save for console the console cfg and drops the game cfg (Nova).
- [x] Game Settings → Button Mapping (Tetris): binds into the game cfg only; bound back, the game has no lines (Nova).
- [x] DS: L2 swaps screens, R2 stylus, SELECT+Right layout; dimmed rows and combos; L2 refused while binding (Nova).
- [x] Dreamcast: L/R dimmed and refused; with A on Y, L2 alone doesn't press a face button (Soulcalibur). GameCube (Luigi's Mansion): L/R dimmed (Nova).
- [x] A saved Nintendo Controller Layout on SFC shows as the A↔B, X↔Y swap (Nova).
- [x] Dreamcast rows read L / R; Settings has no top-right mark; a Game Settings file holding only the mapping goes when bound back, one with other values stays (Nova).
- [x] Docs: nx-redux-docs PR #96 (pages, retaken screenshots, Button Mapping shots).
- [ ] Docs release notes entry when this ships.

## Review round 3: device checks owed

- [ ] RA: revoke/sign out mid-game, unlock, sign in, sync → the unlock arrives; quit right after an unlock → no toast during the quit.
- [ ] Merge a split console in the home summary → play time follows the games. (Nova 2026-11-22: not run, every game is in the read-only SD extra.)
- [ ] Device Sync: stray `.tmp` in Saves and a stale `.part` in Roms are not sent; SAF home scrape/sync sidecars still write. Saves `.tmp`/`.part` not sent either way (Nova ↔ AYANEO 2026-11-22); Roms part needs ROMs on; SAF sidecars owed. A `.tmp` inside a state folder (`.userdata/shared/<TAG>-<core>/`) is sent: its rules have no `*.tmp`/`*.part` exclude.
- [ ] gpSP Wireless Adapter phone↔Brick (Union Room trade), phone host then Brick host; patched phone with an older Brick build still connects.
- [ ] Controls editor: d-pad mode on DC/GC/N64, drag the d-pad toward the face buttons, save → lands where the editor showed (in game and from Settings). Needs a phone without a built-in controller (the AYANEO's hides the touch pad in game). Title "Pad skin"/"Overlay", Reset console and Appearance reset passed (AYANEO 2026-11-22).
- [ ] Threaded cores across pause/resume (input lock): N64 netplay input still arrives (two devices); a game from a picked file still opens. Dolphin GC/Wii incl. Wii pointer, Azahar (GLES and Vulkan), ARMSX2 and PPSSPP passed (Nova 2026-11-22).

## Game info from ScreenScraper

Device checks still owed:

- [ ] "Fetch all" re-asks remembered misses; "Fetch missing" and highlights don't. (Not run 2026-11-22: ScreenScraper quota.)
- [ ] Signed out, signed in, quota exhausted (silent; resumes the next day); offline (retries after a few minutes). (Not run 2026-11-22: needs sign-out and network toggles on the user's account.)
- [ ] Device Sync phone↔phone/handheld carries `.media/info/` for home games; the receiver shows it without re-fetching.
- [ ] Short top screen (Fold cover / skin glass): the synopsis drops first, nothing clips.
- [ ] Browsing art: a game with all its art only gets its info; Artwork running meanwhile → no background fetch; toggle off → nothing. Resting on a game without art passed (Nova 2026-11-22: art on the top screen and tile, no notification).

## Dual screen: bottom acts, top informs

Device checks still owed:

- [ ] Fold cover display and the menu skin's two glasses (small top): details and stats fit without clipping; the stats shelf hides cleanly when too short. (AYANEO 2026-11-22: not offered, the built-in controller hides the menu skin; needs the Fold.)
- [ ] Thor / Duo (both screens touch): top-screen taps act once, never move focus.

## Dual screen: an app on each screen

Passed on the Nova by adb (2026-11-30, hardware Home injected with sendevent): a second app opens on the bottom
(a music app under a video app, a game app under another video app); Home from it keeps the top app and its video
keeps playing; Home on the shown menu clears the top; Swap, Move to bottom, Move to top and Close; a cleared app is stopped under the cover, not
in picture-in-picture, and its sound pauses; keys still drive the menu after a clear; the touch button lists the actions,
waits while Search is open; sleep and wake keeps the top app, Home then clears it; an app moved to the bottom leaves
the backdrop on top and can be moved back up from the button while the top is free. Games: a one-screen game (GB) runs on
the bottom with the app kept on top; in-game Use top screen puts the picture on top with the app hidden under the cover
and the game still focused; after Quit the app stays hidden; a DS game takes the top at launch and hides the app. By hand (2026-11-30): the
video's sound stops when a DS game takes the top; Use top screen does not pause a game with pause when unfocused on.

Decided (2026-11-30): the focus follows the app just opened, so Home does nothing while the top display has the
focus (the system sends Home to the focused display, which has no home); touching the bottom screen gives it back.
A secondary home cannot fix it: the Nova's top display takes none.

Found, not fixed:

- [ ] A game app quits when its task changes display (a second Swap lost it): the app's own doing; other apps moved fine.
- [ ] NX updated or killed while an app is on top leaves that app live on top under the menu, with no Close action.
  Opening and closing it again clears it.

Device checks still owed (need hands on the device):

- [ ] Sound after the last change (the top screen was detached when it was built): Move to bottom and Swap leave a
  playing video playing; Close and Home on the shown menu still pause it.
- [ ] Back out of the top app at its root (injected Back did not reach the video app or the music app on the top display): it
  neither plays nor shows again; the pad still drives the menu.
- [ ] Detach the top screen (top cleared with a bottom app in front; the same with a game in front; menu in front with an
  app on top): no black screen on the bottom; re-attach works.
- [ ] The top app picked from Recents moves to the bottom and the top frees; with the top cleared, an app opened from
  Recents does not bring the cleared app back.
- [ ] Second screen switched off with a cover and both apps open: nothing black left on top.
- [ ] The touch button on a pushed hidden tab (opens the list); the actions from MENU on the controller.
- [ ] Closing the top app pauses whichever app is playing, also one in the background on the bottom; an app displaced
  from the top by another, or one that left by itself, is not paused.
- [ ] Kids Mode Locked: a disallowed app is still sent back from either screen; the four actions as a kid.

## Controls editor: skin and overlay layouts

Device checks still owed:

- [ ] Landscape: R shoulder moves to the very top edge on a skin (the AYANEO's 4:3 landscape has no skin; its overlay R reaches the top edge). Buttons enter each screen up to 10% from its edges passed (AYANEO 2026-11-22: NDS portrait skin, L stops about 10.6% in).
- [ ] Pad skin Off: untouched overlay buttons start at the skin positions (not checkable on the AYANEO: overlay and skin are different layouts). Adjust buttons edits the overlay, and Pad skin On again shows the skin unchanged (AYANEO 2026-11-22).
- [ ] Existing skin tweaks from before the upgrade still land where they were. (AYANEO 2026-11-22: no pre-upgrade tweaks there.)
- [ ] A button moved onto a screen's edge draws over the picture (editor and game) and its touches press it, not the game. Editor part passed (AYANEO 2026-11-22); in game needs a phone without a built-in controller.
- [ ] An owned overlay button stays put after a later skin edit. (AYANEO 2026-11-22: not reachable, overlay and skin are different layouts there.)
- [ ] A shoulder shrunk before the upgrade keeps its size. (AYANEO 2026-11-22: no pre-upgrade tweaks there.)

## Wii / GameCube netplay (Dolphin NetPlay, phone to phone)

Passed on the Fold (host) and the Nova (joiner): Double Dash and Mario Kart Wii races in sync with player 2 on the
joiner (Classic Controller on Wii), the lower of the two internal resolutions, leave mid-race both ways, the background
grace, the host's 60 s limit with no joiner, a quit while the joiner is still connecting, the host's save written back
and the joiner's untouched, the Netplay sheet, a phone hotspot. Still owed:

- [ ] A dump of another revision or region with the same file name: "different copy" on both sides, then the end dialog.
- [ ] Two phones of other GPU families (Adreno against Mali or Xclipse): sync held only across two Adreno phones.
- [ ] A Nunchuk or MotionPlus Wii game over netplay (motion goes in the synced Wiimote state, untested).
- [ ] 3 and 4 players (the core maps players in order; the sheet and handshake are 2-player).
- [ ] From review, not changed: a variable update mid-match would write above NetPlay's settings (the app locks options
  in a session); a failed NetPlay boot falls into the normal run loop; the host map assumes the host is player 1.

## Dolphin (GameCube / Wii) multiplayer: untested

GameCube and Wii pass with 2 controllers (Double Dash, NSMB Wii sideways). Still untested:

- [ ] 3 and 4 controllers at once (GameCube and Wii)
- [ ] Wii Classic Controller in multiplayer (e.g. Mario Kart Wii)
- [ ] Unplugging and replugging a controller keeps its player slot

## Review bug fixes (PR #102): device checks still owed

Already passed on the Nova: game smoke test (GBA, DS, PS), play time across menu and back, Device Sync wake and
Wi-Fi locks with the screen off, the 5-minute search limit, and settings reaching a resumed game.

Fold or Flip:
- [ ] Half-folded launch of a DS/3DS game with a pad skin starts on the hinge layout, with no flat-layout flash first
- [ ] Game on an external monitor or DeX: the second-screen panel never covers the game; the phone screen is offered
  instead (or dual screen stays off)

Two devices:
- [ ] A long Device Sync (ROMs on, one large file) still finishes: the 5-minute limit must not end a transfer while an
  rsync connection is open

Any device:
- [ ] Art: Replace (or a picked image) over a hand-placed `Name.PNG` on the SD card keeps the new image and shows it (Nova 2026-11-22: not run, home is internal and extras are read-only)
- [ ] Setup move / the home summary's "Move them into <home>/Roms" with a PS disc game whose `.cue` names its `.bin` in another letter case (or with
  accented names): the game moves with all its files (Nova 2026-11-22: not run, needs a home move with real disc games)
- [ ] RetroAchievements: Sync now from the menu while a game earns an unlock (dual-screen menu): the unlock is kept (RA not signed in on the dev app)

## Review performance fixes (PR #103): device checks still owed

Already passed on the Nova:
- PS2, GC, Wii, PSP, 3DS, DC and N64 run, hold still under the in-game menu, resume, survive Home and return, and
  quit. Home's state serialize and write run off the main thread (serialize 0.1–3 s, 17–109 MB written).
- GBA battery save: three menus and a Home leave an unchanged `.srm` alone; quit and relaunch load it.

Art fetch (real library, a few hundred games):
- [ ] Change art pick for a game the running job hasn't reached yet is kept (not run 2026-11-22: ScreenScraper quota)
- [ ] Untagged ROMs still get libretro-thumbnails art through its name list
- [ ] ScreenScraper: Fetch missing art again on name-miss ROMs starts the hash lookup at once (no re-read of big ROMs)
- [ ] Fetch all art with Replace existing art: the written-art log only grows by appends; Reset artwork afterwards deletes exactly the app's files (not run 2026-11-22: Reset artwork would delete the user's art)

Game and video:
- [ ] Adjust buttons backdrop sharp. Thumbnails for Home, slot save and Quit look sharp, incl. a DS top-screen crop
  (Nova 2026-11-22) Thumbnails passed (AYANEO 2026-11-23); the backdrop needs a phone without a built-in controller.
- [ ] Two controllers on a 2-player core: P2 claims with a stick/trigger push, rumble per pad, replug keeps the slot (needs two pads)
- [ ] A System buttons binding works in game, also after changing it in Settings and returning to the running game

Menu:
- [ ] Menu pad shows/hides right on onboarding's Pad step, with a tool on top in two-screen skin mode, and after
  toggling Appearance → Pad skin (the Nova's built-in controller hides the menu pad; needs the Fold)
- [ ] Dual screen: moving through large merged consoles feels smooth (Nova 2026-11-22: no merged consoles there)

Kids Mode:
- [ ] Locked: keyboard and Settings while granting are exempt, the Locked game screen from Recents still quits. A
  disallowed app bounces within a second and allowed apps stay (Nova 2026-11-22)

## Repetition extraction (PR #105): device checks still owed

Already passed on the Nova: GBA, DS, PS smoke; GBA, PS2, GC, Wii, PSP, 3DS, DC and N64 run, hold under the menu,
survive Home and return, quit, and load their auto state again (slot 9).

- [ ] Held UP/DOWN on a long in-game message and on a setting's info popup keeps scrolling; touch scroll then a key (Nova 2026-11-22: no popup long enough found)
- [ ] In-game menu portrait (words beside the panel, Save/Load slot card, Options preview), narrow window stacks
  (Flip), split view on the Fold (dimmed parent pane, slot card, Options word list) (the Nova is landscape only)
- [ ] In-game Achievements page, Locked only toggle (RA not signed in on the dev app). Panel Cheats (empty and full) and
  Players tabs open (Nova 2026-11-22)
- [ ] Home's Continue and Pick cards, box-art shadows, Carousel collection and console counts look unchanged
- [ ] DS/3DS hat d-pad and L2/R2 as axes; GC and DC analog triggers; DS/3DS face and L2/R2 keys (axes need a pad with a
  hat and analog triggers; DS R2 and 3DS A keys reach the cores, Nova 2026-11-22)
- [ ] RetroAchievements hashing and unlock toasts (RA not signed in on the dev app); rumble. Multi-disc m3u, CUE+BIN and
  core messages passed (Nova 2026-11-22) Hashing passed on GB/GBA/NES/SNES/N64/NDS/PS1/PSP/GC (Nova 2026-11-23), PS2 and Wii from RVZ (Nova 2026-11-24); toasts need an unlock.
- [ ] A collection file or map.txt starting with a byte-order mark (from Windows): its first entry still works Collection passed (Nova 2026-11-23); map.txt needs a writable ROM folder.

## Security fixes (Device Sync confirm, update check): device checks still owed

Needs two devices. No protocol change: an older build on the other side still syncs.

- [ ] Phone ↔ phone (Wi-Fi and cable): each confirm page shows the other's IP, matching the IP that device shows for
  itself ("This device: …"). Wi-Fi passed (Nova ↔ AYANEO 2026-11-22); cable owed.
- [ ] Phone ↔ Brick (Wi-Fi and cable): the same, both ways
- [ ] An old build on the other side still syncs, in both roles (old server: A here, then it runs; old client: A here
  within its 30 s wait for READY)
- [ ] Unattended `sync_test.py` against the Brick presses A on the Brick's confirm screen and finishes

## AppState and GameActivity splits: device checks still owed

Already passed on the Nova (AppState split): the menu starts with Home and Continue; Continue launches the game; the
in-game menu opens; quitting returns to Home with play time refreshed; the Tools tab opens the Apps drawer.

Menu side (AppState split):
- [ ] First setup: the home page move with a stop mid-move, the copy offer after a home change (not run: moves the user's home)
- [ ] A large Fetch art run, then the menu and the open list refresh once after results stop (not run 2026-11-22: ScreenScraper quota)

Game side (GameActivity split):
- [ ] Launches: a zipped game from the menu (unpack toast), N64 with a hi-res pack. PS1 .cue/.chd, an arcade set with a
  missing BIOS (refusal and Back), Genesis passed (Nova 2026-11-22)
- [ ] Quit: the Save & Quit shortcut, Back before the first frame. Quit from the menu and a quit during a manual save
  passed (Nova 2026-11-22) Save & Quit shortcut passed (AYANEO 2026-11-23); Back before the first frame on PS2: see the teardown crash below.
- [ ] Wii: Motion recentre, a second pad claiming a port. Controller change, Motion toggle, HOME then Wii Menu, GameCube
  under the WII tag passed (Nova 2026-11-22)
- [ ] DS 3D resolution: Auto follows rotation/fold (needs the Fold), the software-fallback notice. A fixed pick passed
  (Nova 2026-11-22)
- [ ] Touch shortcuts: FF and rewind (hold and toggle), Adjust buttons backdrop. The strip slots passed (Nova 2026-11-22) FF and rewind hold/toggle passed (AYANEO 2026-11-23); the backdrop needs a phone without a built-in controller.
- [ ] A SAF cue/bin with a missing track still refuses with the error (the Nova has no SAF home or folder)
- [ ] 3DS then Wii in a row (and back): motion works in the second game; the 3DS tilt stops after quitting (needs phone motion)
- [ ] Mic button and touch shortcut buttons in a netplay game (speed shortcuts hidden in netplay). DS/3DS passed (Nova 2026-11-22)
- [ ] Sega pad Auto picks the cart's pad type; 3DS New Controls Auto reads the title (needs the drawn pad, hidden by the Nova's controller)

## Review round 2 fixes: device checks still owed

Already passed on the Nova (wireless adb): GBA, DS, PS smoke; GBA, PS2, GC, Wii, PSP, 3DS, DC, N64 run, hold under the
menu, survive Home and return, quit and reload slot 9 (8/8); save then quit at once ×3; Wii quit ×3 in 5–6 s.

- [ ] Art fetch: Pause, Cancel and Reset during a long run of "has art" skips stop at once (no hang); Resume continues;
  a single-game fetch started during a Pause waits for it (Nova 2026-11-22: Pause, Resume and Cancel stop at once on a
  missing-art run; Reset, single-game fetch and a "has art" stretch still owed)
- [ ] Remove an extra on a large library, then rename / hide a game during the re-index: no stall (the Nova's SD extra is its only ROM folder)
- [ ] Art fetch on a big library: the menu stays smooth on each art flush; art results during a rescan are kept (not run 2026-11-22: ScreenScraper quota)
- [ ] Update dialog: holding DOWN on long notes stops on release; the Scroll hint steps from the current target (no local update feed set up)
- [ ] Button layout editor toolbar: drag, unfold / rotate, drag again — it reaches the new edges (needs the Fold; the
  bottom edge holds on the Nova)
- [ ] RetroAchievements: Stop a sync while a game journals an unlock; the next sync works (no OverlappingFileLock)
- [ ] Save & Quit, then tap LOAD during the save: the next launch resumes at the quit point; Wii HOME during a quit is ignored (Nova 2026-11-22: resumes at the quit point, Wii HOME ignored; the quit dialog covers the panel there, so LOAD was not reachable)
- [ ] Launcher mode: change Pause when unfocused and return — it applies (both directions in multi-window). Home out of
  a game, kill the menu process, return: no stall; Second screen applies both ways (Nova 2026-11-22)
- [ ] Kids Mode: lock / unlock / lock quickly — at most one bounce a second (Nova 2026-11-22: no bounce storm, but only
  tried during a timed unlock; fast Locked ↔ unlocked cycling not reached)
  VFS launches passed (Nova 2026-11-22) Passed on PSP, GC, PS1 chd + cue/bin, PS2 (Okami, with core patch 0011) (Nova 2026-11-23); PS1 .pbp unsupported; WBFS without its update partition cannot match RA's Redump hashes (use ISO/RVZ).

## MSU-1 / MSU-MD (PR #147)

Device checks still owed:

- [ ] Play build (no All files access): an MSU-1 pack streams.
- [ ] Device Sync of an MSU pack in an extra folder: the folder arrives whole; a loose set's `.msu`/`.pcm` or cue and tracks travel with its ROM.

Follow-ups, after #147:

- [ ] More badges ([IndexedGame.badge] is general): from bracketed file-name tags ((Hack), [h], (Homebrew), (Translated), (Beta)/(Proto)) via a small table, a per-game choice in Options (wins over detected ones), or a DAT/ScreenScraper match. One badge per game today. Tag table + per-game Badge merged #196 (phone-checked on the AYANEO 2026-11-23); DAT/ScreenScraper source and arcade titles owed.

## PS2: ARMSX2 nightly-20261114 with LTO and upstream's profile (PR #152)

Measured 2026-11-15, Budokai Tenkaichi 3 battle state: AYANEO (Mali-G76) 22–28 fps on OpenGL ES with the old pin →
55–58 fps on Vulkan at native resolution, 38 fps at 2x; Nova (God of War II) unchanged. The official ARMSX2 app on the
AYANEO holds 60 fps at 1x and 2x on Vulkan with the malisx2 driver, 30–34 fps on OpenGL.

Device checks still owed (the areas core patches 0002–0006 touch):

- [ ] Memory cards: save in game, quit, relaunch → the save is there; a card from the old pin still loads. (Nova 2026-11-22: card unchanged across quits and a kill; an in-game save needs play to a save point.)
- [ ] Two players: second controller claims port 2 and plays.
- [ ] 16 KB pages (nx16k): a PS2 game starts and runs on the new pin.
- [ ] OpenGL ES at 2x on the AYANEO with the optimised build, measured cool (the first passes heat-throttled). (AYANEO 2026-11-22: never under 37.7 °C on USB power; the Budokai Tenkaichi 3 ROM is gone, only its states.)
- [ ] Custom GPU driver on a build with the slang merge (#144): one launch on the Nova with a Turnip package. (Nova 2026-11-22: no driver installed in the dev app.)

Left on the devices (2026-11-16):

- [ ] AYANEO: ARMSX2 Nightly installed (with the battle state and auto-load on); the battle state in slot 0 of Budokai Tenkaichi 3; malisx2 in the dev app's driver folder; Debug log on.
- [ ] Nova: Debug log on; `/sdcard/NXRedux/drivers` and the installed drivers from the GPU driver tests.

## Codebase review (comments, stale code, repeated code, simplifications, AppState split): device checks owed

Checked on the emulator only (GBA game starts, draws, quits; first setup up to Permissions). On real devices:

- [ ] Custom GPU driver: add a package from a zip on Android 9–12 (the AYANEO) and on the Nova. (AYANEO 2026-11-22: no driver zip at hand.) Nova passed with Turnip v26.0.0 R8 (2026-11-23).
- [ ] First setup end to end on a fresh install (text size → permissions → folders → Device Sync step → artwork and
      RetroAchievements sign-in → Done); kill the app mid-setup and reopen. (Needs a fresh install.)
- [ ] Netplay: host advertises over Wi-Fi and over the cable; a second device finds it. Wi-Fi passed (AYANEO found "Mario Kart 64 (192.168.1.13)", 2026-11-22); cable owed.

## Found 2026-11-23: open

- [ ] DS Large layout with a translucent inset (Pad skin off): a dark rectangle ~40 px bigger than the inset darkens the big screen around it, also at 100% opacity (AYANEO). Check whether intended.
- [ ] DS Layout row with a controller (built-in or plugged in, so no skin): it applies, not "Unavailable — The pad skin places the screens". Fixed; AYANEO check owed. Under a shown skin the DS rows stay hidden (Fold cover 2026-11-24).
- [ ] Update row: after "Update failed" (a redirect), A retries the same release; checking again needs an app restart (Nova, local feed). Check whether intended.

## Sega netplay: both players on the host's Controller Type
Automated: `tools/device-tests/netplay_pads.py` (Fold host, Nova client, then AYANEO host, Nova client, 2026-11-25: all pass).
- [x] PicoDrive: host on 6, 3, Auto (6-button and 3-button game) and 6 on a 3-button game: both phones play the host's pad, drift check clean.
- [x] Old peer either side (no `pad=`): both on the old 3-button pad, drift check clean.
- [x] The drift check catches a forced 6-vs-3 mismatch (the control case).
- [x] Genesis Plus GX: host on 6, 3 and Auto, both phones on the host's pad, drift check clean. It drifted before this branch (Auto too): its state leaves out the 68k refresh phase and VDP FIFO timing; the host now loads back the state it sends. 60 s without resyncs stayed in step.
- [x] Other consoles with the reload (`--smoke`, 45 s each): SNES on Snes9x (AYANEO ↔ Nova) and Supafaust, NES and FDS on FCEUmm, arcade on FBNeo (1942), Master System and Sega CD (Sonic CD) on PicoDrive and Genesis Plus GX (Fold ↔ Nova): no drift. No Game Gear, SG-1000 or 32X games on the phones.
- [x] PS1: PCSX ReARMed drifted (its dynarec compiles on a second thread, so interrupts landed at other instructions per device); sessions now force `pcsx_rearmed_drc_thread` off. PCSX ReARMed and SwanStation, SF EX Plus Alpha: no drift.
- [x] N64 (Mario Kart 64): in step. Every RAM difference is in the framebuffer area (0x310000-0x38FFFF, drawn by each GPU); the rest of RDRAM matched at every check for 48 s, so the RAM hash can't pass for N64.
- [ ] Phone ↔ Brick (no `pad=` yet): still starts, both on the old fixed pad, no desync.

## Dreamcast: HLE BIOS when dc_boot.bin is missing
- [ ] No `dc_boot.bin`: a disc boots on the HLE BIOS, the notice shows on the first launch only.
- [ ] With `dc_boot.bin` back: the real BIOS boots, no notice.
- [ ] Save for game / Save for console during an HLE launch, then add the BIOS and relaunch: the real BIOS boots.
- [ ] An auto state made on HLE resumes with the BIOS present (and the reverse).
- [ ] Netplay with no BIOS on one phone: the session starts, both sides on HLE, no drift.
- [ ] Docs: the BIOS page says the Dreamcast BIOS is recommended, not required.

## Wii U on Cemu

Device checks owed:
- [ ] Wind Waker HD name screen: the Keyboard box opens; touch typing + OK names the file; A sends the account's name; B then "Type" brings the box back; START still answers.
- [ ] Fold: Performance 2x on Mario Kart 8 draws right; fold/unfold and a second display mid-game keep the launch scale.
- [ ] Fold inner portrait and half-folded skin (round 13 layout); phone landscape with a skin starts Single screen (the TV alone).
- [ ] In-game menu after SWAP hides the lower-glass screen (DS, 3DS, Wii U).
- [ ] Core message toasts: no noisy core floods (a long shader compile, the FDS disk swap, Azahar wireless on a second display).
- [ ] AYANEO (Mali, 2 GB): the RAM warning shows once; whether a light game starts.
- [ ] Release build: the Cemu core from CI loads (no local jniLibs).
- [ ] Layout and Big Screen defaults with nothing picked: the TV is the big screen everywhere (a skin's top glass included); landscape is Single screen on a regular phone, the Flip, the Fold cover and the Nova, Large screen on the Fold inner screen, a tablet and the AYANEO; portrait is Large screen over the touch pad and Stacked with a controller; SWAP shows the GamePad; a picked layout or Big Screen is kept.
- [ ] Extra controllers as Pro Controllers: two-player Smash; a slot set to Empty on the Players page unplugs its Pro Controller. Passed on the Nova: Donkey Kong Country: Tropical Freeze and Mario Kart 8 two-player, and an 8BitDo joining at Mario Kart 8's menu. An 8BitDo Ultimate 2 in Switch mode reports its bottom button as B, so its A and B land swapped.

Follow-ups:
- [ ] Install a game's update and DLC separately (today the update must be inside the .wua).
- [ ] Players 2-4 as Wii Remotes for titles without Pro Controller support (Nintendo Land, Mario Party 10, Wii Party U): a per-game controller choice. Cemu numbers WPAD channels over the connected ports only, so a pad alone in slot 3 is player 2 until slot 2 fills.
- [ ] Docs: Wii U page, local multiplayer (the GamePad plus up to three Pro Controllers, Players page) and release text.
- [ ] Load Cemu's shader/pipeline cache without blocking the first frame (the start watchdog waits 120 s).
- [ ] Refine the Wii U skin layouts per device, with DS/3DS SWAP moved into the touch strip (Save · SWAP · Load).
- [ ] Bindable SWAP shortcut; the swapped-screen backdrop under the menu.
- [ ] Docs: Wii U page layout and Big Screen defaults (the TV first; Single screen, Large screen or Stacked by window and orientation).
- [ ] Docs: Wii U page (keys.txt in Bios/WIIU, .wua with updates inside, Vulkan-only, 4 GB RAM advice, Native by default) and release text.
- [ ] Deferred simplifications: WiiuLayout pip/centred shared with NdsLayout; the strip's even-share maths in one place; one layout-tip getter.
- [ ] Mii names and faces in games: the player name reaches the account, and its Mii only when that is a valid one (cores/patches/cemu/0005); Cemu's placeholder Mii is not, so games draw it headless and nameless. A generated Mii (version 3, valid CRC, name and creator set) was tried and dropped: with the Mii resources in the MLC (FFLResHigh/Middle.dat via Bios/WIIU) Mario Kart 8 still drew it headless, FFL rejecting it on a field rule the published format does not give. Next: a real console Mii as the template (only the name and ids changed), or FFL's validity rules. With the Mii resources in the MLC, Mario Kart 8 draws a filled red square around the player's own kart in races (both phones, gone without them): Import BIOS and Cemu no longer take FFLRes*.dat until Miis draw properly.
- [ ] Missing letters in game text (e.g. "oin ?" for "Join ?" in Mario Kart 8): not the fonts (the real console fonts and Cemu's Noto stand-ins both loaded show it), and which letters go differs run to run, and phone to phone (one Nova of two in the same online race): likely Cemu missing some of the game's updates to its glyph cache texture. Its own task in the core's texture cache.
- [ ] Game Settings (outside a game) does not list a game's graphic packs: the core declares them only once the game is loaded.
- [x] Docs: Wii U graphic packs: the bundled community packs under Emulator → Graphic Packs in the in-game menu (per game, at the next start); own or newer packs, folders or the release zip, in Bios/WIIU/customGraphicPacks/ replace a bundled pack at the same path (nx-redux-docs #98).
- [x] Docs: Bios page, the Wii U system files Import BIOS takes (the Cafe*.ttf shared fonts; the Mii resources were dropped again), dumped from the player's own console (nx-redux-docs #98).

## Wii U Local Online (nexlocal, cores/patches/cemu/0007)

Checked on two Retroid Pocket Novas: Mario Kart 8 Worldwide, Regional and Friends rooms and races, a full Worldwide race on the phone-hosted server, the election (staggered and simultaneous starts, a host quitting mid-session), the game reconnecting to a new host without a restart, Local Online off by default (nothing runs), another game told "no server". Big Screen on a Nova with a DisplayPort screen: unpicked, the TV on the DP screen and the GamePad on the built-in one; SWAP swaps and saves.

Device checks owed:
- [ ] Three or more phones; a phone on the host's hotspot; the Fold as one of them.
- [ ] The Wi-Fi lost or changed mid-session (the host's address changes).
- [ ] Without online (Local Online off): Mario Kart 8 shows Error-Code 103-1101 after the 15 s attempt and is back at its menu (Nova, checked). Splatoon (EU v288) on both Novas: single player in the plaza fine, online shows the error notice and the game carries on, with Local Online off and on (no server for it) (2026-11-29). Owed: another online-capable game.
- [ ] Error dialogs answered OK by the frontend: a two-button dialog always gets its first button (the player cannot pick the other).

Follow-ups:
- [ ] Mario Kart 8's idle kick: a player making no progress round the course for about 20 s is dropped (the game's own rule; holding A into a wall still counts as idle, so fake input would have to drive). A fix would be a Cemu patch pack lengthening the game's timeout.
- [ ] Tournaments (MK8's community search and its store); Worldwide and Regional players kept in separate rooms (matched on the session's attributes); DataStore.12 answered.
- [ ] More games: each needs its game server's access key in GameServerConfig.forTitle and any calls of its own the server does not answer yet; the docs' compatibility table lists them.
- [ ] The cascade when a server gives way: the phones on it briefly each serve before they settle; could follow the winner directly.
- [ ] Two phones moved from one to the other with Android's device transfer keep the same player id (files/wiiu-online-id): they ignore each other's announcements and share a pid. A new id when the install's Android id changes would fix it.

## Merged features: checks owed

Change art (#71):
- [ ] Upgrade scan of a library with old `grid/` and `hero/` art folders: they move once, art still shows.
- [ ] Game Switcher wheel art at 60%; the "Show this picture?" card's position; Change art on an Android game.
- [ ] Artwork page on a wide screen; Fold cover fit while a fetch runs.

DS / 3DS microphone (#36):
- [ ] Mic permission denied: the blow-noise fallback passes a real blow prompt.
- [ ] A 3DS game that uses the mic.
- [ ] Toggle mic from a controller.

Save on quit / A resumes (#158):
- [ ] Save on quit Off: start from a manual slot, kill the app → the game starts fresh.
- [ ] A resumes Off: A on a suspended game starts fresh.
- [ ] Wii HOME / Wii Menu exit with Save on quit Off.
- [ ] Game Switcher falls back to screenshot art when there is no state picture.

Import BIOS (#163):
- [ ] Import into a SAF-picked home (Play build path).
- [ ] Import real BIOS dumps (folder, zip, RetroArch system folder).

PC Engine CD BIOS (#181):
- [ ] CD BIOS = System Card 3 US with only `syscard3u.pce` in `Bios/PCE/`: a PCE CD game boots.

3DS local wireless and Player name (#129, #130):
- [ ] The core writes the personal Mii on its own (Fold), and it shows in Mario Kart 7.
- [ ] A full Mario Kart 7 race; a sheet-hosted room with an automatic joiner.
- [ ] Prompt box above the keyboard on the Fold, a portrait skin and the Android keyboard.

Home captions and second-screen panel (#128):
- [ ] Landscape Home with a d-pad: DOWN from an inline game can skip the tools row, UP from the first pin row returns to Continue. Check whether intended.
- [ ] The small old-style Panel pill still shows under a pad skin and when the touch screen is on the other display.
- [ ] Minimal Home strip, 3-line caption names, Flip / wide-phone landscape Home, shader stepping, DS/3DS menu flip across Reset and state loads.

RetroAchievements user agent (#226, handheld #352):
- [ ] Phone: sign in and unlock an achievement.
- [ ] Brick: ratools and in-game RA.
- [ ] When applying for hardcore compliance, disclose the old NextUI user agent.

A before LEFT / RIGHT (#160):
- [ ] Fold: value rows change only after A on Settings, the in-game menu, onboarding and Kids Mode.

N64 hi-res packs (#45):
- [ ] Play build (no All files access): a pack in `Textures/N64/` loads.
- [ ] A phone with more than 3 GB RAM: Auto VRAM limit picks the right size.

## Sega Saturn

- [x] Saturn menu art: the Saturn logo in the Consoles tab and the six-button Sega pad behind it, both orientations
- [x] With a BIOS in `Bios/SATURN/`: a disc boots and plays (Daytona USA, Nova, full speed).
- [x] An in-game save creates `<game>.bkr` in `Saves/SATURN/`, and it survives a killed app (Daytona's own file, process killed right after; Fold).
- [x] Save state and load state work (Daytona USA, Mega Man X4, Nova).
- [x] An Action Replay cheat takes effect (Daytona Infinite Time: the clock holds; Fold).
- [x] A multi-part database cheat (e.g. `+`-joined) works (the libretro file's codes, Master Code's pairs logged as not core writes; Fold).
- [ ] An achievement unlocks (if not: Saturn is show-only).
- [x] No BIOS: a disc boots on the HLE BIOS (Daytona USA, Nova, full speed, its save created). Notice once: the toast shows on the Fold (two lines, the folder cut off as on the Dreamcast).
- [x] Mega Man X4 on HLE (no BIOS): intro and in-game demo at full speed (Fold).
- [x] A multi-disc game by its `.m3u`: swap to disc 2, on the real BIOS (disc 2 boots on reset) and on HLE (loads at once); debug GAME_DISC hook, Fold.
- [x] An `.m3u` game's `.bkr` is named after the playlist (Fold).
- [x] A zipped cue+bin is refused with a clear message (only one entry unpacks; it booted with no disc). A zipped .chd/.iso still plays.
- [x] 3D Resolution 1x, then 2x, then 4x mid-game: each change shows at once (Nova).
- [x] 3D Resolution Auto across the Fold opening and closing (device-state override: relaid out, stays at the 2x cap).
- [x] Frame rate at the default cap on the Nova (full speed).
- [x] AYANEO (2 GB): both games full speed at Auto, 1x and 2x, 400+ MB free; its 1280×960 screen caps 4x at 2x.
- [x] A slang shader (CRT) at 2x looks right (crt-geom, full speed; Fold).
- [x] Saturn skin: the on-screen layout (L and R on the trigger slots) checked on the Fold.
- [ ] Saturn on a physical pad: C and Z are reachable.
- [ ] Device Sync carries a Saturn `.bkr` to another phone.
