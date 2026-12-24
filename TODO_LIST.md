# TODO list

## Next release notes (since v0.9.0)

New:

- App Drawer: uninstall an app, open its App info, add it to Android games; a game's menu removes it from Android games
  (Library's Android games picker is gone).
- Widgets: an optional page of Android widgets beside Home, off by default (Layouts → Widgets).
- A game's own icon on the phone's home screen, started in one tap; the app icon's menu lists the last games played.
- Touch Controls: Show or Hide per console and per game.
- N64: C-Up and C-Right can be given a button in Button Mapping; the right stick still plays all four C buttons.
- NES and Famicom Disk System: TA / TB Turbo.
- NX Redux is listed in Android's Default home app setting from install (Android 10 and later).

Changed:

- The Tools tab is now Apps, and All Apps is App Drawer.
- Save and Load touch buttons are off by default: set them in Controls → Shortcuts.
- First setup makes the NXRedux folder itself on the storage picked; Bring your saves opens on Skip.
- Held L2 / R2 keeps jumping letters.
- Smoother menus: fades, a faster game open, swipes that follow the finger; tidier text sizes, buttons and tags.
- In-game pop-ups match the menu.
- Achievements and Game Tracker lists show square art first.
- PPSSPP 2.0.1: phone slowdowns of 2.0 fixed, older cheats and RetroAchievements work again, shader caches kept, game fixes.

Fixed:

- A crash on every start after a very large running-game file (#362).
- Device Sync: an empty save on the handheld never replaces a real one.
- Download Play: nearby DS and 3DS games are found without turning Local Wireless on; a game downloaded before starts again.
- 3DS: a damaged save state no longer breaks the running game; leaving and coming back in a local game no longer holds up
  the app.
- Pokémon Mini games resume where they were left.
- Achievements unlocked online show at once in the menu.
- The welcome card on a new Home no longer cuts its text.
- A DS local wireless host that leaves its room and comes back opens it again.
- Artwork's key prompt goes back to the Artwork page; ScreenScraper results use the game's US or world name first.
- Genesis on PicoDrive: FM Sound Chip left alone is the YM2612, as the menu says; it played as the YM3438. The sound
  changes a little; pick YM3438 for the old one.
- Game panel: the volume bar follows the volume keys.
- A game opened from its home screen icon returns to the phone's home, also after NX Redux stops being the home app.
- Widgets fill their box with no cut edges.
- Small screens: long lists and the Kids Mode PIN and Apps pages fit whole.

- [ ] Write them out on release day, with the docs' "What's new", and check each against the build.
- [ ] After the release: ask the reporter of #362 to try it (their issue is closed).

## Pictures owed (docs and first setup)

- [ ] Docs: every shot that shows TOOLS, All Apps or the Android games row; the skin, corner-button and game panel shots
      with SAVE / LOAD; the context menu; a shot of the Widgets page; a new Change art and Artwork Settings picture.
- [ ] Docs: the first-setup shots (`first-run-artwork` without an account name, `first-run-permissions`,
      `first-run-found-games`, `first-run-android-games`; a fresh install), and the in-game toast shots such as
      `multiplayer-join.webp`.
- [ ] Docs: every page on Home's frame, two screens and a tablet; the Carousel pictures.
- [ ] The app's own Layouts pictures (`onboarding_*`), Landscape Grid and square cards included, with a played library;
      the three Consoles `*_background` ones need a console with a `bg.png`.

## To decide

- [ ] The < > arrows push a value about 14 dp sideways when they appear (Players tab and the other option rows).
- [ ] Apps as a Grid with two screens shows no app name anywhere.
- [ ] Minimal: a long name's tag is hidden at rest and only comes in at the end of the slide; a List keeps it in view.
- [ ] A parent's full menu in Kids Mode has two tabs called Apps.
- [ ] The tile is called NX Settings, the texts say "Apps → Settings".
- [ ] Deleting a game's 2D box counts as having a box, so its 3D box is never fetched.
- [ ] Device Sync and the RetroAchievements download page with Button hints hidden: keep their key cues or not.
- [ ] Kids Mode's setup does not ask for the notification permission its 10-minute warning needs.
- [ ] A `Roms/GBA` folder without the console's full name is ignored with no word about it.
- [ ] A first-launch tip closed with B never comes back.
- [ ] Home as a Grid on a small screen: the next row's tiles show dimly behind the hint bar's words.

## Seen on the emulators (2026-12-24), left open

The shrunk build starts, draws and quits FC, FDS, GBA, GB, MD, SFC, PS, N64, NDS, PSP and FBN on an Android 15 emulator.
3DS can't be checked there: the emulator has OpenGL ES 3.0 only and the core crashes on a function it lacks.

- [ ] Progress rows (Device Sync, Artwork): a long name leaves only "Not f…" of its state.
- [ ] Change art with the Scroll hint shown drops the Use and Search again hints on a 3.3" screen.
- [ ] In-game slot card in a small window (317×350 dp): 5 of 8 dots, "Empty Slot" on two lines.
- [ ] Tablet Home Grid: the Played figures stand over the first row once it scrolls.
- [ ] DS held upright with the pad skin off, Adjust buttons: only the top screen is drawn behind the buttons.
- [ ] The Collections tab comes a moment after the others at a cold start.
- [ ] Largest system font size (2.0): the Layout pop-up cuts "Orientation", a tip cuts "Don't show again" beside
      Scroll.
- [ ] In-game Display page: leaving a value's strip over the game, the page draws one frame at its top, then jumps to
      its row (Overlay, recorded twice).
- [ ] "Saved to slot 1" in a game is Android's own toast, in Android's font.
- [ ] A game from a home screen icon, quit after NX Redux stopped being the home app without a restart: in 2 of 3 quits
      the game's last picture came back for about a second on the way to the phone's home.
- [ ] In-game menu under a skin: once in about 160 turns it stayed in the upright glass's place after a turn sideways
      (Super Mario 64, 15 s after launch, the menu just opened).
- [ ] End of first setup: about a second of black before the pad on a debug build; time it on a perf build.
- [ ] Small screen: the Details panel and a six-row menu give no cue that there is more below; L1 / R1 do nothing while
      Change art says "Fetching…"; START does nothing in the main menu's search results; the Game Switcher with hints
      hidden keeps an empty strip where stats do not fit.
- [ ] The rsync unit tests (`SyncRomsRsyncTest`, `SyncSavesRsyncTest`) can fail with "Connection reset by peer" while the
      Mac is very busy; 480 plain rsync copies under the same load did not. The server's log is the next thing to read.

## In-game pop-ups: the app's own modal (feat/in-game-dialogs): checks owed

Could not start, the Wii U memory warning and the box for a game's own keyboard are the menu's modal in place of
Android's dialogs, over the whole screen. Sideways, a box typed with Android's keyboard is its field alone (Search,
Rename and sign-in too), which was squeezed out before. Seen on a phone emulator.

- [ ] Android 8 to 10: the box stays above Android's keyboard.

## Link core fixes (fix/core-link-fixes): checks owed

nx-redux #423's fixes in the shared link code (gpSP, mGBA, Gambatte). Host tests only.

- [ ] Two devices, GBA Wireless Adapter on gpSP and on mGBA: a link, a leave and a second link in the same session.
- [ ] Two devices, a Game Boy link that drops and reconnects.

## Small leftovers: text roles (chore/ui-text-leftovers): checks owed

The last hand-written text sizes are roles: a drawer's words 22 sp as the in-game menu's, the game panel's row names 16,
notices and the warning box 15, a page's lines 16. Seen on a phone and a 3.3" emulator, on a test page only.

- [ ] Two screens: the game panel's Players tab.
- [ ] Menu: a long message at the top on a narrow phone wraps clear of the screen's edges.

## Titles: text roles, a brighter section title (chore/ui-text-titles): checks owed

A panel's or pop-up's title is 16 sp, the grey line under it 13, a group's title the small capitals of Settings, now in
the hint grey everywhere, a step's or a tool's big title 30. Seen on a phone and a 3.3" emulator, mostly on a test page.

- [ ] Change art: the "Saved to …" note at the right of the game's line on a narrow panel (a game in an extra folder).
- [ ] Netplay, Host Game over a cable, USB: the device's name and address whole in the panel.

## Buttons: one text role (chore/ui-text-buttons): checks owed

A button's word is 16 sp everywhere (`NxTextSizes.button`), 14 in three narrow places, 20 on the welcome page and the
Bottom screen step; setup's buttons are the app's pill button. Seen on a test page only, on a phone and a 3.3"
emulator.

- [ ] Touch shortcut pills, a phone upright with a controller attached and all four set: every word whole, the pills on
      two lines when one is too short.
- [ ] Two screens: the panel's shortcut tiles (two columns under about 384 dp of width), its Game pill and the Back pill
      of an achievement's details.

## App drawer: Add to Android games, App info, Uninstall; Remove from Android games (feat/drawer-uninstall): checks and docs owed

The drawer's menu adds Add to Android games, App info and Uninstall (apps the user installed only; Android's own
confirm, REQUEST_DELETE_PACKAGES); an Android game's menu adds Remove from Android games, its Home pin staying as the
app's. Settings → Library → Android games (the picker) is removed. Nova checked by adb (2026-12-22): system app without Uninstall, App info, Pin then Add to Android games (pin
moved), Remove from Android games on Home (pin back to the app), Uninstall Cancel and OK (drawer drops the app).

- [ ] Fold (touch): the same menu by long-press; App info opens as its own card in Recents.
- [ ] Play build: Uninstall shows Android's confirm (the permission is in the shared manifest).

## RetroAchievements: an online unlock is kept on disk (fix/ra-online-unlock): check owed

An unlock the server takes during play is written to the confirmed journal, so the menu shows it unlocked without a
sync, and an offline start does not pop it again. Unit-tested.

- [ ] Unlock an achievement online, quit: Achievements and the game's progress show it unlocked at once; start the game
      offline: no second pop-up.

## Selection name: one text role (chore/ui-selection-name): checks owed

The selected item's name is one text role in the accent (`NxTextSizes.selectionName` and its steps): 18 sp (16 on a
small screen) on name lines, in Carousel and Backdrop captions and as the Game Switcher's Full screen name; 38 (30) for
Minimal's names and the launch cover; 40 on a tablet's top block and the top screen's game title. Seen on a phone
emulator against main: Home, Games and Consoles in Grid, the Game Switcher's Full screen name, the Games Carousel
caption.

- [ ] Small screen: the launch cover's name at 30; the captions of a Vertical Carousel and Backdrop and the
      left-anchored rows against `reference-screens/nx_333`.

## Menu and game motion, second pass (feat/motion-pass-2): checks and docs owed

Fades, glides and finger-following swipes across the menu and the game screen: overlays fade out, in-game toasts and
the Game Switcher and save slot swipes, the 200 ms game open, "Starting…" on a slow launch, the keyboard as an overlay
that slides, widgets settling where dropped, the art panel's pick and search. Each part tried by hand on the Nova
(2026-12-18), before the last review's fixes.

- [ ] Fold (touch): the press on setup, Widgets and Kids buttons; a widget dropped and resized on the cover screen; the
      keyboard over a page on the cover and inner screens, the prompt above the keys.
- [ ] A dual-screen handheld with the menu below: what the top screen shows while "Starting…" is up; a prompt's
      keyboard there.
- [ ] Android 10 or older: opening a game keeps the menu drawn until the game covers it (no empty screen).
- [ ] Game Switcher: a slow resume frame after a swipe (a heavy console's): the old picture must not show at the
      arrival side for more than a frame.
- [ ] Cheats & Patches: a press in the moment the finished download's full bar shows does nothing unexpected.

## Tag pill: one component (chore/ui-tag-pill): checks owed

Every small word tag is one pill (`NxTagPill`) in one size: 10.4 sp pinned, 16 dp tall, 9.6 dp after its name, the
word's capitals centred; shrunk only in a text row shorter than itself. Three kinds differ by colour: a badge beside
the game name in the accent (Minimal's selected name's tag too), a genre filled, a row's tag grey (dark on the pill).
Seen on a phone emulator against main: Home List, Home Minimal, Games List / Grid / Carousel with a badged game and
genres. The rest is unit-tested for its numbers only.

- [ ] Achievement lists (the Details panel, the in-game panel with a muted one, an achievement's type under its
      details, the RetroAchievements profile's Recent unlocks): points, Muted and the type in the grey tag, selected or
      not; rows keep their height.
- [ ] The top screen's Details title (grey): the 16 dp tag beside it reads.
- [ ] Minimal: Home's tools strip holding the selection, where the name is outlined and its tag stays grey.

## Motion: one set of timings (chore/ui-motion): checks owed

Every menu animation takes its time and easing from `NxMotion` (quick 120, glide 150, settle 180, travel 220, follow
300, a linear fade 150). No time moved by more than 40 ms. Tried by hand on the Nova; a phone emulator walked Home,
Games, Consoles, the Netplay and Details drawers and the Game Switcher.

- [ ] The in-game progress pill opens and closes with no jump of the toasts under it.
- [ ] Android's Remove animations on, the in-game menu: nothing is stuck half way.
- [ ] A 60 Hz and a 120 Hz screen: held D-pad steps in a list, a Carousel and Minimal keep up.

## Bars: one bar in the accent, one section title (chore/ui-progress-bar): checks owed

Every bar is `NxBar`: the accent over the ink at 22%, round ends, 4 tall (the game panel's volume 14). The
RetroAchievements profile's section titles are Settings' own (`NxSectionTitle`). Seen on a phone emulator held upright
(1080 x 2400) with made-up data, in White and Sky, and looked at on the Nova.

- [ ] RetroAchievements Sync now: the bar glides to each report, runs to full and the result follows; the status line
      does not move as the spinner swaps for the bar.
- [ ] Two screens: the top screen's achievements bar with a set part done, none done (the track alone) and mastered.
- [ ] RetroAchievements' message pages on a small screen (a sign-in).

## Waits and empties: one spinner, three blocks (chore/ui-spinner-empty): checks owed

Every wait shows the app's own spinner (`NxSpinner`: one arc in the hint grey, 1.2 × the text it sits with, above the
words) in place of the Material one; an empty state never does. An empty page, an empty or waiting box and the one line
in place of content are three blocks (`NxEmptyState`, `NxEmptyBoxMessage`, `CentredNote`) with six text roles. Netplay's
texts end in "…". A progress page's spinner takes the bar's place under the status line. Seen on a phone emulator held
upright (1080 x 2400) only: Device Sync Wi-Fi searching (the spinner under the status line), Netplay Select Host
searching, Change art's tab searching box and "Looking…" tile, search "No results", the Game Switcher with no recents
(the B Back pill with Button hints shown, none with them hidden, B going back), RetroAchievements' profile signed out
and Achievements "No cached games".

- [ ] Loading overlay for a source sign-in and Delete art: the 24 dp spinner over the message, centred; record the
      screen, it is short.
- [ ] Game panel: the Achievements tab with none (16 title, 12 body), the Patches tab while it loads (spinner over
      "Loading the game's patches…").
- [ ] Details panel's Achievements tab: "Loading…" and "Downloading this game's achievements…" with the spinner; "This
      game has no achievements." and the could-not-download line without.
- [ ] RetroAchievements profile: "Reading your achievements…" with the spinner, centred; an account with no unlocks:
      the centred 16 sp line under the three sums; a failed first read (offline with no cached data) says "Couldn't
      read your achievements." with no spinner, and opening Profile again brings the reading line back.
- [ ] Netplay: Host Game's page (the spinner over "Waiting for player…", the address and the Wi-Fi line above it);
      Join a real host (Connecting…, Receiving saves…, You are Player 2); USB Cable with no cable (the USB lines with the
      spinner, nothing cut); a GBA game's "Reading the game…".
- [ ] RetroAchievements → a mastered game with Locked only: "Everything unlocked." centred at 16, and inside the
      Settings rows block on its left edge.
- [ ] The game panel at the largest and smallest system font size: the spinner grows and shrinks with its words,
      nothing cut.

## Selection facts: one text role (chore/ui-selection-facts): checks owed

The text that goes with the selection's name (console, genre, year, publisher, play time, trophies, why it is on Home,
its place, the line over the name) is one text role (`NxTextSizes.selectionFacts`): 13 sp on every screen, 12 on a
small screen where it shares a block with the name. A game list Grid's two-line name line is 44 tall (40 on a small
screen), its grid starting 4 lower than it did. The Game Switcher's Full screen bottom row shows the stats on one line
whole or leaves them out. Seen on a phone emulator held upright (1080 x 2400) only: Home, Games and Consoles Grid name
lines, the Game Switcher with hints shown (stats left out, the line under the name), the Games Carousel caption.

- [ ] Small screen: the launch cover from a home screen icon, its lines whole.
- [ ] Two screens: the top screen's game details (genre line, next achievement, play line under the title) and a
      console's stats page at 13.
- [ ] The Fold, cover and inner screens: the Grid's band, captions, the Game Switcher.

## Device Sync and list-file safety (fix/sync-save-safety): checks owed

An empty handheld save no longer replaces the phone's; a failed ROM listing lets the saves sync first; a finished sync
stays Done when a DONE repeat cannot be sent; recents, pins and hidden games are not rewritten after a failed read; the
scan checks a disc playlist's name is still free right before writing. Unit-tested; nothing run against a handheld.

- [ ] Several cable syncs to a handheld end on Done, never "The network was lost."

## Tile frame: one component (chore/ui-tile-frame): checks owed

Every selectable tile takes one frame ([nxTileFrame]): an 8 dp corner, a 1 dp hairline of the ink at 14% dropped when
selected, the ring outside (3 dp black, 2 dp accent), nothing filled. The App Drawer's and Kids Mode's accent fill is
now the ring; main-menu tiles, the drawer, Kids, the art picker and the key card round at 8 dp, not 14 or 12. Seen on a
phone emulator against main: Consoles Grid, Apps Grid, Home Grid's Continue tile, the drawer with Original and Minimal
icons. Unit-tested: the numbers and which mark a tile wears.

- [ ] Two screens, a game running: the panel's Save states strip, the picked slot ringed whole (first and last slot
      too), an empty slot and one with a screenshot; a tap still picks.

## Game launch and input costs (perf/game-launch-and-input): checks owed

The pad skin's pack is read off the main thread from the start of a launch (not at all with a controller), a game keeps
only the skin pictures its layout draws, a multi-player game asks once per controller whether it is one, a Vulkan core's
fast forward draws only the last frame of a step, a GLSL preset on two screens keeps its framebuffers, and smaller
ones. Unit-tested where a fake can count. On the Nova (2026-12-21, perf build, built-in controller): a NES or GBA
game's screen shows in 99-121 ms, from 235-252 ms; fast forward on a GameCube game keeps whole pictures, stays
steady when turned off and quits cleanly.

- [ ] A phone with the on-screen pad, perf build: time to the first frame of a game, before and after (the parse
      starts off the main thread). Unplug a controller mid-game: the pad appears (the pack is read then, once).
- [ ] Fold: rotate, unfold and fold a game under a skin a few times: no flash or missing board on any turn, each turn
      no slower than it was the first time; the `:game` process's memory stays at one board plus the parts.
- [ ] Fast forward on the other Vulkan cores (a PS2 game, a 3DS game, PSP on Vulkan, Wii U): the picture is steady (no
      flicker, no black frame); on any of them the speed reached is higher than before, a screenshot and a save state's thumbnail
      taken while fast forwarding show the game; with a second display its picture keeps up. A 30 fps game on Dolphin
      at normal speed still shows no flicker. A slang preset with feedback or an interlace pass looks right during
      fast forward (it now advances once per shown frame, as on a software core).
- [ ] 3DS or DS with Shader Screens = Both and a GLSL preset: both screens shaded as before; the frame time is lower.
- [ ] Two controllers in a multi-player game: each drives its player, unplug and replug one: it comes back to its
      slot; rumble still follows the pad last pressed.
- [ ] Netplay as the joiner: the game syncs and starts as before.

## N64 C-Up and C-Right in Button Mapping, issue #368 (fix/n64-c-buttons): checks and docs owed

C-Up and C-Right rows start on None (the right stick still gives all four C buttons); a locked "C buttons: Right
stick" row sits under them. Unit-tested; installed on the Nova, not yet checked there.

- [ ] Nova: an N64 game's Button Mapping (in-game menu and Emulator Settings) lists A, B, C-Up, C-Down, C-Left,
      C-Right, L, R, Z with C-Up and C-Right on None; bind C-Up to R2: R2 is C-Up in game (Mario 64 first-person
      look), also as a pulled analog trigger; bind C-Right to A: the A row shows None; Reset to default restores.

## One pill button, one press dip, shared tap modifiers (chore/ui-buttons-press): checks owed

The hand-built pill buttons draw one component (`NxPillButton`): the main one filled with the accent, the second
ringed. Touch-only pages' buttons ("Add folder", "Add widget") go from 36 to 40 dp and from the ink to the accent; a
Settings button row from 42 to about 41 dp; Kids Home's Parent button from 38 to 40 dp; a toast's buttons from 12 dp
corners to full pills. Buttons and button-like controls that showed Compose's grey press overlay, or nothing, now dip
to 97%; `NxList` and `NxRichList` rows lose the grey overlay. Nothing a tap does changed. Not run on a device.
On the Nova (2026-12-21, debug build): a dialog's buttons (Reset on the accent with the pad ring, Cancel outlined),
Settings' Rescan button and the folder picker's New folder button look right; the press dip and the touch-only
40 dp buttons were not seen (a still picture, and the Nova is always framed).

- [ ] Touch only (no pad, no skin): the Widgets page with none ("Add widget") and a detail list's buttons: 40 dp
      pills, the main one on the accent with black text, the other ringed.
- [ ] Settings rows Sign in and Retry: the word centred, lit on the accent when selected; a tap dips it, and the info
      circle dips.
- [ ] The Panel pill over a DS game and the panel's Game pill: same size and ring, dip on press, still act on the tap.
- [ ] Game panel: Back on an achievement dips.
- [ ] A dialog's checkbox row and the Top screen button (dual screen) dip and still do what they did.
- [ ] Setup's button on the second screen, "This is the bottom screen".
- [ ] RetroAchievements' rich list on a touch-only phone: no grey band across a pressed row, a tap selects, a second
      opens.
- [ ] The pinned apps sheet, the keyboard and the launch cover: a tap on them reaches nothing under them; a page
      fading out takes no touch.

## Launch and in-game guards (fix/launch-guards): checks owed

A launch that fails unexpectedly says so; a graphics fallback no longer restarts a game just quit; a game that loads
while another app has the focus starts held and silent; motion sensors stop during a focus pause; a USB cable started
as the game closes is stopped; NES treats X / Y as Turbo A / B; a cheat's repeat count and a fanned-out shader preset
are bounded. On the Nova (2026-12-21): nine consoles launch, run and quit; the NES Turbo page shows TA / TB Turbo and
no Toggle Turbo X / Y.

- [ ] Launch guard: make a launch throw (a read-only fceumm `.cfg`, or internal storage full): a "could not start"
      dialog, not a silent return to the menu.
- [ ] Wii game on 4:3 and 16:9 Wii Screen: shape and touch pointer right; the menu opened while a PS2 / GameCube game
      still loads lists the Patches tab.
- [ ] Launcher mode, a Vulkan game with `SIMULATE_VULKAN_FAIL`, quit before the first frame: the game does not come
      back.
- [ ] Pause when unfocused on, split screen: no sound while the game loads unfocused (by ear); MENU held through the
      switch, and one MENU tap still opens the menu afterwards.
- [ ] Wii / 3DS / Wii U game with motion, another window focused: `dumpsys sensorservice` shows no accelerometer or
      gyro connection from the game; they come back with focus.
- [ ] Two phones on a cable, DS game on the automatic route, quit as the wireless comes on: the cable is not left
      running.
- [ ] NES: TA / TB on App fires at the Turbo Period (the exact rate).

## Game screen split into controllers (refactor/game-activity): checks owed

Code moved, nothing should act differently: cheats and patches, the dialogs, the in-game notices, RetroAchievements,
the Adjust buttons editor, Kids Mode, the 3DS layout sync and local wireless with Download Play left `GameActivity`
for classes of their own, called from the same places. Built and unit-tested only; nothing run on a device.
On the Nova (2026-12-21): thirteen consoles launch, draw and quit on the shrunk perf build (NES, FDS, GBA, PS1,
Dreamcast, DS, N64, GameCube, PS2, 3DS, Wii, PSP, Wii U); the in-game menu's tabs, a confirm dialog and a clean quit
work on a NES game.

- [ ] Per console on the perf build: Save & Quit, then a resume (the launch sweep itself passed on 13 consoles).
- [ ] Cheats and patches: a game with a saved cheat starts with it on; toggle one in the menu and on the second-screen
      panel, Save Changes, relaunch; PS2 and GameCube / Wii Patches tab lists, toggles, survives Reset and a state load.
- [ ] A launch that cannot start for a missing BIOS: the dialog shows once; Back, A and B on a controller leave it.
- [ ] A Cable Link delay indicator as before.
- [ ] RetroAchievements: game loaded notice, an unlock (toast, chime, screenshot), the menu's and the panel's tab,
      mute, quit while a session is live.
- [ ] 3DS: SELECT + Left / Right layouts, Large screen in portrait, a rotation, a half-fold and back, a second
      screen's split and its restore, stylus mode's cursor.
- [ ] DS local wireless on two devices: the menu's Continue / Disconnect / Quit and its cap, Local Wireless off and on
      from the menu, another window's focus; PSP ad hoc; the DS cable route.
- [ ] Download Play, DS and 3DS: a game that fails to start shows the client again; the 3DS host quits ("The host
      left").
- [ ] Netplay launch over USB and a Cable Link still start: their launch extras moved with `GameNetplay`.

## Menu performance: fades, Minimal, Backdrop rows, settings rows, pager (perf/menu): checks owed

Cost only, nothing should look or act differently: the scroll and edge fades build their gradient once per size; a
Minimal step recomposes only the names it changes; a Backdrop picture that loads moves the row without recomposing its
items; the pager's neighbour tabs, the settings rows, the Fetch by console preview, the Game Tracker sessions page and
single-game art actions do less per step. On the Nova (2026-12-21, perf build, `ui_bench.py` over the six game-list
layouts and tab switches, twice per build): no change in janky frames, frame times or memory outside noise; nothing
looked at by eye.

- [ ] Backdrop game list, landscape and the short-box row, with art not seen before: the boxes space by their real
      widths as they load, a tap lands on the box under the finger, the caption starts past the selected box.
- [ ] Artwork with a fetch running and Fetch by console highlighted: the preview's counts follow the fetch.

## Artwork fetch code split into files (refactor/scrape-engine): checks owed

The art fetch engine was one 2,100-line class; its disk layer, Optimize images, the Android apps' fetch and the top
screen's browse fetch are now in files of their own, and a ROM game's wants and status in a small class. Code moved
only: nothing should look or behave differently. Unit-tested only (the art services answer only on a device).
On the Nova (2026-12-21, debug build): a single-game fetch ends DONE; with Replace existing art it rewrites box, 2D
box, screenshot, wheel and mix under the home's `.media` and nothing in the extra ROM folder.

- [ ] Top screen with art missing for the highlighted game: the browse fetch brings the kind the layout shows, once.
- [ ] A real Android game: pick one of its arts in Change art, Mix on builds its mix.

## No touch shortcuts by default, skin strip band dropped when empty, issue #366 (feat/touch-shortcuts-off-by-default): checks and docs owed

Save state / Load state are no longer on the touch slots out of the box (a player who never set the shortcuts loses
them on update; one who did keeps theirs). A one-screen skin with no touch shortcut set drops the strip's band: the
screen runs down to the frame's opening, the picture centred in it; the frame and the pad stay put. Unit-tested only.

- [ ] Nova + Fold, portrait and landscape skin, shortcuts never set: no strip, the picture centred in the black opening,
      no jump from the menu's layout.
- [ ] Netplay with a shortcut set: buttons hidden, the band kept (the screen does not move as the session starts).
- [ ] DS / 3DS / Wii U: the strip still there with SWAP alone.
- [ ] Fold one-screen board with the panel: its piece strip untouched (the panel's tiles still default to Save / Load).

## Menu small bugs and Players tab A-first (fix/menu-small-bugs): checks owed

Twenty-three small menu fixes; the in-game Players tab now changes a pad only after A. On the Nova (2026-12-21):
Players tab A-first, the folder picker's LEFT / RIGHT to the actions and its wrap, the Layout panel arrows after a
style change, and a tab swipe cancelled by the pad all passed.

- [ ] nx_333: a Carousel game with both play time and genres: pills and time fit the row.
- [ ] Dual screen with a controller: Panel / Game corner pills act only when the finger lifts on them.

## Build, CI and tooling fixes (chore/build-ci): checks owed

`checkCores` reads the core list from `cores/Makefile`; libretrodroid's native code builds for arm64 only; PR checks
also run the nexlocal tests, the native host tests and the tools' unit tests; core patches re-apply on a reset tree
after a pin bump or a patch edit; the device scripts use the Dev app's home folder and take serials from options or
the environment. Unit-tested and tried in a scratch folder and a Linux container; no core built, no device used.

- [ ] Device scripts with `NX_PHONE_SERIAL`, `NX_BRICK_SERIAL` (and `NX_HOME` when the home is on a card):
      `sync_test.py` and `state_grid.py` (phone and Brick), `pacing.py --state ... --work` and `slang_shaders.py`
      (the state loads, the auto state is back after the run), `wiiu_local_online.sh` with `HOST`, `HOST_GAME`,
      `JOINER`, the two `extra-art-*` checks with their arguments.

## Menu overlays fade in, touch buttons press (feat/modal-enter): checks owed

Dialogs, the Layout panel and the Pinned apps sheet fade in; the Layout panel's height eases; dialog buttons, top
icons and button hints shrink under the finger. Each part tried by hand on the Nova (2026-12-18), before two review
fixes: the Layout panel's ground now takes the travelling height, and the press reads its taps without redrawing the row.

- [ ] Fold (touch): the press on dialog buttons, top icons and bottom-row hints; a hint does not nudge its neighbours.
- [ ] A short window where the Layout panel scrolls (nx_333): the highlighted row still comes into view after a pick.
- [ ] Skin layout editor's Discard dialog and the top screen's cover, opened over a menu dialog: they show (a missed
      fade there is fine).

## Menu state split into controllers (refactor/app-state): checks owed

The menu's state holder was one 5,761-line class; the Layout panel, the searches, the lists' pad moves, the update
dialogs, the first-launch tips and the Download Play question, Settings' pad, first setup's home pick and the scraper's
view of the library are now in classes of their own, and its collectors start at the end of its construction. Code
moved only, with one change on purpose: one list now says which dialog is open, so a first-launch tip and "Keep
Download Play?" no longer show under a page's message dialog. Unit-tested only.
On the Nova (2026-12-21, debug build, pad): two cold starts land on Home built in full; R1 between tabs, list moves,
SELECT + RIGHT / LEFT stepping the layout with its notice, START's search and B, A launching a game from the list
and the quit returning to the same row.

- [ ] The Android games question, the update popup and a Problem over the menu: A and B answer, Back dismisses,
      nothing under them reacts; with two screens, a tap on the top screen's shelf starts nothing.

## Native safety fixes (fix/native-safety): checks owed

A refused core framebuffer no longer leaves a null one; game size reports from a core's own thread are read under a
lock; a microphone closed mid-disconnect is not written after it is freed; a dead netplay listener ends the session;
smaller GL, rewind and JNI fixes. Host tests cover the rewind budget, the lifted pointer and the listener; the rest is
by reading. On the Nova (2026-12-21): nine consoles (GL and Vulkan) launch, draw and quit with no framebuffer error.

- [ ] A GL core changing resolution mid-game (PS1 hi-res menus, a DS layout change at 2x+): one clean resize, no
      "Error while creating framebuffer".
- [ ] A Vulkan core (GameCube, PS2, Wii U): screen off and on until the surface is recreated: the picture comes back,
      no EGL error, graphics memory does not grow per loss.
- [ ] Dreamcast games that switch video mode, and a PS1 resolution change: size and aspect follow at once, also in
      fast forward; quitting a running Dreamcast game does not hang.
- [ ] DS mic game with the phone mic live: talking works; another app takes the mic: the game falls back to noise;
      quit right then: no crash or hang. Plug a headset in and out while live.
- [ ] DS / 3DS Screen shader Sharp with one screen unshaded at a fractional scale: even pixels. A multi-pass GLSL and
      slang preset looks as before; rewind on a large-state core still works.
- [ ] Netplay: host a lockstep match and a GBA link and join: connects as before; host and cancel leaves at once.

## One scroll for texts the pad reads: fade, 72 dp step, Scroll hint (chore/scroll-container): checks owed

Every text the pad scrolls now uses one piece (`rememberStepScroll`, `Modifier.nxStepScroll`, `withScrollHint`): one
72 dp step (the in-game message page stepped 66, the Details panel 60). Dialogs scroll by themselves, so every long
dialog text is read with UP / DOWN and says Scroll; the RetroAchievements Profile, an achievement's details (page,
Details panel, in game) and the Netplay panel's Join anyway and error texts gained pad scrolling; the App Drawer grid
and Game Tracker's pick lists gained the fade. Controllers are host-tested. Checked 2026-12-21 with About's Update to
dialog and long notes (a local feed): on the nx_333 emulator UP / DOWN step the text with both fades; on the Nova
(controller) the Scroll word shows beside the buttons and DOWN steps. The App Drawer on nx_333 fades at the bottom and
keeps the selected row clear.

- [ ] A long dialog on a short screen (nx_333, or a phone on its side): the main menu's update dialog with long notes
      and an error with a long text. With a pad: a third word Scroll beside the buttons, UP / DOWN
      move the text 72 dp a press, a held key keeps moving, a tap on Scroll steps down and returns to the top from the
      end; LEFT / RIGHT still move the light, A and B still answer. A short dialog shows no Scroll word.
- [ ] Two dialogs up (a Problem over a confirm): UP / DOWN move the front one only.
- [ ] In-game menu, a long message page, touch only (no pad): no hint bar change.
- [ ] Apps, RetroAchievements, Profile with enough unlocks to overflow (short screen): Scroll leads B Back, UP / DOWN
      scroll, B goes back; on a split window the Profile pane beside the page is unchanged (no pad scroll, by design).
- [ ] An achievement with a long description on a short screen, three places: Apps, RetroAchievements, a game, an
      achievement (Scroll hint + UP / DOWN); a game list's Details panel, Achievements tab, A on one (UP / DOWN scroll,
      B back to the same row; the panel has no hint bar); in game, Menu, Achievements tab, A on one (Scroll before L1
      Tab, UP / DOWN scroll, X still mutes, B back to its row). Each newly opened one starts at its top.
- [ ] Netplay panel on a short screen: Join a host running another game (Join anyway text) and a failure (error text):
      UP / DOWN scroll the text; while it overflows with a pad, Scroll shows beside Join / Back and beside OK; OK alone
      looks as before when the text fits.

## In-game menu model split into parts (refactor/in-game-menu-model): checks owed

Code moved, nothing should act differently: the menu's types, the session's flags with the root page, the app
settings and shader pages, the core's options, Shortcuts / Turbo / Button Mapping and the game panel left
`InGameMenuModel` for files of their own; the model keeps the page stack, the keys and the functions the game screen
calls. Two repeats went with it: one helper rebuilds the open pages, and one place tells the option rows' kinds apart
for LEFT / RIGHT and for a tap. Built and unit-tested only; nothing run on a device.
On the Nova (2026-12-21, debug build, a NES game, pad): Screen Sharpness changes only after A and steps in the live
adjust strip, Fast Forward Audio flips on A, the Controls page lists its rows, B backs out page by page and the game
resumes.

- [ ] In-game menu: L1 / R1 and the tab row step Achievements, Patches and Players; a patch that waits for a reset
      shows Reset game and it asks.
- [ ] Achievements tab: A opens one, UP / DOWN scroll it, X mutes, B back on its row, Y Locked only keeps the row.
- [ ] In-game Emulator page: an option that hides others keeps the highlight on its row.
- [ ] Session roots: a Wi-Fi netplay match (Continue / Leave only, no tabs), a Cable Link match and after it ends, DS
      local wireless on (Continue / Disconnect with the count / Quit) and off again, a Download Play client, Kids Mode
      for a kid (no Options).
- [ ] Two screens (Nova with the second display): the panel's All options opens Options, its Shader row opens the
      picker alone and B on its top level closes the menu, its Reset tile asks and Cancel resumes the game; in the
      panel a visual row changes in place with no strip.

## Tools tab renamed Apps, All Apps renamed App Drawer (chore/tools-tab-apps): checks and docs owed

Words only (the tab, the Layouts row, the paths in messages, Home's pinned words); checked on the Nova (2026-12-18),
Kids Mode included (the tab is hidden there, so only one APPS shows).

- [ ] Fold cover held upright: the tab words still fit with APPS.

## One settings list, modal frame, edge fade and segmented control (chore/ui-settings-list): checks owed

The in-game options draw through Settings' list, the value picker stands in NxModal's frame, the stack, Carousel and
tab row fades are one dithered mask, Netplay's tabs are NxSegments, and the drawers share their scaffolding. Built and
unit-tested only; nothing run on a device.
On the Nova (2026-12-21, debug build, pad): the in-game Display, Gameplay, Controls and Emulator pages draw through
the Settings list (a segment steps only after A, a switch flips on A); the Netplay sheet's Connection tabs are full
pills; the Layout panel opens as before.

- [ ] Shortcuts with no controller, a list long enough to scroll: the intro text stays above it. A locked Button
      Mapping key shows its value as text on the right.
- [ ] A left-anchored Carousel with games past either edge: the side fades show no banding over art.
- [ ] Details with RetroAchievements tabs closes with its content still drawn; "This game has no achievements." line.
- [ ] Netplay's Select host list: the same word list as before (34 dp rows, the selected word in the accent).

## Netplay sheet and Wii U local online fixes (fix/netplay-lifecycle): checks owed

The Join list drops a host that stopped and follows one that changed game; a Kids Mode lock closes the Netplay sheet;
the USB cable stops when the game after a handshake does not launch; the Wii U local server survives a cut-off or IPv6
packet, logs out a client that reconnects from the same port, frees its ports on a failed bind and compares sequence
ids across their wrap. Unit-tested (nexlocal over real sockets); nothing run between two devices.

- [ ] Two phones, Mario Kart 8 local online: a normal session; force-close on one phone and rejoin within a minute;
      the idle stop fires after both quit.
- [ ] Wi-Fi Join list: a host that stops leaves within about 5 s; a host that changes game shows the new one; the
      highlight stays on its host when a row above leaves; no flicker on weak Wi-Fi.
- [ ] USB cable: an ordinary host and join keeps the cable up in the game; B pressed as the link connects, then a
      relink.

## One pill list core, one keep-in-view, two pills that glide (chore/ui-pill-list-core): checks owed

`NxList` and List Home's list share one core (the glide, the pill, each row's selected and lit state, the tap, the
label), and the four effects that keep a selection in view are one. Nothing of those should look or behave differently.
Meant to be seen: the value picker's pill and the widget picker's app-row pill now glide between rows (150 ms) where
they jumped. On the Nova: the benchmark below, and the Games tab in List by eye (pill, steps, a wrap).

- [ ] Emulator Settings in a game list's Options keep the selection clear of both fades.
- [ ] Re-record the baseline profile (the list code moved between classes, so its old entries no longer match).

## Dead code removed (chore/dead-code): checks owed

Code no caller reached is gone: unused tile, list, tab-row and detail-page options in the menu, the built-in shader's
multi-pass framebuffers, the game view's own pad handlers, unused load paths and test-only members. Nothing should look
or behave differently. On the Nova (2026-12-21, shrunk perf build, before the last merges of main): nine consoles
(NES, FDS, GBA, PS1, Dreamcast, DS, N64, GameCube, PS2) launch, draw and quit with no log fault.

- [ ] Nova: the built-in Default and Sharp shaders on a software core, a GL core and a Vulkan core: the picture,
      Sharpness and Linear on and off while running and while paused; DS/3DS with a built-in shader.
- [ ] Nova: touch on the game picture still reaches the game; a RetroAchievements game loads on one disc game and one
      cartridge game.
- [ ] Two-screen Home: the top screen's background art still fetches quietly while browsing; a BIOS import from
      `Bios/<tag>` still copies.

## Pad skin drawn from one description in the game, the menu and the editor (chore/ui-pad-skin-one-drawing): checks owed

The game's skin view and the menu's canvas walk one list of draws (`skinDrawPlan`), worked out once per layout. The game
must look as before, pixel for pixel. In the menu and the Adjust buttons editor two things follow the game now: a
stick's knob is drawn over everything else, and an icon on a cap (MENU, START, SELECT...) sits on the game's pixels (at
most 1 px wider or taller than before). On the nx_phone emulator against `main`, pixel for pixel: a GBA game upright
and sideways at rest (identical), the main menu's pad at rest (only the MENU cap's icon differs). The rest is owed.

- [ ] A DS game on a fold's cover or a tablet upright: the two screens' holes and the black beside the touch screen; on
      a phone the one hole. A flat fold board: no seam where the hinge row was.
- [ ] The in-game menu open in a skin, the strip's shortcuts set and unset, the stick / d-pad swap, a fold: each
      redraws at once.

## Game shortcuts on the phone's home screen, issue #360 (feat/home-screen-shortcuts): checks and docs owed

Unit-tested only (menu rules, shortcut launch, recents, missing games); not run on a device yet.

- [ ] Fold: both screens; a crash or hang notice after a shortcut's game keeps the menu up.
- [ ] Launch cover (Fold, Nova): black with the game's wheel (its name without one) from the tap until the game, cold
      and with the menu open in the background; no menu frame on the way in or on quitting home; a refused launch
      (ROM gone, Kids Mode locked) lifts it to show the message. Nova with the menu on the second display: only this
      window is covered, the menu there may show a moment (decide whether it needs its own cover).

## Hidden Home tab keeps nothing (chore/hidden-home-no-shelf): checks owed

With Layouts → Home → Visible on Hide, the menu reads and builds nothing for Home (recents, save state frames, shelves,
the month's stats) and lets go of what it had; shown again, Home builds as on a launch. Home still builds when it is the
only tab left. On the Nova (2026-12-21, debug build): Visible off leaves only the Visible row and the tab row loses
Home, Games and Apps work; Visible on brings the shelf rows back and Home shows Continue, the month's stats and Most
played in full.

- [ ] Nova, perf build, Home hidden: return from a game and bring the app to the foreground; compare the time to the
      menu's rows and the main-thread work against Home shown (no play-time window query, no save state frame reads).
- [ ] Two screens (Fold, Nova) and the tablet dock with Home hidden then shown: the top screen and the dock's Most
      played follow as before.

## Touch Controls: Hide (feat/hide-touch-controls): checks owed

Emulator Settings / Game Settings / in-game Options → Controls → Touch Controls (Show / Hide, per console, per game).
Hide lays the game out as with a controller connected; Back opens the menu. Tried by hand on the Fold (2026-12-18):
works; the boxes below are not ticked one by one.

- [ ] 3DS, portrait and landscape, Pad skin On and Off: Hide leaves no buttons, the screens get bigger, a touch on the
      bottom screen reaches the game, Back opens the menu, Show brings the pad back at once.
- [ ] Controller connected: no change either way; a clip-on controller in portrait keeps its room below the game.
- [ ] Hide set, a controller attached, then the controller goes: no pad comes back, the toast shows once.
- [ ] 3DS stylus mode on, then Hide: a tap is still a direct touch.
- [ ] Dual-screen handheld and the Fold half-folded: the second screen's picture follows Hide and Show.

## Widgets page (feat/widgets-page): checks and docs owed

Run on the nx_333 and nx_phone emulators (API 35) and installed on the Nova: add, the allow prompt, cancel, setup OK and
cancel, sizes, the loop, rotation. Not yet checked:

- [ ] Fold (cover, inner, both ways round) and a tablet (Tab S10 FE): 60 dp cells, the width decides the columns, the
      grid centred; a widget wider than the grid is drawn at the grid's width and is its stored width again on the wider
      screen; a rotation keeps the widgets and Edit's step.
- [ ] Nova with the menu on the second display: no Widgets page in the loop (L1 from Home goes to the last tab); back on
      one screen, it returns; Add widget open at that moment closes.
- [ ] Widgets: Cancel at a required setup screen only the system may start (the host's route), and the allow prompt on
      Android 14 and 16: nothing added, no stray ids (dumpsys appwidget, host 0x4E58).
- [ ] Auto Backup onto another phone: the Widgets setting kept, the page empty.

## Held L2 / R2 letter jump (feat/held-letter-jump): checks and docs owed

Checked on the Nova: a held L2 / R2 keeps jumping by letter.

- [ ] Fold and a Bluetooth pad: a held L2 / R2 repeats (a pad whose triggers are axes only may send one press).

## Startup crash on a huge live-game file, issue #362 (fix/live-record-size-cap): checks owed

Unit-tested only (a 70 MB file is deleted unread). No emulator could run in the cloud session (no KVM, arm64-only APK).

- [ ] Arm64 emulator matching the AYANEO Pocket Air Mini (Android 11, 2 GB, 256 MB heap growth limit, 1280x960), on the
      Mac: `tools/device-checks/live-record-oom-check.sh setup`, then `check` with the v0.9.0 APK (expect CRASH) and
      with this branch's githubPerf APK (expect PASS: starts, the 70 MB file is gone).

## Listed in Android's Default home app (fix/home-app-listed): checks owed

- [ ] Fold (One UI): after a plain install NX Redux is in Settings -> Apps -> Default apps -> Home app, no "which home?"
      prompt; picked there, Home opens it; Use as home screen Off hands home back and the app is still listed after
      it is opened again.

## Menu smoothness and memory (perf/menu-smoothness-memory): checks owed

Measured on the Nova only (`tools/device-tests/ui_bench.py`, perf build).

- [ ] Fold or a phone with a pad skin: launcher memory with a game in front, before and after (the skin boards never
      drawn are released while the menu is hidden; unit-tested, not measured on a device).
- [ ] Fold, folded and open: after a game quits, a rotation or a fold still finds its board at once.
- [ ] Fold + tablet: a greyed Grid tile (Home Grid, a games Grid) looks as before at rest and while it fades.
- [ ] Any pill list (Games List, an options menu, the in-game menu): the pill's ease-out reads right on a 120 Hz screen.

## Skin held upright: Layout icon alone (fix/skin-upright-top-icons): checks owed

Checked on the nx_foldcover emulator: upright with the pad skin, the top row keeps the Layout icon alone and the tab words
fit; sideways with the skin and both ways without it, unchanged.

- [ ] A tablet upright with the two-screen skin (Tab S10 FE, the unfolded Fold): the Layout icon alone now, as without
      the skin; Recent and Search through SELECT and START.

## Top row toggles, lower rows with a pad, layout shortcut sides (fix/top-row-layout-toggles): checks owed

Installed on the Nova, the Fold and nx_333 (debug controller flag) while it was built; the final build is not yet checked
on a device. Docs: nx-redux-docs #125.

- [ ] SELECT + Left / Right with the Layout icon hidden steps the layout, vertical left and right included.
- [ ] Nova and the Fold with a pad or the skin: 35 dp rows, tab words and hints not clipped, pinned tools' ring inside the row.
- [ ] Nova on two screens: the shortcut skips the vertical steps and the stored side comes back on one screen.

## Turbo follow-up: release fix, Shortcuts under Controls, TA / TB Turbo (fix/turbo-release-and-hold): checks owed

Checked on the Nova with a key trace: Hold Turbo with B held, both orders; GBA on gpSP with TA / TB Turbo at Emulator
and at App. Checked on the nx_nova emulator with a key trace: the skins' turbo caps on gpSP, mGBA and Gambatte at
Emulator (X / Y / L2 / R2 reach the core as themselves) and at App (A / B turbo; L / R turbo on mGBA only), and a touch
Hold Turbo button. Docs: nx-redux-docs #123.

- [ ] A touch Hold Turbo held while the touch buttons change (needs two fingers: a real phone).
- [ ] A GB/GBA link session that ends while X is held at App: the release lets X go.

## PPSSPP 2.0.1 (chore/ppsspp-2.0.1): matching changes owed

Checked on the Nova against a v2.0 build from the same states, on Vulkan and on OpenGL: Tekken 6, GTA Vice City
Stories and Patapon 2 auto states from older pins load and play on, a v2.0.1 state saves and resumes, the same CPU
load and the same frame rates as v2.0 (GTA Vice City Stories holds 60 fps on OpenGL and dips to the high 40s on
Vulkan, on both pins). Three cheats turned on are all kept in the core's cheat file (0011); Max Scale 3x to 1x
during play redraws at once, 1440x810 to 480x270 (0013). Audio sounds fine by ear. Nova + Fold, Tekken 6: the battle
lobby meets over the Wi-Fi (`psp_cable.py` `nocable`) and over the cable, and after a pull both meet over the Wi-Fi.
The source mirror is pushed.

- [ ] PSP cable, the rest of `psp_cable.py` with both phones on adb: the lobby meeting again on the cable after a
      replug (the cable came back up, but Android's USB attach put the main menu over the game), `idle`, `late`.

## Core bumps later (from the 2026-12-15 scan)

Each is evaluated again at bump time against the head then current, one PR each plus the matching nx-redux PR.

- [ ] gpSP 5819380c → head (32 commits on 2026-12-14, about 2026-12-18/19 if upstream stays quiet): CPU fixes in the
      interpreter and both dynarecs (LDM/STM ^, Rd = PC, PC + 12 reads, FIQ banking), the BIOS Div hang, SIODATA8
      offset, RFU and serial hardening. Patches are nx-redux's and shared, pins must match: drop 002 and 007
      (upstream has queues of 32 and the bounds checks), cut 001 to the forced WAIT that tells the game of a
      disconnect, re-make 004 SIO lockstep. Checks: old states, audio by ear, Wi-Fi adapter (Union Room, with a
      disconnect) and Cable Link (trade or battle) Nova ↔ Brick and phone ↔ phone.
- [ ] Gambatte 77f2567d → head (25 commits, with gpSP): state fixes (same bytes every save, RTC only when the cart
      has one, OAM / PPU / timer resume, frame-blend kept), noise LFSR fix, one-pass state load. Old states load
      through the labelled parser, but older cores refuse the new longer states: phone and Brick move together.
      Upstream's new link interface needs a frontend API libretrodroid lacks, so the link stays on net_serial; 002
      still applies. Checks: old GB/GBC states (and an RTC game), new states, GB link Nova ↔ Brick, audio.
- [ ] FBNeo 7d4e059d → head once the PlayStation / ZN / System 10-12 drivers and the dynarec settle (66 commits by
      2026-12-15): SSF2 QSound byte order, YM2610/2612 pan after a state load, Model 2 pitch. Checks: SSF2 audio, a
      Neo Geo state, one MIPS3 game, a ZN or System 11/12 game's speed, input names against saved remaps.
- [ ] Mupen64Plus-Next: skipped at 15bada85; its one new commit (EGL display ownership) changes nothing on Android.
      Take it with the next bump that has real changes.

## Settings root, Layouts pages, framed margins (#320): checks owed

Checked on nx_333 (Settings root, Layouts → Home) and the Nova (pinned tool ring clears the frame; framed margins on
Home, the game lists, Tools, Settings and the in-game menu). The Fold counts as checked with the Nova. Docs #122 has
the breadcrumb line.

- [ ] Flip: the 5 dp framed margins on Home, the game lists and the in-game menu.

## One text size, Text size removed (#319): checks and docs owed

Checked on nx_333 and the Nova: everything at Large, Appearance without Text size, the in-game menu, and first setup
(Get started to Step 1/11, B back to Welcome). The Fold counts as checked with the Nova. Docs #122 merged, with the
Settings and setup screenshots retaken on the Nova.

- [ ] First setup's Bottom screen step on a two-screen device (the Nova with its second screen, or the Flip).
- [ ] Small-screen and Flip checks owed from #314: landscape skin stays left-anchored as hints come and go; 68 dp
      Tools tiles.

## App drawer: hide apps, Show hidden, icon style (feat/drawer-hide-apps): checks owed

- [ ] Regular weight on the Nova: Settings section words, in-game menu option words, the keyboard, the game info
      panel's description, dialog descriptions.

## Notifications on the panel colour (feat/notification-panel): checks owed

Checked on the Nova: the layout tip on the panel ground with the larger padding, Close in the teal accent.

- [ ] Fold (cover and inner) and nx_333: the toasts and the pill top-centre over the pad, and in the corners with a
      controller; a long toast wraps inside the width cap with the new padding.

## Arcade logo (feat/arcade-logo): checks owed

Checked on the Nova: Consoles Carousel, Arcade focused (accent colour) and as a neighbour. Docs menu demo
(nx-redux-docs #116) and handheld logo (nx-handheld #362) changed in their own PRs.

- [ ] Nova, still to look at: Consoles Grid / List / Backdrop layouts, the game panel and the top picture (dual-screen
      attachment was off).

## Shader Input (native tag, Auto / Native / Full): device checks owed

Checked on the Nova (New Super Mario Bros., Patapon 2, Street Fighter EX Plus Alpha on SwanStation): CRT Geom on Auto
draws at 1x and Fast Sharpen at Auto's upscale, Native and Full override both ways, on DS and PSP; Shader Input and the
picker re-pick the 3D resolution mid-game; a game saved with `crt-geom.slangp` loads the `-native` preset at 1x; a
player's `nxtest.glsl` gets the upscale and `nxtest (native).glsl` 1x; Display ends Shaders, Debug HUD and the Shaders
page lists Shader Input and Shader Screens; SwanStation on Native at 2x feeds the shader 1x (scanline spacing as at 1x).

Also checked on the Nova with the dual-screen attachment: Save writes the `-native` path for a game saved under the
old name; PS2 (Ace Combat 5) and Saturn (Mega Man X4) on Native at 2x / 4x feed the shader 1x; SwanStation on Native
feeds 1x on the hardware and Software renderers and with Box downsampling; a 3D Resolution change in the menu leaves
the held picture as it was; the panel's Shader tap opens the picker (B walks back to Options) and DS Shader Screens
changes live; the preview strip re-picks the 3D resolution once per native / full flip (the core is held there, on
dual screen too).

- [ ] A PlayStation game with an interlaced (480-line) menu on SwanStation, Native at 2x+: the shader gets 1x.

## Mic button per game (feat/mic-button-setting): checks and follow-ups owed

DS and 3DS games have a Mic button row in Game Settings → Audio (per game, default Hide; the old app-wide switch is the default for a player who had it on); the Mic tile and the Toggle mic binding follow it.

- [ ] Device: the Fold cover (no game panel beside the menu): Game Settings → Audio → Mic button → Show, the pad draws the button; the Mic tile agrees on the Nova's dual screen; Hide turns the mic off.

## Layouts settings reorganised (feat/layouts-settings): checks owed

Wired: each page's Info group (phone single screen only), Page title groups, Top row Tabs / Recent / Search, the Carousel end swipe; Extra info, Game info and Page title retired from the menus (kept only for the one-time migration). Setup simplified on the same branch: no page title / hints page, layout pages with only Layout, Orientation and Art type and the nx_nova reference screens as pictures, buttons in the bottom row, the menu pad hidden until its page, the d-pad stepping through a layout picture.

- [ ] Settings' tablet check uses the whole window (Home's face rule): check it agrees with Home on the Fold unfolded and a tablet near the 600 dp line.
- [ ] Device look on the Nova, the Fold folded and unfolded (Info rows leave on the tablet), nx_333: Info toggles in captions and name lines, Home's reasons without time, title parts hidden in place, the lone tab word, hidden Recent / Search icons, the Carousel end swipe (Home, a tab, the Games tab).
- [ ] Carousel end swipe "settled" is the selection resting 350 ms (CAROUSEL_SETTLE_MS): tune on the device if a long glide lets a swipe through.
- [ ] Setup on a tablet: the bottom row's buttons and hints, a layout page's side picture (600 dp or wider) or the picture under the rows, the d-pad stepping through it.
- [ ] A DS game on a phone without the mic button: MENU alone, no well (the skin row fix); check a 3DS and a Dreamcast pad (pairs losing a button) on the Fold.

## Extra folder games' art in the home console folder (feat/extra-art-home-media): checks and follow-ups owed

- [ ] Device check by hand: an extra offline (SD card ejected) keeps its art in `.sources` through a rescan or a bulk
      fetch, and moves on the next one once it is back (adb cannot unmount the card; the rest is automated in
      `tools/device-checks/extra-art-trigger-check.sh`, all passing on the Nova).

## Layout panel and Art types (feat/carousel-art-types): checks and follow-ups owed

- [ ] Device checks: Fold cover and inner, two screens, a tablet, an upright phone's Landscape Grid, and migration from
      a stored Backdrop / Carousel style (the Layout panel, its Art type rows and the Backdrop switch pick up the old choice).

## Tabs on top, Home's frame on every page (feat/home-tabs-top): checks and follow-ups owed

- [ ] Device checks: the tablet Games tab and console lists (Grid, Carousel) on the Fold inner screen; the Nova's two
      screens after the latest top-screen changes (hero background, synopsis, play line); a real tablet (Tab S10 FE).

## Card sizes, cut-out rows, small screens (feat/card-size-tuning): checks and follow-ups owed

- [ ] Device checks: the Nova (with its second screen), the Fold cover and inner, the tablet; Carousel, List and Grid in
      every art type against `reference-screens/`; the main menu Layout panel on each tab (Consoles' Orientation row).
- [ ] Optimize images on a real library: Mixes trimmed of their clear edges in place, nothing lost on a SAF home.

## In-game menu tabs, the panel's shader picker (fix/ingame-achievements-players-tabs): checks owed

- [ ] Players tab on the Nova with a second controller: LEFT / RIGHT step a slot's pad, the join note under the rows.
- [ ] 3DS on the dual screen with Shader Screens Both: the shader preview takes the panel down and its strip sits over
      the touch screen; the Fold's cover / inner split too.

## Android game Rename, Change art console search and states (feat/android-rename-search): checks owed

- [ ] Fold check: Rename an Android game, Change art's searching and nothing-found boxes, the Looking… tile, Which
      game is this? → ScreenScraper → Search another name → Which console? (cover and unfolded).
- [ ] Dual screen (Nova): Search another name with the menu on the second screen and Android's keyboard chosen: the
      NX keyboard opens there and the hint bars step aside.

## Scraper matches, tabbed Change art, square art (feat/scraper-matches): checks and follow-ups owed

- [ ] Device review by the user first (Nova, then Fold): Change art tabs per kind (L1/R1, the hint row,
      ≡ Delete, Y Which game is this?, a MATCHED row, Search another name), the full-screen panel in landscape and
      portrait, Reset artwork by kind (Delete and turn off), the SteamGridDB key tip and its Get a key link, square
      Grid and Carousel tiles (narrower game Carousel cards: spacing, swipe), wide Home tiles taking square art.
- [ ] ScreenScraper: confirm the live API answers a game lookup by gameid (sent together with romnom + systemeid).
- [ ] Device check (Nova) of fix/change-art-refresh: a Change art pick over the same file (Square, Mario Kart 8) shows
      the new picture at once in game lists (every art type), Home tiles, the top screen, Game Switcher and backgrounds
      (file homes only; see the SAF follow-up in the Art type section). Extra folders' own art is not covered.
- [ ] For the user to decide: a deleted 2D box still counts as a box, so a missing 3D box is not fetched for that
      game.
- [ ] Device checks of the later parts: Fetch missing details (info-only lookups), SteamGridDB Square / Landscape /
      Portrait / Hero switches and their "none" memory, Optimize images (Settings → Storage) on a large library, WebP
      art read by the handheld after Device Sync (hero folder included), Android apps' art in
      `Roms/Android (ANDROID)/.media` (first-start move from private storage, 2D box / wheel / 3D box from a fetch),
      Backdrop and List backgrounds (Hero first, right-aligned on tall screens), Portrait in the Backdrop box chain.
- [ ] Android 8–9 device: screenshots stay PNG (lossless WebP needs Android 10).

## Multi-disc playlists (#284): device checks owed

- [ ] Multi-disc in a read-only extra folder (one game, discs swap through the launch-time playlist).
- [ ] A Saturn or Dreamcast set: the written .m3u boots and swaps discs; the DC VMU and Saturn .bkr follow it.
- [ ] Device Sync to the Brick: the .m3u and the renamed saves arrive, and the Brick lists the game once.

## Home revamp (#283): checks and follow-ups owed

Checked on the Nova (one screen) and on the emulator at the Nova's size: every Home layout, the Games tab and a
console's list in every layout, the Tools grid and drawer, This month, SELECT + Left / Right, L2 / R2, Page title off.

- [ ] The Fold (cover and unfolded): Home in all four layouts, a console's list, the Tools grid.
- [ ] A tablet (Tab S10 FE) on its side and upright: Home's dock and chips, the Games tab's Grid top block.

## 3DS Disable Right Eye Render, Accurate Multiplication off: device checks owed

Checked on the Nova: the option reads back from the probe; Mario Kart 7 holds 60 fps on both APIs at 1x and 3x.

- [ ] Disable Right Eye Render on by default: no flicker in Super Mario 3D Land, New Super Mario Bros. 2, Mario Kart 7,
      Pokémon Ultra Sun and a few others, watched on screen.
- [ ] A stereo 3D mode on with Disable Right Eye Render on: both eyes still drawn.
- [ ] A game with Accurate Multiplication off: no new lighting or shadow glitches (saved per-game configs keep it on).
- [ ] Graphics API Auto on an Adreno phone (system driver, then a custom one): the 3DS starts on Vulkan; a game that
      fails there falls back to OpenGL ES.

## DS / 3DS suggestions from #276: later

- [ ] Custom screen sizes: a bigger main screen and a smaller second one than the layouts offer now, without switching
      layouts (asked for small phones).
- [ ] PNG overlays (CRT frames and the like) on DS and 3DS: hidden today because the app places the two screens itself.
      Unlike a shader they stack with 3D Resolution.

## Shrunk release build: device checks owed

The release build is now shrunk (not renamed) and ships a baseline profile. Checked on the Nova on the perf build: the
menus, and one launch, picture and quit for 20 consoles (`tools/device-tests/launch_sweep.sh`). Still open on a
shrunk build:

- [ ] In a game: rewind, an option kept by Save Changes.
- [ ] RetroAchievements: signing in from scratch, an unlock.
- [ ] Netplay (one Wi-Fi session), Device Sync, a cable link.
- [ ] Scraping a collection (perf build).
- [ ] An update does not install over a running game.
- [ ] Perf build: a BIOS import, a custom GPU driver install, a save transfer.
- [ ] The in-app update on the signed github release, and a first start on a clean install (onboarding).
- [ ] The Fold: start, both menus, one game each.

## Menu memory and layout rule: device checks owed

Passed on the Nova (one screen, 2026-12-01/02): memory after browsing 240 MB -> 167 MB, 145 MB hidden behind another app
(debug build); cold start about 1.15 s -> 0.85 s; List stepping smoother; the two-line game list header, the solid genre
tag, the Grid tile with its name alone, the dimmer Backdrop and Consoles List controller, tabs and hints with Page title
off. Passed on the Fold: unfold / rotate / refold with the pad skin, no hitch.

- Memory under a running game, in three states: plain, Kids Mode locked, a scrape or Device Sync running (the release
  5 s after the last menu screen stops); the same with the dual-screen attachment while an app holds one screen.
- Home and straight back, then scroll a Grid: pictures refill, generated art is kept (cache/abstract), pads prefetch.
- The layout rule, each setting toggled on every layout of every tab, a console's list and the Game Switcher, on a
  handheld and a phone: Page title, Button hints, the Info groups, Home stats; touch only versus a controller on a phone
  (game lists keep the bar's row); two screens: Consoles vertical Carousel keeps its spacing, Games <-> Consoles in List
  keep their rows.
- Game list Carousel and horizontal Backdrop: Info toggles off and two screens never move the selected card.
- Game Switcher, List view: the header's one line, same as a console's list.
- Fold: a List background larger than the screen through unfold and rotate (no blink); fold and unfold within the
  first second after launch; Appearance -> Pad skin stepped through every pack (memory settles near one pack).
- A flip phone, if lent: its three boards, about 35 MB of skin.
- Android 8 / 9, if available: Continue cards with trimmed resume frames.
- New art is stored smaller (3D box 768, grid 512x768, hero 1440x480): a game with a hero and no save state in the
  Game Switcher and on the Continue card; the Fold's List art boxes.

## Menu polish pass: device checks owed

Passed on the Nova (one screen, 2026-12-01): the options menu's group names in one column (7 and 8 items) and two
(9, the right column starting a group), nothing scrolling; the Details panel opening on Details, its screenshot with
the 3D box on the corner, the facts beside it, both tabs' gutters, L1 / R1 in the tab row; the game list header
("0 of 27 · Next: Midway", "Today, 18s total" under it); the Games tab's hints (Options, Netplay, Details) and none
under the Search keyboard; Home's Grid ending level with the Games Grid; the Title and hints pictures in Settings.

- [ ] Options menu of a game in a collection, long enough to scroll: the selection clear of the fade, a column keeping
      its place when the selection leaves it.
- [ ] Emulator from the Games tab, a search and a collection, on consoles other than Game Boy Advance: the list stays
      on the game, the choice holds after a restart.
- [ ] Details panel after a real sign-out: no Achievements tab, prompt or error; with it open, stepping through games
      not visited yet keeps it open on those with details and closes on one without.
- [ ] Two screens, an empty DS or 3DS console: the top screen's stats line (may read "1 game").
- [ ] In-game menu on a 3DS top screen under a skin: the selected word clear of the fade; a long option description
      fading where it scrolls.
- [ ] Details panel, two screens: achievements only, "X Achievements", no row in the menu for a game without a set.
- [ ] Details panel's tab row: L / R badges under a pad skin with no controller; nothing on touch alone; a phone
  upright and the Fold's cover screen, where the panel stays under 360 dp.
- [ ] Hints with a pad: longer tab words, and Jump taking a free slot.
- [ ] Word blocks beside a level (a wide screen) and under a pad skin sit right on the hint bar's row.
- [ ] RetroAchievements lists, the file picker, first-run pages and Artwork's own list pages on a wide window: DOWN to
      the last row and a fling end the same, right on the hint bar's row, no fade over it.
- [ ] The narrow Settings form and the narrow Layouts group fill their height.
- [ ] No touchscreen (TV build): no top-right icons, the Kids Parent icon kept, Recent and Search hints shown.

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

## PSP ad hoc over the USB cable

To fix (both reproduce with `tools/device-tests/psp_cable.py`, checks `late` and `replug`):

- [ ] A cable plugged into a running Wi-Fi lobby drops the lobby: as the cable starts the link logs `left`, `serve off`, `log in again`, though a running session should be kept. Looks like Android's USB dialog pausing the game; not traced in code.
- [ ] A pull and a re-plug within about 10 s: the host-side phone reports `cable up` 2 s after the plug on a cable
      that is not linked yet, moves onto it and serves alone, then goes back to the Wi-Fi about 20 s later. Cause:
      `DsCableAuto.step` answers UP on the pulled cable's old link as soon as the phone is seen again. The step can be
      host-tested; the fix needs both phones to prove.

Still owed:

- [ ] Quit crash seen once on the Fold: SIGSEGV in PPSSPP's `DrawEngineGLES` constructor under `retro_unload_game`, a quit before the game finished booting behind a USB dialog.
- [ ] From review, not seen on a device: the Wi-Fi lost mid-game is never told to the runner (`LaunchPipeline`
      `onLost` only clears `pspWifi`; `pspWifiUpdate` sends nothing for no address), so with a cable coming the
      election may serve alone on the old Wi-Fi address after the hold. A fix would send both addresses as empty on a
      loss with no cable session; a brief Wi-Fi drop would then clear them too, so it needs two phones to prove.

## Skin review pass (DS / 3DS SWAP in the strip, every device's boxes): device checks owed

- [ ] 3DS: SWAP sits in the middle of the touch shortcut strip and swaps the screens; no SWAP left on the pad.
- [ ] Fold 8 Ultra inner screen sideways, flat: every console on the dual-screen board (game over the hinge, controls under it), the menu too; half-folded the same with the hinge drawn.
- [ ] Fold inner screen upright, flat and half-folded: controls 12 dp up, DS columns, the GameCube's two-pad blocks; 3DS / Wii U bottom screens as the N64's / GameCube's.
- [ ] Flip cover screen sideways (near square, no crease): one-screen games keep the landscape shell, not the dual-screen board.
- [ ] Phone, tablet, Fold cover, Flip inner, each way up: a console of each kind looks as on its review sheet (nx-skins `renders/review/`).

## Review round 3: device checks owed

- [ ] RA: revoke/sign out mid-game, unlock, sign in, sync → the unlock arrives; quit right after an unlock → no toast during the quit.
- [ ] Merge a split console in the home summary → play time follows the games. (Nova 2026-11-22: not run, every game is in the read-only SD extra.)
- [ ] SAF home (Play build): the scrape and sync files beside the games are still written.
- [ ] gpSP Wireless Adapter phone↔Brick (Union Room trade), phone host then Brick host; patched phone with an older Brick build still connects.
- [ ] N64 netplay input still arrives after pause and resume (two devices); a game from a picked file still opens.

## Game info from ScreenScraper

Device checks still owed:

- [ ] Device Sync phone↔phone/handheld carries `.media/info/` for home games; the receiver shows it without re-fetching.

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

- [ ] Existing skin tweaks from before the upgrade still land where they were. (AYANEO 2026-11-22: no pre-upgrade tweaks there.)

## Wii / GameCube netplay (Dolphin NetPlay, phone to phone)

Passed on the Fold (host) and the Nova (joiner): Double Dash and Mario Kart Wii races in sync with player 2 on the
joiner (Classic Controller on Wii), the lower of the two internal resolutions, leave mid-race both ways, the background
grace, the host's 60 s limit with no joiner, a quit while the joiner is still connecting, the host's save written back
and the joiner's untouched, the Netplay sheet, a phone hotspot. Still owed:

- [ ] A dump of another revision or region with the same file name: "different copy" on both sides, then the end dialog.
- [ ] Two phones of other GPU families (Adreno against Mali or Xclipse): sync held only across two Adreno phones.
- [ ] A Nunchuk or MotionPlus Wii game over netplay (motion goes in the synced Wiimote state, untested).

## Dolphin (GameCube / Wii) multiplayer: untested

GameCube and Wii pass with 2 controllers (Double Dash, NSMB Wii sideways). Still untested:

- [ ] 3 and 4 controllers at once (GameCube and Wii)
- [ ] Wii Classic Controller in multiplayer (e.g. Mario Kart Wii)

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
- [ ] RetroAchievements: Sync now from the menu while a game earns an unlock (dual-screen menu): the unlock is kept (RA not signed in on the dev app)

## Review performance fixes (PR #103): device checks still owed

Already passed on the Nova:

Art fetch (real library, a few hundred games):

Game and video:
- [ ] A System buttons binding works in game, also after changing it in Settings and returning to the running game

Menu:
- [ ] Dual screen: moving through large merged consoles feels smooth (Nova 2026-11-22: no merged consoles there)

Kids Mode:

## Repetition extraction (PR #105): device checks still owed

Already passed on the Nova: GBA, DS, PS smoke; GBA, PS2, GC, Wii, PSP, 3DS, DC and N64 run, hold under the menu,
survive Home and return, quit, and load their auto state again (slot 9).

- [ ] DS/3DS hat d-pad and L2/R2 as axes; GC and DC analog triggers; DS/3DS face and L2/R2 keys (axes need a pad with a
  hat and analog triggers; DS R2 and 3DS A keys reach the cores, Nova 2026-11-22)

## Security fixes (Device Sync confirm, update check): device checks still owed

Needs two devices. No protocol change: an older build on the other side still syncs.

- [ ] Phone ↔ phone over the cable: each confirm page shows the other's IP, matching the IP that device shows for
      itself.
- [ ] Phone ↔ Brick (Wi-Fi and cable): the same, both ways
- [ ] An old build on the other side still syncs, in both roles (old server: A here, then it runs; old client: A here
  within its 30 s wait for READY)
- [ ] Unattended `sync_test.py` against the Brick presses A on the Brick's confirm screen and finishes

## AppState and GameActivity splits: device checks still owed

Already passed on the Nova (AppState split): the menu starts with Home and Continue; Continue launches the game; the
in-game menu opens; quitting returns to Home with play time refreshed; the Tools tab opens the Apps drawer.

Menu side (AppState split):
- [ ] A large Fetch art run on a large library: the menu and the open list refresh once after results stop.

Game side (GameActivity split):
- [ ] N64 with a hi-res pack launches from the menu.
- [ ] Back before the first frame on PS2 quits cleanly.
- [ ] Wii: Motion recentre; a second pad claiming a port.
- [ ] DS 3D resolution: Auto follows rotation and fold (the Fold); the software-fallback notice.
- [ ] A SAF cue/bin with a missing track still refuses with the error (the Nova has no SAF home or folder)
- [ ] 3DS then Wii in a row (and back): motion works in the second game; the 3DS tilt stops after quitting (needs phone motion)
- [ ] Touch shortcut buttons in a netplay game that is not DS or 3DS (speed shortcuts hidden).
- [ ] 3DS New Controls Auto reads the title (needs the drawn pad).

## Review round 2 fixes: device checks still owed

Already passed on the Nova (wireless adb): GBA, DS, PS smoke; GBA, PS2, GC, Wii, PSP, 3DS, DC, N64 run, hold under the
menu, survive Home and return, quit and reload slot 9 (8/8); save then quit at once ×3; Wii quit ×3 in 5–6 s.

- [ ] Remove an extra on a large library, then rename / hide a game during the re-index: no stall (the Nova's SD extra is its only ROM folder)
- [ ] Art fetch on a big library: the menu stays smooth on each art flush; art results during a rescan are kept.
- [ ] Launcher mode: change Pause when unfocused and return: it applies (both directions in multi-window).

## MSU-1 / MSU-MD (PR #147)

Device checks still owed:

- [ ] Play build (no All files access): an MSU-1 pack streams.
- [ ] Device Sync of an MSU pack in an extra folder: the folder arrives whole; a loose set's `.msu`/`.pcm` or cue and tracks travel with its ROM.

Follow-ups, after #147:

## PS2 (ARMSX2 3.0.3): device checks owed

Device checks still owed (the areas the core patches touch):

- [ ] Memory cards: save in game, quit, relaunch → the save is there; a card from an older pin still loads. (Nova 2026-11-22: card unchanged across quits and a kill; an in-game save needs play to a save point.)
- [ ] Two players: second controller claims port 2 and plays.
- [ ] 16 KB pages (nx16k): a PS2 game starts and runs on 3.0.3.

Left on the devices (2026-11-16):

- [ ] Nova: Debug log on; `/sdcard/NXRedux/drivers` and the installed drivers from the GPU driver tests.

## Codebase review (comments, stale code, repeated code, simplifications, AppState split): device checks owed

Checked on the emulator only (GBA game starts, draws, quits; first setup up to Permissions). On real devices:

- [ ] Custom GPU driver: add a package from a zip on Android 9–12 (needs a device on 9–12). Nova passed with Turnip v26.0.0 R8 (2026-11-23).

## Dreamcast: HLE BIOS when dc_boot.bin is missing

- [ ] No `dc_boot.bin`: a disc boots on the HLE BIOS, the notice shows on the first launch only.
- [ ] With `dc_boot.bin` back: the real BIOS boots, no notice.
- [ ] An auto state made on HLE resumes with the BIOS present (and the reverse).
- [ ] Netplay with no BIOS on one phone: the session starts, both sides on HLE, no drift.

## Wii U on Cemu

Device checks owed:
- [ ] Fold: Performance 2x on Mario Kart 8 draws right; fold/unfold and a second display mid-game keep the launch scale.
- [ ] Fold inner portrait and half-folded skin (round 13 layout); phone landscape with a skin starts Single screen (the TV alone).
- [ ] In-game menu after SWAP hides the lower-glass screen (3DS, Wii U).
- [ ] Core message toasts: no noisy core floods (a long shader compile, the FDS disk swap, Azahar wireless on a second display).
- [ ] Release build: a Wii U game starts on the Cemu core from CI.
- [ ] Extra controllers as Pro Controllers: two-player Smash; a slot set to Empty on the Players page unplugs its Pro Controller. Passed on the Nova: Donkey Kong Country: Tropical Freeze and Mario Kart 8 two-player, and an 8BitDo joining at Mario Kart 8's menu. An 8BitDo Ultimate 2 in Switch mode reports its bottom button as B, so its A and B land swapped.

Follow-ups:

## Wii U Local Online (nexlocal, cores/patches/cemu/0007)

Checked on two Retroid Pocket Novas: Mario Kart 8 Worldwide, Regional and Friends rooms and races, a full Worldwide race on the phone-hosted server, the election (staggered and simultaneous starts, a host quitting mid-session), the game reconnecting to a new host without a restart, Local Online off by default (nothing runs), another game told "no server". Big Screen on a Nova with a DisplayPort screen: unpicked, the TV on the DP screen and the GamePad on the built-in one; SWAP swaps and saves.

Device checks owed:
- [ ] Three or more phones; a phone on the host's hotspot; the Fold as one of them.
- [ ] The Wi-Fi lost or changed mid-session (the host's address changes).
- [ ] Without online (Local Online off): another online-capable Wii U game than Mario Kart 8 and Splatoon.

Follow-ups:

## Merged features: checks owed

Change art (#71):
- [ ] Artwork page on the Fold's cover: it fits while a fetch runs.

DS / 3DS microphone (#36):
- [ ] Mic permission denied: the blow-noise fallback passes a real blow prompt.
- [ ] A 3DS game that uses the mic.
- [ ] Toggle mic from a controller.

Save on quit / A resumes (#158):

Import BIOS (#163):
- [ ] Import into a SAF-picked home (Play build path).
- [ ] Import real BIOS dumps (folder, zip, RetroArch system folder).

PC Engine CD BIOS (#181):
- [ ] CD BIOS = System Card 3 US with only `syscard3u.pce` in `Bios/PCE/`: a PCE CD game boots.

3DS local wireless and Player name (#129, #130):
- [ ] The core writes the personal Mii on its own (Fold), and it shows in Mario Kart 7.
- [ ] Mario Kart 7: a sheet-hosted room with an automatic joiner.

Home captions and second-screen panel (#128):
- [ ] DS / 3DS menu flip across Reset and state loads.

RetroAchievements user agent (#226, handheld #352):
- [ ] Brick: ratools and in-game RA.

A before LEFT / RIGHT (#160):

N64 hi-res packs (#45):
- [ ] Play build (no All files access): a pack in `Textures/N64/` loads.

## Sega Saturn

- [ ] An achievement unlocks (if not: Saturn is show-only).
- [ ] Saturn on a physical pad: C and Z are reachable.
- [ ] Device Sync carries a Saturn `.bkr` to another phone.

## Sharp X68000 (PX68K)

- [ ] A game that writes to its zipped disk keeps the write after a relaunch (the `.pxo` journal in the save dir).

## Known limits and decisions: nothing owed

- Mic button per game: Wii U: Cemu's libretro build has no mic input (its mic reads cubeb); only with core work.
- Extra folders' art: an extra game whose console has two home folders gets its art in the one the library names the
  console by; a home game in the other folder keeps its own. Unassigned extra games keep their mirror art (still
  shown); their extra is looked at again on each user rescan or bulk fetch until they have a console.
- Small screens: Small-screen cut-out Carousel: the caption takes the new selection's width at once while the row
  still slides.
- Small screens: Games tab with Page title off: nothing shows a game's console now that its rows carry no console tag.
- Multi-disc playlists (#284): a launch of disc 1 from a list already on screen while a scan moves its data can start
  without it (the scan waits for games running or launching, not for a tap that comes during it).
- Multi-disc playlists (#284): Not moved: art in an extra folder's own .media, art picks and the art/info logs, cheat
  files named after disc 1's file name, RetroAchievements game pointers (they follow the next launch).
- Multi-disc playlists (#284): disc 2's own memory card, states and play time (from when each disc was its own game)
  stay under disc 2's names, unused; the docs always asked for an .m3u for a multi-disc game.
- Menu memory and layout rule: Grid on a long back-and-forth scroll is a little rougher than before with the 20 MB
  picture cache (accepted).
- Menu polish pass: signed out, the X hint and the info icon come a moment after each newly highlighted game (its
  stored details are read after the highlight lands), and X does nothing until then.
- Menu polish pass: the Games tab's hints draw one frame after the row (their room is measured first).
- Menu polish pass: signed out, X on the DS / 3DS Download Play row opens the Details panel and it closes at once.
- GameCube / Wii Patches tab: a Wii widescreen patch Dolphin turns on by default would show a "starts fresh" note that
  never clears (none ship); fixing it needs the core to mark defaults in its list.
- PSP cable: `psp_cable.py`: with only the switch phone's USB data off, the host still sees the cable (it is a USB
  device on the other phone's power), so `nocable` holds for it on the host and `pull` sees no `cable none` there (it
  moves to the Wi-Fi about 30 s later, when the link times out). A Fold tap is missed now and then: hold the press.
- Skins: a non-folding tablet upright of 1.33–1.4 aspect gets the inner screen's 12 dp lift.
- Apps on two screens: A game app quits when its task changes display (a second Swap lost it): the app's own doing;
  other apps moved fine.
- Apps on two screens: NX updated or killed while an app is on top leaves that app live on top under the menu, with no
  Close action. Opening and closing it again clears it.
- Wii / GameCube netplay: From review, not changed: a variable update mid-match would write above NetPlay's settings
  (the app locks options in a session); a failed NetPlay boot falls into the normal run loop; the host map assumes the
  host is player 1.
- App update: After "Update failed", A tries the same release again; the daily check replaces it with a newer one.
- Wii U on Cemu: Game Settings (outside a game) does not list a game's graphic packs: the core declares them only once
  the game is loaded.
- Wii U Local Online: Error dialogs answered OK by the frontend: a two-button dialog always gets its first button (the
  player cannot pick the other).

## Later ideas

- Widgets page: MENU / START on the page (hidden tabs, search); one widget host for the process; a size list for
  responsive widgets; previewLayout previews; a bottom-handle drag that scrolls; stored widgets stay bound while the
  page is hidden (their apps still get update broadcasts).
- Menu smoothness: tab switches still cost one long frame each (about 50 to 65 ms on the Nova); vertical Carousel held
  steps run just over the frame budget. Neither has a single cause (profiles in the PR).
- Emulator Settings: a Shortcuts page.
- 3DS: ROM bundles, on their own branch (.bcci / .bcxi / .bcia: a game with its update and DLC in one file).
- Mic button per game: GameCube mic later: Dolphin's GameCube Microphone (`dolphin_enable_gamecube_mic`, slot B, its
  `dolphin_hotkey_activate_microphone`); mark Dolphin `microphone = true`; a Microphone row; the GameCube skins have
  no MIC cap.
- Mic button per game: Wii mics later: Dolphin's Wii Speak and Logitech USB microphone options (which games use
  which).
- Extra folders' art: Firmware parity (nx-redux): the handheld scraper (`scraper_scan.c`) still writes an extra
  folder's art to the `.sources` mirror; make it write the home console folder's `.media` as the app now does (the app
  reads the home `.media` first and the mirror only as a fallback).
- Extra folders' art: remove `.sources` art of games no longer in the library on a user rescan (risk: a renamed ROM
  loses its art).
- Change art: Change art refresh for SAF (`content://`) homes and extras: a pick over the same name keeps its ref, so
  the old picture stays in the memory cache (the `?v=` stamp covers `file://` only; a stamped content uri would need
  the mapper to strip the query).
- Home revamp (#283): Upright tablets 600-771 dp wide: the dock fits only "+N" beside the two chips (the chips also
  start off the page under about 672 dp). Needs a design: stack the chips, or drop them when they don't fit.
- Wii / GameCube netplay: 3 and 4 players (the core maps players in order; the sheet and handshake are 2-player).
- Badges: a second source for a game's badge (a DAT or ScreenScraper match), and arcade titles. One badge per game
  today.
- Wii U on Cemu: Install a game's update and DLC separately (today the update must be inside the .wua).
- Wii U on Cemu: Players 2-4 as Wii Remotes for titles without Pro Controller support (Nintendo Land, Mario Party 10,
  Wii Party U): a per-game controller choice. Cemu numbers WPAD channels over the connected ports only, so a pad alone
  in slot 3 is player 2 until slot 2 fills.
- Wii U on Cemu: Load Cemu's shader/pipeline cache without blocking the first frame (the start watchdog waits 120 s).
- Wii U on Cemu: Bindable SWAP shortcut; the swapped-screen backdrop under the menu.
- Wii U on Cemu: Mii names and faces in games: the player name reaches the account, and its Mii only when that is a
  valid one (cores/patches/cemu/0005); Cemu's placeholder Mii is not, so games draw it headless and nameless. A
  generated Mii (version 3, valid CRC, name and creator set) was tried and dropped: with the Mii resources in the MLC
  (FFLResHigh/Middle.dat via Bios/WIIU) Mario Kart 8 still drew it headless, FFL rejecting it on a field rule the
  published format does not give. Next: a real console Mii as the template (only the name and ids changed), or FFL's
  validity rules. With the Mii resources in the MLC, Mario Kart 8 draws a filled red square around the player's own
  kart in races (both phones, gone without them): Import BIOS and Cemu no longer take FFLRes*.dat until Miis draw
  properly.
- Wii U on Cemu: Missing letters in game text (e.g. "oin ?" for "Join ?" in Mario Kart 8): not the fonts (the real
  console fonts and Cemu's Noto stand-ins both loaded show it), and which letters go differs run to run, and phone to
  phone (one Nova of two in the same online race): likely Cemu missing some of the game's updates to its glyph cache
  texture. Its own task in the core's texture cache.
- Wii U Local Online: Mario Kart 8's idle kick: a player making no progress round the course for about 20 s is dropped
  (the game's own rule; holding A into a wall still counts as idle, so fake input would have to drive). A fix would be
  a Cemu patch pack lengthening the game's timeout.
- Wii U Local Online: Tournaments (MK8's community search and its store); Worldwide and Regional players kept in
  separate rooms (matched on the session's attributes); DataStore.12 answered.
- Wii U Local Online: More games: each needs its game server's access key in GameServerConfig.forTitle and any calls
  of its own the server does not answer yet; the docs' compatibility table lists them.
- Wii U Local Online: The cascade when a server gives way: the phones on it briefly each serve before they settle;
  could follow the winner directly.
- RetroAchievements: When applying for hardcore compliance, disclose the old NextUI user agent.
