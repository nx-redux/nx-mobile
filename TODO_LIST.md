# TODO list

## Next release notes (since v0.9.0)

New:

- App Drawer: uninstall an app, open its App info, add it to Android games; a game's menu removes it from Android games
  (Library's Android games picker is gone).
- Favourites and finished games, in a game's menu. A favourite gets a heart and comes first in its console's list and on
  the Games page. A finished game gets a check, leaves Home and its pin, and is back on Continue once it is played again.
- Widgets: an optional page of Android widgets beside Home, off by default (Layouts → Widgets).
- A game's own icon on the phone's home screen, started in one tap; the app icon's menu lists the last games played.
- Touch Controls: Show or Hide per console and per game.
- A game in an added ROM folder that lists under the wrong console: its menu's Console picks the right one, and Auto goes
  back to what the app finds. The file is not moved.
- N64: C-Up and C-Right can be given a button in Button Mapping; the right stick still plays all four C buttons.
- NES and Famicom Disk System: TA / TB Turbo.
- NX Redux is listed in Android's Default home app setting from install (Android 10 and later).

Changed:

- The Tools tab is now Apps, and All Apps is App Drawer.
- MENU + SELECT in a game opens the Game Switcher, now a row of cards: B goes back to the game, A on another card
  switches to that one where it was left. A controller's MENU opens the in-game menu as it is let go. The switcher's List
  layout is gone, and Layouts → Game Switcher with it.
- Home's Grid is simpler: a big Continue, This month, your last games, your pinned games, your apps and Browse all games,
  with no tab names.
- Every Home layout has your last three games, your pinned games, three to try and up to three new ones (Layouts → Home →
  Game suggestions, New). Not started, Most played and Pick up again are gone. A new library opens on games to start with,
  and Show others for more. Game suggestions starts hidden for anyone who hid Not started.
- Pinned apps and tools sit with your games on Home, large enough to tap: a group of four in the Grid and beside
  Continue in the Carousel, rows in List and Minimal; past four, the last square opens the rest. Tablets keep their dock.
- Carousel: a game's text is shorter and in order. Horizontal, three lines: console, name, and when you played or why it
  is there. Vertical: the game, its description, then your play; a small screen leaves the description out.
- Home's Carousel is simpler too: no tab names, All games, your apps and This month before Continue, then your last
  games, your pinned games, games to try and new ones.
- Home as a List or Minimal has no tab names, and Browse all games comes last, after your apps. L1 / R1 still switch tabs.
- Home as a List or Minimal has a badge on Continue alone; Recent, Try this, New and App are back with Layouts → Home → Show badge.
- On a tablet or an unfolded phone every Carousel runs across: Vertical is offered on small screens only.
- Home's This month, pinned apps and All games cards are dark grey in the Grid and the Carousel, no longer black.
- Consoles, Collections and Apps as a Grid: every logo, name and icon is at full brightness, selected or not (#456).
- Home's Most played card is gone. Game Tracker still has the month's most played games.
- Save and Load touch buttons are off by default: set them in Controls → Shortcuts.
- First setup makes the NXRedux folder itself on the storage picked; Bring your saves opens on Skip.
- Saves that v0.3.0 and earlier kept inside the app are no longer moved into the home folder: update through v0.4.0
  to v0.9.x first.
- The home folder is always NXRedux on the phone's storage or an SD card. Settings → Library → Home folder switches
  between them and moves nothing: move the old folder's content yourself. A home in another folder keeps working.
- Held L2 / R2 keeps jumping letters.
- With a controller, scrolling with Left / Right never leaves the tab: a Horizontal Carousel or Backdrop goes round to
  its other end on a fresh press (a held one stops), a Grid's row, Home's tools and the Widgets page stop. L1 / R1 switch
  tabs, and Left / Right still do in List, Minimal and a Vertical Carousel.
- Smoother menus: fades, a faster game open, swipes that follow the finger; tidier text sizes, buttons and tags.
- In-game pop-ups match the menu, and so does the notice after a save from the menu.
- START on search results opens the search again, over every game.
- Achievements and Game Tracker lists show square art first.
- Games copied into a plain folder in the home's Roms (Roms/GBA) are moved into the console's folder by a Rescan,
  with a notice; any other scan only says they are there.
- Layouts → Button hints Hide is for the main pages only: the apps and NX Settings always show theirs with a controller.
- Kids Mode: setup asks for notifications when a day has play times; a parent's full menu has one Apps tab.
- Artwork: a fetch paused with "Something went wrong" names the kind of error, and the Debug log has where it happened.
- Save states, their pictures and each emulator's settings are kept in one folder per console and emulator (`GBA-mgba`,
  not `MGBA-mgba`); the update moves them, and the `.minui` folder is gone. Device Sync needs the handheld's update of
  the same release.
- First-launch tips: B closes one for now; only Don't show again, selected, hides it for good.
- Netplay needs this update on both devices, phone and handheld: an older one is refused, and both are told to update.
- Netplay: when the two games or their BIOS files are not the same version, the player who joins is asked whether to go on.
- Same-screen netplay plays with the same emulator options on both devices; the player's own settings are kept.
- PPSSPP 2.0.1: phone slowdowns of 2.0 fixed, older cheats and RetroAchievements work again, shader caches kept, game fixes.

Fixed:

- A crash on every start after a very large running-game file (#362).
- Device Sync: an empty save on the handheld never replaces a real one.
- Download Play: nearby DS and 3DS games are found without turning Local Wireless on; a game downloaded before starts again.
- 3DS: a damaged save state no longer breaks the running game; leaving and coming back in a local game no longer holds up
  the app.
- Pokémon Mini games resume where they were left.
- 3DS: every save, Save & Quit or screen off kept some graphics memory until the game was closed; it is now freed.
- A save state that cannot be resumed no longer leaves the game stuck: it starts again, and the old state is kept as a
  `.bak` file when a new one is saved.
- Loading a damaged save state from the in-game menu no longer leaves the game stuck: it goes on where it was.
- A first-launch tip in a game on a small screen shows its Don't show again button whole.
- Achievements unlocked online show at once in the menu.
- The welcome card on a new Home no longer cuts its text.
- A DS local wireless host that leaves its room and comes back opens it again.
- Game Boy link: it connects whichever player starts first, right after an earlier link too, and comes back after a
  Wi-Fi drop. Two-player games that never got past their start, such as Tetris, now play.
- 3DS Download Play: a kept game that is damaged says it did not start and is downloaded again; it closed Download Play
  after 20 seconds, every time.
- PSP, DS and 3DS over a USB cable: plugging it in no longer puts the menu over the game when NX Redux is the home app.
- PSP local play: a cable plugged in, or a friend's game started, while you wait in a lobby no longer drops the lobby; the
  next lobby uses the cable. A cable pulled and plugged in again links again.
- Artwork's key prompt goes back to the Artwork page; ScreenScraper results use the game's US or world name first.
- Genesis on PicoDrive: FM Sound Chip left alone is the YM2612, as the menu says; it played as the YM3438. The sound
  changes a little; pick YM3438 for the old one.
- Game panel: the volume bar follows the volume keys.
- A game opened from its home screen icon returns to the phone's home, also after NX Redux stops being the home app.
- Widgets fill their box with no cut edges, and their resize handles are drawn whole.
- A resumed game's picture no longer jumps into place as it starts, held upright with the pad skin off.
- A setting's value stays in place when the arrows show; Minimal keeps a long name's tag in view; Apps as a Grid names
  the selected app on two screens.
- A game whose 2D box was deleted can get a 3D one.
- Small screens: long lists, the Kids Mode PIN and Apps pages and the save slot card fit whole; Change art keeps its Use hint.
- Artwork and achievements progress: a long game name no longer pushes its status off the row.
- The largest system font no longer cuts words in the Layout pop-up or a first-launch tip.
- PS1, PS2 and PSP games in a folder that names no console are told apart by the file itself: a PS1 `.pbp` or a PS2 `.chd`
  no longer lists as PSP, a PS2 CD no longer as PS1, and a PS2 `.iso` is no longer Unassigned. Rescan (Settings → Library)
  after the update; a folder named after a console still decides for the games in it (#366).
- What a game has to say as it starts (a missing Dreamcast BIOS, a damaged save) shows whole, no longer cut to two lines.
- DS with the screens in a skin's two frames: no thin line of the other screen along the touch screen's top edge.
- In-game menu: closing the Patches tab's Reset game question goes back to its row; Achievements' Y hint says Show all
  while only locked ones show.
- Tablet Home as a Grid: covers no longer show through behind the game's details.
- DS and 3DS held upright with the pad skin off: Adjust buttons shows both screens where the game has them.
- Change art: L1 / R1 change tabs while the pictures are still loading.
- PlayStation: a cut-short or damaged save state is refused; it hung or closed the game.
- PlayStation: a copy-protected (LibCrypt) game uses the `.sbi` file beside its disc; it said the file was missing (#439).
- The Collections tab shows with the other tabs as the app starts.
- The keyboard's confirm key shows its whole word on a narrow phone.
- In-game menu under a skin: it no longer stays in the upright screen's place after a turn sideways.
- ColecoVision: opening the in-game menu no longer closes the game.
- In-game menu under a skin: hints name the buttons as the skin prints them (NES, Atari 5200, ColecoVision), and a button
  the skin does not draw has no picture. Button Mapping uses the same names.
- A resume point older than the game's own save no longer replaces that save unseen (Game Boy, NES, SNES, PC Engine,
  WonderSwan and a few more): the game asks which of the two to use before it starts.
- With the home folder on an SD card and NX Redux as the phone's home app, the library was empty after a restart until
  the screen went off and on: it comes back as soon as the card is ready. Games in a ROM folder on a card do too.
- Device Sync on some Android versions (seen on Android 13) could leave out a newer save state or its picture, as the file
  kept its old date.
- Continue shows the game's art in place of a black picture, and never an older save's picture.
- Netplay: fewer games drift apart, mostly N64, PlayStation and arcade; Sega CD backup memory goes along with the save.
- GBA and Game Boy links: leaving from the open menu tells the other player at once.
- Pokémon Union Room: a finished trade no longer ends with "Communication error".
- Sega CD on Genesis Plus GX with RAM Cart Size off no longer closes the game.
- Doom: a save from another version is refused; it closed the game. PC Engine and PlayStation states load in more cases.
- Home's This month and Most played cards follow a change of home folder at once.
- Games no longer all count as New on Home after the SD card was away for a while, or after a change of home folder.

- [ ] Write them out on release day, with the docs' "What's new", and check each against the build.
- [ ] After the release: ask the reporter of #362 to try it (their issue is closed).

## Favourite and finished games (feat/game-marks): docs owed

- [ ] Docs: the game menu's Add to favourites and Mark as finished, the heart and the check, favourites first in lists,
      a finished game off Home (an Android game comes back only by a pin: it is never on Continue), and that the marks stay on the device (`.userdata/android/marks.txt`).

## Netplay version 3 with the handheld (fix/netplay-protocol-3): checks and docs owed

Released together with the handheld's next version: an older side is refused. Unit-tested. Checked on the Nova with a Smart
Pro S and a Brick (2027-01-01): SNES, arcade (Metal Slug), N64 (Mario Kart 64), PlayStation on both cores and Sega CD in
step, with the host's backup memory at the joiner; the question on different game files and on another BIOS, each side
joining; an older peer refused both ways; Crystal to the trade counter; two-player Tetris started by either side, linked
again within a minute; Emerald Union Room trades on gpSP, each side hosting, and on mGBA, the Brick hosting; a GBA link
left from the menu.

- [ ] nx-redux needs our gpSP patch `010` (gpSP and `gba_wifi_link`): without it a handheld that joined can end a Union
      Room trade with "Communication error". Seen twice on the phone before the patch; once only one side had saved it.
- [ ] A GB / GBA link writes the save only when the menu opens, the app is left or the game quits: an app that is killed
      right after a trade loses it on this side alone. The handheld writes within seconds of the game's own save.
- [ ] Two phones: one Wi-Fi session and one over the cable.
- [ ] The website's netplay page: both devices need the update, and the question about different files.

## Game Switcher from inside a game (feat/game-switcher-flow): checks and docs owed

Unit-tested. Checked on the Nova (2026-12-29) with a GBA game: into the switcher and back with B, as the home app and
not; the card's look and sizes; the grow from a card into a game. Checked there as the home app (2026-12-30): DS, 3DS, PS2
and Wii games resumed from Home and from the switcher; and (2027-01-01) PS2 and Wii not as the home app, Wii U, and DS
with both screens showing. On an emulator: Kids Mode, a simulated second screen, and (2027-01-01) with Game Boy games,
Save on quit off, a save that fails, a game or the menu's process killed, a game file that is gone, a phone shortcut's
start, switching between two games, NX Redux made the home app while a game runs, keys held through the shrink, a second
controller, the touch button, Touch Controls hidden, Native / Fullscreen scaling with offsets, a picture without its place
file, "Remove animations", an old List layout setting, and a narrow upright screen with the pad. On the Fold (2027-01-02),
as the home app and not, with a GBA and a 3DS game: the cover screen with a skin and full screen, the inner screen with a
skin, with the pad alone and full screen; the card's look and size, and the grow from a card.

Nova or another device:

- [ ] A resume save that fails, not as the home app: the game's sound, play time and achievements go on, and Save & Quit
      resumes once the storage is free (the message, the input and the combo afterwards are checked).
- [ ] As the home app, the menu's process closed by Android, a game rumbling at the combo: no vibration or sound behind
      the menu.
- [ ] A real second screen (a simulated one is checked): a plain cut into the switcher and back; whether the card is an
      empty grey box for a moment before its picture. Not as the home app, also with the menu on the main screen.
- [ ] A game on the second screen that never covers the menu: the grown card lets go after 10 seconds and the pad works;
      a slow first start is not taken for one.
- [ ] A console skin other than the menu's (a DS one too): the card does not move at the cut, and the grown card lands on
      the game's picture.

Fold:

- [ ] The cover screen with the pad alone (no skin): the card does not move at the cut.
- [ ] The inner screen with a skin that splits it, with a 3DS or DS game: a plain cut from the game's window to the card's,
      and back the card grows in its own window (checked with a Game Boy game on an emulator of that size).

Small and upright screens:

- [ ] How much of the next card shows at 60% of the width, and how its edge fade looks.
- [ ] A narrow upright screen with a skin. With the pad, at 360 dp, the "Saved …" text beside three hints is left out, as
      none of its forms fits whole.

Docs:

- [ ] Docs: the Game Switcher page (the carousel, opening it from a game with MENU + SELECT, Playing now / Saved, Back
      to game / Switch, what happens as the home app and not).
- [ ] Docs: the Shortcuts page (the Game Switcher shortcut; MENU now opens the in-game menu on release).
- [ ] Docs: the Layouts page (the Game Switcher section is gone).
- [ ] Docs: screenshots of the new switcher.

Later:

- [ ] The handheld (nx-redux) gets the same card look and "back to game".
- [ ] `androidApp/src/main/baseline-prof.txt` still names removed classes: record it again.
- [ ] A second display, A resumes off: a running game brought back on the other display never covers the menu, so its
      card reads "Saved" after 10 seconds, and A on it then ends the game and starts it from the beginning. A card whose
      game is still alive must never start fresh.
- [ ] A Wii U local online game is not counted as a netplay session: MENU + SELECT pauses it (or closes it, not as the
      home app) for the other player. Refuse the combo there, as in netplay.
- [ ] As the home app, a switch to another game still closes the old one when its save could not be written, as
      picking another game from a list does. Keep it open and say so, as the exit does when not the home app.
- [ ] After a game that never covered the menu: A on another card in the same 10 seconds can be dropped as the wait
      ends (a second press works), and a card removed with Y just before can come back until its write lands.
- [ ] Switching away from a PS2 game takes about 3.5 s on the Nova, just past "Starting…"'s 3 s. It keeps the few slow
      processors of a paused game: ARMSX2 crashes when it is given more in its last save (`PlacementScore.cpp` takes the
      first class of a thread's mask when the mask holds none). Patch the core, then drop `PROCESSOR_BOUND_CORE`. Check
      too whether the same crash can come when a paused PS2 game is brought back.
- [ ] Android can close a paused Wii game's screen for memory and keep its process (seen on the Nova): the card turns to
      "Saved", the place is kept, but the next game then starts in the old game's process. End that process first.
- [ ] `SwitcherExit`'s steps (the held finish, giving up, a second press) have no host test: move its flags into a
      small state holder, as `SwitcherHold`, and test them.
- [ ] Not as the home app, when Android closed the menu's process while a game ran, MENU + SELECT shows the card, then
      up to a second of black before the switcher (as the home app the card stays until the switcher is drawn).
- [ ] A 3DS game on the Fold's cover screen with a skin: the game's picture starts higher than the menu's area, so the
      grown card, in the right place, lacks its top 55 px until the game shows.

## A card mounted while the menu is up (#451, #453, fix/first-seen-after-card-away): checks owed

Unit-tested; the library's return after a restart was checked by #451's author on their own device.

- [ ] Home on a card, NX Redux as the home app, a restart: the This month and Most played cards show the card's play time
      without the screen going off (perf build: a debug one starts too slowly).
- [ ] Home on the phone, a ROM folder on a card: Rescan with the card out, then put it in on the main menu, and again with
      a game list open.
- [ ] The same restart, and the card taken out and put back while the app runs: Home's new games and All games' newest
      are as before. Games already dated wrongly by 0.9.0 stay in New until 30 days after that date.

## Home Grid redesign (feat/home-grid-unified): checks and docs owed

Unit-tested; looked at on emulators the size of a 3.3" 4:3 handheld, the Nova, 16:9, an upright phone, the Fold and a
tablet, and on the Nova.

- [ ] A real tablet and the Fold: the dock with tools, This month and Browse all games by touch and with a controller, and
      folding or turning while scrolled.
- [ ] Two screens: Home as a Grid, its top row kept and the details on the top screen.
- [ ] Kids Mode: Home Grid's recent games, suggestions and Browse all games show only what the kid may play.
- [ ] A library of thousands of games: Home opens and pins a game without a hitch.
- [ ] Scrolling the Grid on the perf build (ui_bench): the tiles dim as they move, which draws them again each frame.
- [ ] Docs: Home's page (the Grid's order, suggestions, the first run), Layouts → Home and every picture of Home's Grid.

## Home Carousel redesign, List and Minimal without tabs (feat/home-carousel-unified): checks and docs owed

Unit-tested; looked at on emulators the size of a 3.3" 4:3 handheld, the Nova and a tablet, and in part on the Nova.
Stills only: the motion was not looked at.

- [ ] Scrolling and swiping: the Carousel's shades at both ends, and List's and Minimal's names fading under the icons and
      over the hints; the other pages with the same fade (it now follows a change at either end).
- [ ] A vertical Carousel on touch: a sideways swipe changes the tab.
- [ ] A new library: Show others brings other games and keeps the selection in place, in every layout.
- [ ] Layouts → Home: Game suggestions and New each hide and show their games in every layout.
- [ ] The Fold, folded and unfolded with Settings → Layouts open and on a console's list: Orientation leaves and comes back,
      and a vertical Carousel runs across while unfolded.
- [ ] Two screens: Home as a Carousel, a List and Minimal, the details on the top screen.
- [ ] A real tablet and the Fold: All games in the dock in List and Minimal, by touch and with a controller.
- [ ] A long console name in a vertical Carousel wraps and is not cut.
- [ ] Docs: Home's page (the Carousel's order, no tab names, Most played gone), Layouts → Home (Show badge, Game
      suggestions, New) and the pictures of Home as a Carousel, List and Minimal.

## Game lists, Consoles and Apps like Home (feat/game-list-grid): checks and docs owed

Unit-tested; looked at on emulators the size of a 3.3" 4:3 handheld, the Nova, a phone both ways and a tablet, and
on the Nova before the review's fixes.

- [ ] The Fold folded and unfolded, and a real tablet: the Grid of a game list, Consoles and Collections.
- [ ] Two screens: Home's tab row with HOME in it, the other tabs' without it, and a Grid with its details on the top screen.
- [ ] A library of thousands of games on the perf build (ui_bench): the Games Grid scrolls without a hitch, flicked and held.
- [ ] Minimal: a console's name still flies to its list's title, and back.
- [ ] Docs: the tab row without HOME (and how to go back to Home), the pictures of the Games, Consoles and Apps pages
      (the Grid's marks at full brightness too),
      and Home's pictures: only Continue shows the save's picture.

## Pinned tools with the games, Carousel text (feat/pinned-tools-group): checks and docs owed

Unit-tested; looked at on emulators the size of the Nova, a 3.3" 4:3 handheld and an upright phone, and on the Nova up
to the vertical Carousel's text (not the small-screen rows).

- [ ] A tablet: no pinned group in the Grid or Carousel, and a vertical Carousel's text on the game lists.
- [ ] Two screens: Home as a Grid and a Carousel with pinned tools.
- [ ] A game with achievements in a vertical Carousel (the count and the next goal over the play time), and a pinned game
      in both directions.
- [ ] The group's ring while the Carousel slides, with Wheel, Mix and Square art and on a short, wide screen.
- [ ] Docs: Home's page (pinned tools, the Carousel's text) and the Layouts pictures.

## Folders by console and emulator (feat/state-folders-per-console): checks, docs and the handheld owed

State folders are `<CONSOLE>-<core>` (`GBA-mgba`, `SFC-mednafen_supafaust`, `PS-swanstation`, `MD-`/`SMS-`/`GG-`/
`SG1000-`/`SEGACD-genesis_plus_gx`) and hold the slot pictures and the last-used-slot marker; the settings folders
under `.userdata/android` have the same names; `recent.txt` and `shortcuts.txt` are in `.userdata/android`. A data
root in the old layout is moved the first time the app reads it (the newer file stays where two meet, `.minui` is
removed), an import reads an older export as today's, and Device Sync carries no `.minui`. Unit-tested, and run on the
Android 15 emulator: an update over old data, then gpSP, mGBA and Genesis Plus GX on Master System started, quit and
resumed from the new folders.

- [ ] A phone whose home is a handheld card's root (allowed until now): the move takes the whole `.minui`. The
      handheld's recents and pins go to `.userdata/android`, where it never looks, and its own files there
      (`auto_resume.txt`, `game_switcher.txt`, `home_shelves.txt`, placeholders, markers of paks the phone has no
      emulator for) are deleted. A handheld not yet updated that writes `.minui` again has it moved at the next phone
      start, the newer recents and pins winning. Settle with the handheld's layout where its lists live.
- [ ] The handheld (nx-redux) ships the same layout in the same release: its state folders, the pictures and markers
      inside them, and its sync rule list without `.minui`. Until then a sync leaves the other device's folders unread.
- [ ] A phone with real states on mGBA, Supafaust, SwanStation and Genesis Plus GX: after the update each game resumes,
      its slot pictures show, its Console and Game Settings are kept, and Home's lists are as they were.
- [ ] Import of an export made before the update, and of a card not yet updated.
- [ ] Docs: the Saves and Device Sync pages' folder names.

## The old move of app-private data removed, the home only on a storage (chore/remove-private-data-move): checks, docs owed

The one-time move of saves kept inside the app (installs from v0.3.0 and earlier) is gone with its upgrade screen, its
background move and the gate that held it off during a game or a sync. The data root is the home folder when it is a
plain folder, else the app's media folder. A phone whose saves were still inside the app (an update straight from
v0.3.0 or earlier, Not now on the upgrade screen, or a move that kept failing) no longer reads them: they stay in app
storage, and nothing says so.

The home is a storage's NXRedux folder and nothing else: first setup's Pick another folder and the folder picker behind
Settings → Library → Home folder are gone. The row offers the other storages (none: no `›`, a notice on A); the app makes
the folder there, uses it and moves nothing, and a page names the old folder for the player to move. The copy offer
after a home change is gone with its code. A home picked as any folder by an earlier version keeps working. With All
files access off, the All files access row says to turn it on again or copy the home's content into the media folder.

Unit-tested, and run on the Android 15 emulator: an update over existing data (menu, resume, Save & Quit), a fresh
install through first setup with All files access, and the home to a virtual SD card and back (folder made, used, the
old one named; one storage: the notice).

- [ ] A real phone with a card: Home folder → the card, move the old folder's content by hand, Rescan: games, saves and
      recents are back. Then the same back to the phone.
- [ ] A real phone: update, then a game resumes and saves.
- [ ] A fresh install without All files access: setup ends on the media home and a game saves there. Then All files
      access on: Home folder offers the phone's storage and names the media folder as the old one.
- [ ] All files access turned off on a running install: the library is the media folder's, and the row's note reads well
      on a narrow screen.
- [ ] A restored Android backup puts its emulator settings back once the home can be reached.
- [ ] Play time on a real phone: a new home has no `game_time.db` until the first game (a read no longer makes it), so
      a hand move of the old folder meets no file of that name. Emulator-checked: menu without the file, a game makes it.
- [ ] `androidApp/src/main/baseline-prof.txt` still lists the removed classes: regenerate it.
- [ ] Docs: the home folder pages (first setup's pick without Pick another folder, Settings → Library → Home folder,
      moving the home to a card by hand, All files access off). A handheld card's root is no longer offered as the home.

## Pictures owed (docs and first setup)

- [ ] Docs: every shot that shows TOOLS, All Apps or the Android games row; the skin, corner-button and game panel shots
      with SAVE / LOAD; the context menu; a shot of the Widgets page; a new Change art and Artwork Settings picture.
- [ ] Docs: the first-setup shots (`first-run-artwork` without an account name, `first-run-permissions`,
      `first-run-found-games`, `first-run-android-games`; a fresh install), and the in-game toast shots such as
      `multiplayer-join.webp`.
- [ ] Docs: Kids Mode's full menu (`kids-parent-bar`) with one Apps tab, and a shot of its Notifications step.
- [ ] Docs: every page on Home's frame, two screens and a tablet; the Carousel pictures.
- [ ] The app's own Layouts pictures (`onboarding_*`), Landscape Grid and square cards included, with a played library;
      the three Consoles `*_background` ones need a console with a `bg.png`.

## PlayStation `.sbi` beside a disc, issue #439 (fix/sbi-side-files): docs owed

A launch handed the emulator only the files a `.cue` or `.m3u` names, so the `.sbi` a LibCrypt-protected PAL game needs
was never seen and the game said "LibCrypt protected game with missing SBI detected". Now a PlayStation disc takes
`<disc>.sbi` from beside it (each disc of a playlist or a loose set; `<disc>_<n>.sbi` for a multi-disc `.pbp`), on
PCSX-ReARMed and SwanStation, and a move, a folder merge and Device Sync take it along. Checked on the Nova with a test
`.sbi`: both emulators read it beside a `.cue` and a `.chd`, and PCSX-ReARMed for each disc of a playlist.

- [ ] A real LibCrypt game (Dino Crisis (Spain)) with its `.sbi`: no missing-SBI notice, and the game gets past its
      check. None at hand: the reporter of #439 can confirm.
- [ ] Docs: PlayStation page, one line: keep the `.sbi` beside the disc under the disc's name (not read from inside a zip).
- [ ] After the release: answer #439.

## Left / Right at a tab's end, issue #350 (fix/pad-end-of-row): checks owed

- [ ] A phone with a controller: a Backdrop of a few hundred games goes round smoothly (the Carousel's slide was fine on
      the Nova, 2026-12-28); a finger's swipe past a Carousel's last card still goes to the next tab.
- [ ] The handheld (nx-redux) switches tab at a row's ends too: `gridview.c`, `home_input.c` and `rowview.c` get the same rule.
- [ ] Reply on #350 once it ships.

## Resume point with an older save: the game asks (fix/resume-older-save): checks and docs owed

Some emulators keep the cartridge's save inside their save states. A resume point older than the save file (Quit
without Save, a Kids Mode lock, a crash, a save from Device Sync or copied in, a manual slot) put the old save back, and
the next save write replaced the file with it. Now the game asks before it starts: Game's save (the game boots with
the save file) or Resume anyway. Seen on a phone emulator with Pokémon Red and a save file changed between runs: no
question after Save & Quit; Game's save (a tap, a pad's A, Back) boots the game and leaves the file as it is; Resume
anyway (a tap, a pad's B) resumes and the file takes the resume point's save; the game is still under the question, and
a quit with it open leaves the file and the resume point as they are.

- [ ] On a phone, by hand: save in a Game Boy game, Quit → Quit, then A. The question shows and both answers do as above.
- [ ] Leave by Home, close the app from recents, then A: no question.
- [ ] A NES game that works in its save memory (Kirby's Adventure) and a Super NES SA-1 game: no question after Save & Quit.
- [ ] GBA and Genesis (saves not in their states): never a question.
- [ ] With a controller, and on a second screen: A picks Game's save, B Resume anyway; the game stays still and silent
      under the question.
- [ ] melonDS DS, RACE and FBNeo: whether their states hold the save was not read from their sources.
- [ ] Docs: Save states page, one paragraph on the question. The handheld gets the same question (nx-redux).

## PPSSPP 2.0.1 save states: owed on the handheld

- [ ] nx-redux needs our PPSSPP patch `0015` (upstream 9a310dc5): on the same 2.0.1 pin, it refuses whole save states
      over values that real games save (Ace Combat X).

## RetroAchievements: an online unlock is kept on disk (fix/ra-online-unlock): check owed

An unlock the server takes during play is written to the confirmed journal, so the menu shows it unlocked without a
sync, and an offline start does not pop it again. Unit-tested.

- [ ] Unlock an achievement online, quit: Achievements and the game's progress show it unlocked at once; start the game
      offline: no second pop-up.

## Menu and game motion, second pass (feat/motion-pass-2): checks and docs owed

Fades, glides and finger-following swipes across the menu and the game screen: overlays fade out, in-game toasts and
the Game Switcher and save slot swipes, the 200 ms game open, "Starting…" on a slow launch, the keyboard as an overlay
that slides, widgets settling where dropped, the art panel's pick and search. Each part tried by hand on the Nova
(2026-12-18), before the last review's fixes.

- [ ] Fold (touch): the press on setup, Widgets and Kids buttons; a widget dropped and resized on the cover screen; the
      keyboard over a page on the cover and inner screens, the prompt above the keys.
- [ ] A dual-screen handheld with the menu below: what the top screen shows while "Starting…" is up; a prompt's
      keyboard there.

## Waits and empties: one spinner, three blocks (chore/ui-spinner-empty): checks owed

Every wait shows the app's own spinner (`NxSpinner`: one arc in the hint grey, 1.2 × the text it sits with, above the
words) in place of the Material one; an empty state never does. An empty page, an empty or waiting box and the one line
in place of content are three blocks (`NxEmptyState`, `NxEmptyBoxMessage`, `CentredNote`) with six text roles. Netplay's
texts end in "…". A progress page's spinner takes the bar's place under the status line. Seen on a phone emulator held
upright (1080 x 2400) only: Device Sync Wi-Fi searching (the spinner under the status line), Netplay Select Host
searching, Change art's tab searching box and "Looking…" tile, search "No results", the Game Switcher with no recents
(the B Back pill with Button hints shown, none with them hidden, B going back), RetroAchievements' profile signed out
and Achievements "No cached games".

- [ ] RetroAchievements profile: a failed first read (offline with no cached data) says "Couldn't read your
      achievements." with no spinner, and opening Profile again brings the reading line back.

## Game launch and input costs (perf/game-launch-and-input): checks owed

The pad skin's pack is read off the main thread from the start of a launch (not at all with a controller), a game keeps
only the skin pictures its layout draws, a multi-player game asks once per controller whether it is one, a Vulkan core's
fast forward draws only the last frame of a step, a GLSL preset on two screens keeps its framebuffers, and smaller
ones. Unit-tested where a fake can count. On the Nova (2026-12-21, perf build, built-in controller): a NES or GBA
game's screen shows in 99-121 ms, from 235-252 ms; fast forward on a GameCube game keeps whole pictures, stays
steady when turned off and quits cleanly.

- [ ] A phone with the on-screen pad: unplug a controller mid-game and the pad appears (the pack is read then, once).
- [ ] Fast forward on the Vulkan cores (steady on the Nova 2026-12-24: PS2, 3DS, PSP, Wii U, GameCube; a save
      state's thumbnail passed on PS2): the speed reached is higher than before, a screenshot taken while fast forwarding
      shows the game; with a second display its picture keeps up. A 30 fps game on Dolphin at normal speed still shows no flicker. A slang
      preset with feedback or an interlace pass looks right (it now advances once per shown frame, as on a software core).
- [ ] 3DS or DS with Shader Screens = Both and a GLSL preset: both screens shaded as before; the frame time is lower.
- [ ] Two controllers in a multi-player game: rumble follows the pad last pressed.

## One pill button, one press dip, shared tap modifiers (chore/ui-buttons-press): checks owed

The hand-built pill buttons draw one component (`NxPillButton`): the main one filled with the accent, the second
ringed. Touch-only pages' buttons ("Add folder", "Add widget") go from 36 to 40 dp and from the ink to the accent; a
Settings button row from 42 to about 41 dp; Kids Home's Parent button from 38 to 40 dp; a toast's buttons from 12 dp
corners to full pills. Buttons and button-like controls that showed Compose's grey press overlay, or nothing, now dip
to 97%; `NxList` and `NxRichList` rows lose the grey overlay. Nothing a tap does changed. Not run on a device.
On the Nova (2026-12-21, debug build): a dialog's buttons (Reset on the accent with the pad ring, Cancel outlined),
Settings' Rescan button and the folder picker's New folder button look right; the press dip and the touch-only
40 dp buttons were seen on the Fold (2026-12-24).

- [ ] The pinned apps sheet, the keyboard and the launch cover: a tap on them reaches nothing under them; a page
      fading out takes no touch.

## Launch and in-game guards (fix/launch-guards): checks owed

A launch that fails unexpectedly says so; a graphics fallback no longer restarts a game just quit; a game that loads
while another app has the focus starts held and silent; motion sensors stop during a focus pause; a USB cable started
as the game closes is stopped; NES treats X / Y as Turbo A / B; a cheat's repeat count and a fanned-out shader preset
are bounded. On the Nova (2026-12-21): nine consoles launch, run and quit; the NES Turbo page shows TA / TB Turbo and
no Toggle Turbo X / Y.

- [ ] Wii game on 4:3 and 16:9 Wii Screen: the touch pointer lands under the finger (the shapes are right).
- [ ] Pause when unfocused on, split screen: no sound while the game loads unfocused (by ear); MENU held through the
      switch, and one MENU tap still opens the menu afterwards.

## Game screen split into controllers (refactor/game-activity): checks owed

Code moved, nothing should act differently: cheats and patches, the dialogs, the in-game notices, RetroAchievements,
the Adjust buttons editor, Kids Mode, the 3DS layout sync and local wireless with Download Play left `GameActivity`
for classes of their own, called from the same places. Built and unit-tested only; nothing run on a device.
On the Nova (2026-12-21): thirteen consoles launch, draw and quit on the shrunk perf build (NES, FDS, GBA, PS1,
Dreamcast, DS, N64, GameCube, PS2, 3DS, Wii, PSP, Wii U); the in-game menu's tabs, a confirm dialog and a clean quit
work on a NES game.

- [ ] Cheats and patches (a saved cheat is on after a relaunch, Nova 2026-12-24): toggle one on the second-screen panel;
      a GameCube / Wii patch survives Reset and a state load (PS2 passed).
- [ ] A Cable Link delay indicator as before.
- [ ] RetroAchievements: an unlock's toast, chime and screenshot, the panel's tab, mute, quit while a session is live.
- [ ] 3DS (the layouts and touch passed on the Nova 2026-12-24): Large screen in portrait, a rotation, a second screen's
      split and its restore, stylus mode's cursor.
- [ ] DS local wireless on two devices: Local Wireless off from the menu, another window's focus; PSP ad hoc; the DS cable
      route.

## No touch shortcuts by default, skin strip band dropped when empty, issue #366 (feat/touch-shortcuts-off-by-default): checks and docs owed

Save state / Load state are no longer on the touch slots out of the box (a player who never set the shortcuts loses
them on update; one who did keeps theirs). A one-screen skin with no touch shortcut set drops the strip's band: the
screen runs down to the frame's opening, the picture centred in it; the frame and the pad stay put. Unit-tested only.

- [ ] Netplay with a shortcut set: buttons hidden, the band kept (the screen does not move as the session starts).
- [ ] 3DS / Wii U: the strip still there with SWAP alone (DS passed).

## Build, CI and tooling fixes (chore/build-ci): checks owed

`checkCores` reads the core list from `cores/Makefile`; libretrodroid's native code builds for arm64 only; PR checks
also run the nexlocal tests, the native host tests and the tools' unit tests; core patches re-apply on a reset tree
after a pin bump or a patch edit; the device scripts use the Dev app's home folder and take serials from options or
the environment. Unit-tested and tried in a scratch folder and a Linux container; no core built, no device used.

- [ ] Device scripts with `NX_PHONE_SERIAL`, `NX_BRICK_SERIAL` (and `NX_HOME` when the home is on a card):
      `sync_test.py` and `state_grid.py` (phone and Brick), `pacing.py --state ... --work` and `slang_shaders.py`
      (the state loads, the auto state is back after the run), `wiiu_local_online.sh` with `HOST`, `HOST_GAME`,
      `JOINER`, the two `extra-art-*` checks with their arguments.

## Menu state split into controllers (refactor/app-state): checks owed

The menu's state holder was one 5,761-line class; the Layout panel, the searches, the lists' pad moves, the update
dialogs, the first-launch tips and the Download Play question, Settings' pad, first setup's home pick and the scraper's
view of the library are now in classes of their own, and its collectors start at the end of its construction. Code
moved only, with one change on purpose: one list now says which dialog is open, so a first-launch tip and "Keep
Download Play?" no longer show under a page's message dialog. Unit-tested only.
On the Nova (2026-12-21, debug build, pad): two cold starts land on Home built in full; R1 between tabs, list moves,
SELECT + RIGHT / LEFT stepping the layout with its notice, START's search and B, A launching a game from the list
and the quit returning to the same row.

- [ ] The Android games question and the update popup over the menu (a Problem passed): A and B answer, Back dismisses,
      nothing under them reacts; with two screens, a tap on the top screen's shelf starts nothing.

## Native safety fixes (fix/native-safety): checks owed

A refused core framebuffer no longer leaves a null one; game size reports from a core's own thread are read under a
lock; a microphone closed mid-disconnect is not written after it is freed; a dead netplay listener ends the session;
smaller GL, rewind and JNI fixes. Host tests cover the rewind budget, the lifted pointer and the listener; the rest is
by reading. On the Nova (2026-12-21): nine consoles (GL and Vulkan) launch, draw and quit with no framebuffer error.

- [ ] Dreamcast games that switch video mode: size and aspect follow at once, also in fast forward; quitting a running
      Dreamcast game does not hang.
- [ ] DS mic game with the phone mic live: talking works; another app takes the mic: the game falls back to noise;
      quit right then: no crash or hang. Plug a headset in and out while live.
- [ ] DS / 3DS Screen shader Sharp with one screen unshaded at a fractional scale: even pixels. A multi-pass GLSL and
      slang preset looks as before; rewind on a large-state core still works.

## One scroll for texts the pad reads: fade, 72 dp step, Scroll hint (chore/scroll-container): checks owed

Every text the pad scrolls now uses one piece (`rememberStepScroll`, `Modifier.nxStepScroll`, `withScrollHint`): one
72 dp step (the in-game message page stepped 66, the Details panel 60). Dialogs scroll by themselves, so every long
dialog text is read with UP / DOWN and says Scroll; the RetroAchievements Profile, an achievement's details (page,
Details panel, in game) and the Netplay panel's Join anyway and error texts gained pad scrolling; the App Drawer grid
and Game Tracker's pick lists gained the fade. Controllers are host-tested. Checked 2026-12-21 with About's Update to
dialog and long notes (a local feed): on the nx_333 emulator UP / DOWN step the text with both fades; on the Nova
(controller) the Scroll word shows beside the buttons and DOWN steps. The App Drawer on nx_333 fades at the bottom and
keeps the selected row clear.

- [ ] A long dialog on a short screen (nx_333, or a phone on its side): the main menu's update dialog with long
      notes (a long error passed). With a pad: a third word Scroll beside the buttons, UP / DOWN
      move the text 72 dp a press, a held key keeps moving, a tap on Scroll steps down and returns to the top from the
      end; LEFT / RIGHT still move the light, A and B still answer. A short dialog shows no Scroll word.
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

- [ ] Session roots: a Download Play client, Kids Mode for a kid (no Options).

## Netplay sheet and Wii U local online fixes (fix/netplay-lifecycle): checks owed

The Join list drops a host that stopped and follows one that changed game; a Kids Mode lock closes the Netplay sheet;
the USB cable stops when the game after a handshake does not launch; the Wii U local server survives a cut-off or IPv6
packet, logs out a client that reconnects from the same port, frees its ports on a failed bind and compares sequence
ids across their wrap. Unit-tested (nexlocal over real sockets); the cable and the Join list also
ran between two Novas (2026-12-28).

- [ ] Two phones, Mario Kart 8 local online: a normal session; force-close on one phone and rejoin within a minute;
      the idle stop fires after both quit.
- [ ] Wi-Fi Join list: a host that stops leaves within about 5 s; the highlight stays on its host when a row
      above leaves; no flicker on weak Wi-Fi.

## Dead code removed (chore/dead-code): checks owed

Code no caller reached is gone: unused tile, list, tab-row and detail-page options in the menu, the built-in shader's
multi-pass framebuffers, the game view's own pad handlers, unused load paths and test-only members. Nothing should look
or behave differently. On the Nova (2026-12-21, shrunk perf build, before the last merges of main): nine consoles
(NES, FDS, GBA, PS1, Dreamcast, DS, N64, GameCube, PS2) launch, draw and quit with no log fault.

- [ ] GameCube at 1x: Default and Sharp showed no difference on the Nova (the other cores did, 2026-12-24); compare at a
      resolution below the screen's with Sharpness at its ends.

## Game shortcuts on the phone's home screen, issue #360 (feat/home-screen-shortcuts): checks and docs owed

Unit-tested only (menu rules, shortcut launch, recents, missing games); not run on a device yet.

- [ ] Fold: both screens; a crash or hang notice after a shortcut's game keeps the menu up.

## Touch Controls: Hide (feat/hide-touch-controls): checks owed

Emulator Settings / Game Settings / in-game Options → Controls → Touch Controls (Show / Hide, per console, per game).
Hide lays the game out as with a controller connected; Back opens the menu. Tried by hand on the Fold (2026-12-18):
works; 3DS with the skin on and off again on 2026-12-24.

- [ ] 3DS stylus mode on, then Hide: a tap is still a direct touch.

## Widgets page (feat/widgets-page): checks and docs owed

Run on the nx_333 and nx_phone emulators (API 35) and installed on the Nova: add, the allow prompt, cancel, setup OK and
cancel, sizes, the loop, rotation. Not yet checked:

- [ ] Fold (inner screen held the other way round; the rest passed 2026-12-24) and a tablet (Tab S10 FE): 60 dp cells, the width decides the columns, the
      grid centred; a widget wider than the grid is drawn at the grid's width and is its stored width again on the wider
      screen; a rotation keeps the widgets and Edit's step.
- [ ] Auto Backup onto another phone: the Widgets setting kept, the page empty.

## Held L2 / R2 letter jump (feat/held-letter-jump): checks and docs owed

Checked on the Nova: a held L2 / R2 keeps jumping by letter.

- [ ] Fold and a Bluetooth pad: a held L2 / R2 repeats (a pad whose triggers are axes only may send one press).

## Listed in Android's Default home app (fix/home-app-listed): checks owed

- [ ] Fold (One UI; it is listed there, seen 2026-12-24): no "which home?" prompt after a plain install; picked there, Home opens it; Use as home screen Off hands home back and the app is still listed after
      it is opened again.

## Top row toggles, lower rows with a pad, layout shortcut sides (fix/top-row-layout-toggles): checks owed

Installed on the Nova, the Fold and nx_333 (debug controller flag) while it was built; the final build is not yet checked
on a device. Docs: nx-redux-docs #125.

- [ ] SELECT + Left / Right with the Layout icon hidden steps the layout (with the icon shown it passed, vertical sides
      included).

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

## Card sizes, cut-out rows, small screens (feat/card-size-tuning): checks and follow-ups owed

- [ ] Optimize images on a real library: Mixes trimmed of their clear edges in place, nothing lost on a SAF home.

## In-game menu tabs, the panel's shader picker (fix/ingame-achievements-players-tabs): checks owed

- [ ] 3DS on the dual screen with Shader Screens Both: the shader preview takes the panel down and its strip sits over
      the touch screen; the Fold's cover / inner split too.

## Scraper matches, tabbed Change art, square art (feat/scraper-matches): checks and follow-ups owed

- [ ] ScreenScraper: confirm the live API answers a game lookup by gameid (sent together with romnom + systemeid).
- [ ] Device checks of the later parts: Fetch missing details (info-only lookups), SteamGridDB Square / Landscape /
      Portrait / Hero switches and their "none" memory, Optimize images (Settings → Storage) on a large library, WebP
      art read by the handheld after Device Sync (hero folder included), Android apps' art in
      `Roms/Android (ANDROID)/.media` (first-start move from private storage, 2D box / wheel / 3D box from a fetch),
      Backdrop and List backgrounds (Hero first, right-aligned on tall screens), Portrait in the Backdrop box chain.

## Multi-disc playlists (#284): device checks owed

- [ ] Multi-disc in an extra folder the scan cannot write to: discs swap through the launch-time playlist (one with its
      `.m3u` passed).
- [ ] A Saturn or Dreamcast set: the written .m3u boots and swaps discs; the DC VMU and Saturn .bkr follow it.

## 3DS Disable Right Eye Render, Accurate Multiplication off: device checks owed

Checked on the Nova: the option reads back from the probe; Mario Kart 7 holds 60 fps on both APIs at 1x and 3x.

- [ ] A game with Accurate Multiplication off: no new lighting or shadow glitches (saved per-game configs keep it on).
- [ ] Graphics API Auto on an Adreno phone with a custom driver: the 3DS starts on Vulkan (the system driver and the
      fallback to OpenGL ES passed).

## Shrunk release build: device checks owed

The release build is now shrunk (not renamed) and ships a baseline profile. Checked on the Nova on the perf build: the
menus, and one launch, picture and quit for 20 consoles (`tools/device-tests/launch_sweep.sh`). Still open on a
shrunk build:

Passed on the perf build of 2026-12-26: one Wi-Fi netplay session between the Nova and the Fold (each hosting once, the
other told when one leaves), a console's artwork fetch, a BIOS import, a custom GPU driver install (a PS2 game ran on
it), saves exported and one imported back, one game each for 23 consoles on the Fold's cover screen, the Fold's menu on
both screens, RetroAchievements signed in from scratch and one unlock (Fold), first setup on a clean install (emulator).

- [ ] An update does not install over a running game.
- [ ] The in-app update on the signed github release.

## Menu polish pass: device checks owed

Passed on the Nova (one screen, 2026-12-01): the options menu's group names in one column (7 and 8 items) and two
(9, the right column starting a group), nothing scrolling; the Details panel opening on Details, its screenshot with
the 3D box on the corner, the facts beside it, both tabs' gutters, L1 / R1 in the tab row; the game list header
("0 of 27 · Next: Midway", "Today, 18s total" under it); the Games tab's hints (Options, Netplay, Details) and none
under the Search keyboard; Home's Grid ending level with the Games Grid; the Title and hints pictures in Settings.

- [ ] Details panel after a real sign-out: no Achievements tab, prompt or error; with it open, stepping through games
      not visited yet keeps it open on those with details and closes on one without.

## GameCube / Wii Patches tab: device checks owed

Passed on the Nova (Super Mario Sunshine, Kirby's Return to Dream Land): the core's list, the Patches tab with the
60 FPS / widescreen codes (gone from Cheats), Save for game (codes in `nx_cheats`, no deviations, no aspect line) and a
relaunch, the GameCube "Takes effect at the next area or a fresh start" note, Dolphin's own patch row (Kirby).

- [ ] A game with a patch Dolphin turns on by default: shows on; switched off + saved stays off after a relaunch
  (none on the Nova).
- [ ] The Wii notes ("Takes effect after Save for game and a fresh start" / "…when the game starts fresh") on a Wii
  game with a widescreen code (3 Wii games ship one).

## PSP ad hoc over the USB cable

Still owed:

- [ ] `psp_cable.py` `second` and `late` with the Nova powering the cable: run only with the Fold powering it, since the
      Fold's wireless debugging went off as soon as a game started the other way round.

## Skin review pass (DS / 3DS SWAP in the strip, every device's boxes): device checks owed

- [ ] 3DS: SWAP sits in the middle of the touch shortcut strip and swaps the screens; no SWAP left on the pad.
- [ ] Fold 8 Ultra inner screen sideways, flat: every console on the dual-screen board (game over the hinge, controls under it), the menu too; half-folded the same with the hinge drawn.
- [ ] Fold inner screen upright, flat and half-folded: controls 12 dp up, DS columns, the GameCube's two-pad blocks; 3DS / Wii U bottom screens as the N64's / GameCube's.
- [ ] Phone, tablet, Fold cover, Flip inner, each way up: a console of each kind looks as on its review sheet (nx-skins `renders/review/`).

## Review round 3: device checks owed

- [ ] RA: revoke/sign out mid-game, unlock, sign in, sync → the unlock arrives; quit right after an unlock → no toast during the quit.
- [ ] Merge a split console in the home summary → play time follows the games. (Nova 2026-11-22: not run, every game is in the read-only SD extra.)
- [ ] A game from a picked file still opens.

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

Device checks still owed (need hands on the device):

- [ ] Sound (the top screen was detached when the last change was built): Move to bottom and Swap leave a playing video
      playing; Close and Home on the shown menu pause it. Closing the top app pauses whichever app is playing, also one
      in the background on the bottom; an app displaced from the top by another, or one that left by itself, is not
      paused.
- [ ] No black screen: detach the top screen (top cleared with a bottom app in front; the same with a game in front; menu
      in front with an app on top), then attach it again; the second screen switched off with a cover and both apps open.
- [ ] Back and Recents: Back out of the top app at its root (injected Back did not reach it): it neither plays nor shows
      again and the pad still drives the menu. The top app picked from Recents moves to the bottom and the top frees;
      with the top cleared, an app opened from Recents does not bring the cleared app back.

## Controls editor: skin and overlay layouts

Device checks still owed:

- [ ] Existing skin tweaks from before the upgrade still land where they were.

## Wii / GameCube netplay (Dolphin NetPlay, phone to phone)

Passed on the Fold (host) and the Nova (joiner): Double Dash and Mario Kart Wii races in sync with player 2 on the
joiner (Classic Controller on Wii), the lower of the two internal resolutions, leave mid-race both ways, the background
grace, the host's 60 s limit with no joiner, a quit while the joiner is still connecting, the host's save written back
and the joiner's untouched, the Netplay sheet, a phone hotspot. Still owed:

- [ ] A dump of another revision or region with the same file name: "different copy" on both sides, then the end dialog.
- [ ] Two phones of other GPU families (Adreno against Mali or Xclipse): sync held only across two Adreno phones.
- [ ] A Nunchuk or MotionPlus Wii game over netplay (motion goes in the synced Wiimote state, untested).

## Review bug fixes (PR #102): device checks still owed

Already passed on the Nova: game smoke test (GBA, DS, PS), play time across menu and back, Device Sync wake and
Wi-Fi locks with the screen off, the 5-minute search limit, and settings reaching a resumed game.

Fold or Flip:
- [ ] Game on an external monitor or DeX: the second-screen panel never covers the game; the phone screen is offered
  instead (or dual screen stays off)

Any device:
- [ ] RetroAchievements: Sync now from the menu while a game earns an unlock (dual-screen menu): the unlock is kept (RA not signed in on the dev app)

## Review performance fixes (PR #103): device checks still owed

Game and video:
- [ ] A System buttons binding works in game, also after changing it in Settings and returning to the running game

## Repetition extraction (PR #105): device checks still owed

Already passed on the Nova: GBA, DS, PS smoke; GBA, PS2, GC, Wii, PSP, 3DS, DC and N64 run, hold under the menu,
survive Home and return, quit, and load their auto state again (slot 9).

- [ ] DS/3DS hat d-pad and L2/R2 as axes; GC and DC analog triggers; DS/3DS face and L2/R2 keys (axes need a pad with a
  hat and analog triggers; DS R2 and 3DS A keys reach the cores, Nova 2026-11-22)

## AppState and GameActivity splits: device checks still owed

Already passed on the Nova (AppState split): the menu starts with Home and Continue; Continue launches the game; the
in-game menu opens; quitting returns to Home with play time refreshed; the Tools tab opens the Apps drawer.

Game side (GameActivity split):
- [ ] N64 with a hi-res pack launches from the menu.
- [ ] Wii: Motion recentre.
- [ ] DS 3D resolution: Auto follows rotation and fold (the Fold); the software-fallback notice.
- [ ] A SAF cue/bin with a missing track still refuses with the error (the Nova has no SAF home or folder)
- [ ] 3DS then Wii in a row (and back): motion works in the second game when the phone moves (the sensors start and stop with each game)
- [ ] Touch shortcut buttons in a netplay game that is not DS or 3DS (speed shortcuts hidden).
- [ ] 3DS New Controls Auto reads the title (needs the drawn pad).

## PS2 (ARMSX2 3.0.3): device checks owed

Device checks still owed (the areas the core patches touch):

- [ ] Memory cards: a card from an older pin still loads.
- [ ] 16 KB pages (nx16k): a PS2 game starts and runs on 3.0.3.

## Dreamcast: HLE BIOS when dc_boot.bin is missing

- [ ] Netplay with no BIOS on one phone: the session starts, both sides on HLE, no drift.

## Wii U on Cemu

Device checks owed:
- [ ] Fold: Performance 2x on Mario Kart 8 draws right; fold/unfold and a second display mid-game keep the launch scale.
- [ ] Fold inner portrait and half-folded skin (round 13 layout); phone landscape with a skin starts Single screen (the TV alone).
- [ ] In-game menu after SWAP hides the lower-glass screen (3DS, Wii U).
- [ ] Core message toasts: no noisy core floods (a long shader compile, the FDS disk swap, Azahar wireless on a second display).
- [ ] Release build: a Wii U game starts on the Cemu core from CI.
- [ ] Extra controllers as Pro Controllers: two-player Smash; a slot set to Empty on the Players page unplugs its Pro Controller. Passed on the Nova: Donkey Kong Country: Tropical Freeze and Mario Kart 8 two-player, and an 8BitDo joining at Mario Kart 8's menu. An 8BitDo Ultimate 2 in Switch mode reports its bottom button as B, so its A and B land swapped.

## Wii U Local Online (nexlocal, cores/patches/cemu/0007)

Checked on two Retroid Pocket Novas: Mario Kart 8 Worldwide, Regional and Friends rooms and races, a full Worldwide race on the phone-hosted server, the election (staggered and simultaneous starts, a host quitting mid-session), the game reconnecting to a new host without a restart, Local Online off by default (nothing runs), another game told "no server". Big Screen on a Nova with a DisplayPort screen: unpicked, the TV on the DP screen and the GamePad on the built-in one; SWAP swaps and saves.

Device checks owed:
- [ ] Three or more phones; a phone on the host's hotspot; the Fold as one of them.
- [ ] The Wi-Fi lost or changed mid-session (the host's address changes).
- [ ] Without online (Local Online off): another online-capable Wii U game than Mario Kart 8 and Splatoon.

## Merged features: checks owed

DS / 3DS microphone (#36):
- [ ] Mic permission denied: the blow-noise fallback passes a real blow prompt.
- [ ] A 3DS game that uses the mic.
- [ ] Toggle mic from a controller.

Import BIOS (#163):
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

PS1, PS2 and PSP told apart by the file (#366):
- [x] Emulator (2026-12-28, made-up discs, a real PS1 `.chd`, PPSSPP's sample PSP files): PS1, PS2 and PSP `.pbp`,
      `.chd` and `.iso` list under their console after a Rescan. On both PS1 emulators a two-disc `.pbp` changes disc from
      the Disc row, and a save state and the resume point made on disc 2 come back on it.
- [ ] A phone, with real games: a multi-disc PS1 `.pbp`, a PS2 DVD `.chd` and a PSP `.chd` in a folder that names no
      console list under their console and start; the panel's Swap disc changes the `.pbp`'s disc.
- [ ] A loose PS2 CD as a `.cue` with its `.bin` is Unassigned (it listed as PS1 before): the core takes no `.cue`, and the
      sheet hides the `.bin`, which the core opens and which lists on its own. Decide whether such a pair lists as its `.bin`.
- [ ] Docs: the Library page says how a game in a folder that names no console is placed.

Console in a placed game's menu (added ROM folders):
- [x] Emulator (2026-12-28): a PS1 `.pbp` listed as PSP and a PS2 `.chd` in a PlayStation folder change console, stay after a
      Rescan, and Auto takes the `.pbp` back; nothing is written in the added folder.
      An `.rvz` under Wii goes to GameCube; a `.bin` in a Game Gear folder goes to Genesis on GPGX and stays after a Rescan.
- [ ] PSP: a PS1 `.pbp` started there crashes PPSSPP (null pointer in `MIPSState::RunLoopUntil`, right after its "PS1 games need
      the PS1 emulator in the PSP's firmware" message); seen on the emulator, 2026-12-28. It should say so and close.
- [ ] A phone, with real games: change a game's console, start it, then Auto.
- [ ] Docs: the Library page's Console part covers games that already have a console, and says saves, states, play time
      and fetched art stay with the console they were made on (Fetch art gets the new console's).

## Sega Saturn

- [ ] An achievement unlocks (if not: Saturn is show-only).
- [ ] Saturn on a physical pad: C and Z are reachable.

## Sharp X68000 (PX68K)

- [ ] A game that writes to its zipped disk keeps the write after a relaunch (the `.pxo` journal in the save dir).

## One pass per device: checks owed

Checks of many merged branches, done together per device.

- [ ] Fold, the menu (cover, inner screen both ways up, half-folded; with the pad skin and with a controller):
      - every page in every layout and art type (Home, Games, Consoles, a console's list, Apps, the Layout panel on each
        tab) against `reference-screens/`; nothing clipped;
      - the 35 dp rows with a pad or the skin: tab words and hints whole;
      - unfolded with the two-screen skin upright: the Layout icon alone, Recent and Search through SELECT and START;
      - the Info groups, title parts, Recent / Search icons and the Carousel end swipe (Home, a tab, the Games tab);
      - Page title, Button hints, the Info groups and Home stats switched on and off never move the layout or the
        selected card;
      - a greyed Grid tile at rest and while it fades; a List background through unfold and rotate (no blink); fold and
        unfold within the first second after launch; every pad skin stepped through;
      - the menu skin's small top glass: details and stats fit, the stats shelf hides whole when too short;
      - the Artwork page on the cover fits while a fetch runs.
- [ ] A tablet (Tab S10 FE), on its side and upright: the same pages and layouts; Home's dock and chips, the Games tab's
      Grid top block, no Info rows; upright with the two-screen skin the Layout icon alone.
- [ ] The Nova with its second screen:
      - the menu's pages and layouts, the top screen's hero background, synopsis and play line; Consoles vertical
        Carousel keeps its spacing, Games <-> Consoles in List keep their rows, a setting never moves the selected card;
      - Home hidden, then shown: the top screen follows as before (the Fold and the tablet's dock too);
      - SELECT + Left / Right skips the vertical steps, and the stored side comes back on one screen;
      - no Widgets page in the loop with the menu on the second display (L1 from Home goes to the last tab), back on one
        screen; Add widget open at that moment closes;
      - Touch Controls Hide and Show: the second screen's picture follows;
      - first setup's Bottom screen step;
      - Search another name with the menu on the second screen and Android's keyboard chosen: the NX keyboard opens there
        and the hint bars step aside;
      - Details panel: achievements only, "X Achievements", no row in the menu for a game without a set.
- [ ] Android 8 to 10 (an emulator): an in-game box stays above Android's keyboard; opening a game keeps the menu drawn
      until the game covers it; screenshots stay PNG on 8 and 9 (lossless WebP needs Android 10); Continue cards with
      trimmed resume frames.
- [ ] Play build (no All files access): the App Drawer's Uninstall shows Android's confirm; on a SAF home the scrape and
      sync files beside the games are still written and a BIOS import lands; an MSU-1 pack streams; an N64 pack in
      `Textures/N64/` loads.

## Device Sync: checks owed

The confirm page and the sync safety fixes changed no protocol: an older build on the other side still syncs.

- [ ] Phone ↔ Brick with the handheld's update, Wi-Fi and cable, both ways:
      - several cable syncs end on Done, never "The network was lost.";
      - each confirm page shows the other's IP, matching the IP that device shows for itself;
      - a Classic NES cart's states meet in `GBA-mgba`;
      - a multi-disc set: the .m3u and the renamed saves arrive, and the Brick lists the game once;
      - `.media/info/` for home games arrives and shows without re-fetching;
      - unattended `sync_test.py` presses A on the Brick's confirm screen and finishes.
- [ ] Phone ↔ phone, over the cable too:
      - each confirm page shows the other's IP, as above; `.media/info/` arrives as above;
      - a long sync (ROMs on, one large file) finishes: the 5-minute limit must not end a transfer while an rsync
        connection is open;
      - an MSU pack in an extra folder arrives whole; a loose set's `.msu`/`.pcm` or cue and tracks travel with its ROM;
      - a Saturn `.bkr` arrives.
- [ ] An old build on the other side still syncs, in both roles (old server: A here, then it runs; old client: A here
      within its 30 s wait for READY).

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
- PSP cable: Tekken 6 does not open its lobby again after a cable was pulled while it was in one, on any build: the
  players meet on the Wi-Fi in the open lobby, or start the game again.
- PSP cable: the Nova's System UI crashed once and restarted as the cable's network closed (its own Wi-Fi status code);
  the game went on.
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
- Never tried on: a Flip (menu margins, small cover screen, its boards), a handheld with two touch screens (Thor, Duo), a
  custom GPU driver on Android 9 to 12.
- First setup on a phone with one storage whose NXRedux folder cannot be made (a file of that name, a full storage): the
  error shows and there is no other choice; the player frees space or removes the file.
- Android 10 and older and the Play build pick the home with Android's picker.
- A game's home screen icon started with the menu on the second display: only the phone's window is covered, the menu
  there may show for a moment.
- The Android 15 emulator cannot run 3DS: it has OpenGL ES 3.0 only and the core crashes on a function it lacks.
- Tests: the rsync unit tests (`SyncRomsRsyncTest`, `SyncSavesRsyncTest`, `SyncPerDeviceRsyncTest`) can fail with
  "Connection reset by peer" or rsync's exit 5 while the Mac is very busy; about 1,500 plain rsync copies under heavy
  load did not. A failing test prints the server's log: read it the next time one fails.
- Core pins: Mupen64Plus-Next skipped at 15bada85; its one new commit (EGL display ownership) changes nothing on
  Android. Take it with the next bump that has real changes.
- PSP: a quit crash seen once on the Fold: SIGSEGV in PPSSPP's `DrawEngineGLES` constructor under `retro_unload_game`, a
  quit before the game finished booting behind a USB dialog.
- PSP cable: from review, not seen on a device: the Wi-Fi lost mid-game is never told to the runner (`LaunchPipeline`
  `onLost` only clears `pspWifi`; `pspWifiUpdate` sends nothing for no address), so with a cable coming the election may
  serve alone on the old Wi-Fi address after the hold. A fix would send both addresses as empty on a loss with no cable
  session; a brief Wi-Fi drop would then clear them too, so it needs two phones to prove.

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
- Game panel (two screens) rework. Check with it: the shortcut tiles in two columns (a panel under about 384 dp wide); the
  Achievements tab with none and the Patches tab while it loads; the largest and smallest system font; the Panel and Game
  pills (same size and ring, act only when the finger lifts on them; the Game pill over the save strip is see-through);
  Back on an achievement dips; the Fold's one-screen board keeps its piece strip; the arcade logo; All options opens
  Options, the Shader row opens the picker alone and B on its top level closes the menu, the Reset tile asks and Cancel
  resumes, a visual row changes in place with no strip.
- DS / 3DS: custom screen sizes: a bigger main screen and a smaller second one than the layouts offer now, without
  switching layouts (#276, asked for small phones).
- DS / 3DS: PNG overlays (CRT frames and the like): hidden today because the app places the two screens itself. Unlike a
  shader they stack with 3D Resolution (#276).
