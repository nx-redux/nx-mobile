# TODO list

## In-game pop-ups: the app's own modal (feat/in-game-dialogs): checks owed

Could not start, the Wii U memory warning and the box for a game's own keyboard are the menu's modal in place of
Android's dialogs, over the whole screen. Sideways, a box typed with Android's keyboard is its field alone (Search,
Rename and sign-in too), which was squeezed out before. Seen on a phone emulator.

- [x] Nova, 2026-12-24, its own controller: Wind Waker HD's name screen by touch and OK, by A, by B then "Type", by B then START;
      a zip that does not open shows the failure box with the ring on Back, A and B leave.
- [x] Nova, 2026-12-24: Google's keyboard no longer covers a box with its own text page (the game's box and the menu's Search).
- [ ] A long failure text scrolls with a controller's d-pad.
- [x] Phone emulator, 2026-12-24, Android's keyboard, sideways: in Rename a controller's DOWN brings the buttons back and lights OK.
- [ ] Android 8 to 10: the box stays above Android's keyboard.
- [ ] Release note: in-game pop-ups match the menu.

## Artwork memory and Fetch by console's counts (fix/artwork-memory): checks owed

Change art's links are kept in one file per console folder and only the last used are in memory (3,000 games with 25
links each: 36 MB for the whole library, 2 MB for a console), the picks in a small file of their own; the older single
file is moved once. libretro-thumbnails' name lists are kept for the current console only. Fetch by console's preview
beside the Artwork page counts again once the info files are read or the library's art was checked.

- [x] Nova updated from main's build, 2026-12-24: the 13 games' lists, a pick and a deleted screenshot are the same in the
      new files, also after a restart, and a fetch of the game leaves the screenshot deleted.
- [ ] Artwork on a wide screen, Fetch by console highlighted right after opening: the counts settle without a key press.

## DS Download Play: a game downloaded before (fix/ds-download-play-stall): checks owed

A guest with a copy kept from an earlier download told the host it had everything before the host sent any data, and
Mario Kart DS then never started: the guest stayed at 100%, the host on "Please wait". The host's goodbye at the end of
the download, when it came after the received game had booted, could close that game as if the host had left. Host test
for the first; the second by its log on two Novas.

- [x] Two Novas, 2026-12-23: Mario Kart DS from a kept copy and from a fresh download reaches the match menu, a race runs
      in step on both, and the received game closes when the host quits. The game's own loading after the download took
      about 90 s, and a course about 75 s, over Wi-Fi with 9 ms between the two.
- [ ] Release note: joining a game downloaded before.

## Download Play finds games by itself (fix/download-play-wireless): checks owed

The DS and 3DS Download Play rows run with local wireless on whatever the console's Local Wireless says: the DS row listed
nothing with it off (the default), the 3DS row refused to start. A save from the row never changes the console's setting,
Restore keeps the link, and the rows' Game Settings have no Local Wireless row. The host's game still needs it on.

- [x] Two Novas, Local Wireless off on the guest, 2026-12-23: the DS row lists and receives Mario Kart DS; the 3DS row
      lists and receives Mario Kart 7 and reaches its race menu with the host.
- [x] In the received game, Save Changes for the console writes no Local Wireless line (DS and 3DS).
- [ ] Release note.

## Small core faults (fix/small-core-faults): checks owed

Rare faults in our core patches: a DS Download Play host with tiny packets no longer hangs the console, a received DS
game's radio off reaches the room, a Pokémon Mini game left right after a resume keeps its state, a GameCube / Wii match
that fails to start or closes ends cleanly, a cheat typed with extra spaces can be switched off again, no half emoji in a
player name. Host tests for the DS download, the Pokémon Mini state, the cheat text and the name; the rest by reading.

- [x] Two devices, DS Download Play: receive a game, play a round, leave it (Nova and Fold, 2026-12-23).
- [x] Two devices, a GameCube or Wii match: starts, runs as fast as before, and leaving it does not hang (Double Dash,
      Nova and Fold, 2026-12-23).
- [ ] Release note: the Pokémon Mini state.

## 3DS core: damaged save states, leaving and coming back (fix/3ds-ds-core-faults)

A cut or damaged 3DS save state is refused ("Load failed") before it touches the running game; it used to crash it. Home
and back in a 3DS session no longer holds the app up while the host does not answer (up to 1.5 s). Both run on the Nova,
with the Fold as host, 2026-12-23.

- [ ] Release notes: both fixes.

## Link core fixes (fix/core-link-fixes): checks owed

nx-redux #423's fixes in the shared link code (gpSP, mGBA, Gambatte). Host tests only.

- [ ] Two devices, GBA Wireless Adapter on gpSP and on mGBA: a link, a leave and a second link in the same session.
- [ ] Two devices, a Game Boy link that drops and reconnects.

## Small leftovers: text roles (chore/ui-text-leftovers): checks owed

The last hand-written text sizes are roles: a drawer's words 22 sp as the in-game menu's, the game panel's row names 16,
notices and the warning box 15, a page's lines 16. Seen on a phone and a 3.3" emulator, on a test page only.

- [ ] A game's menu (hold or X) on a narrow upright phone and on the 3.3" screen: the drawer (up to 90% of the
      page) leaves enough of the list to tap; its rows whole ("Remove from Android games" ends in "…" at 360 dp until
      selected), the last row reachable.
- [x] Two screens: the game panel's Cheats, Patches and Achievements tabs on the bottom screen (Nova, 2026-12-23).
- [ ] Two screens: the game panel's Players tab.
- [ ] Kids Mode, unlocking on a phone held sideways, at the default and the largest font size: one row of four chips,
      then two rows of two.
- [x] Menu: a short message at the top reads well at 15 sp (Nova, 2026-12-23).
- [ ] Menu: a long message at the top on a narrow phone wraps clear of the screen's edges.
- [ ] Widgets, Edit: the ✕ and + sit centred on their discs.
- [ ] Button layout editor, a phone upright: "Size N% · drag the corner" whole at 13 sp.
- [ ] Kids Mode: the clock and the tiles; a wrong PIN's line.

## Titles: text roles, a brighter section title (chore/ui-text-titles): checks owed

A panel's or pop-up's title is 16 sp, the grey line under it 13, a group's title the small capitals of Settings, now in
the hint grey everywhere, a step's or a tool's big title 30. Seen on a phone and a 3.3" emulator, mostly on a test page.

- [x] Nova, 2026-12-23. Two screens: the top screen's "ACHIEVEMENTS · 12 OF 96" over a bright screenshot, and the game panel's title, clock
      and Save states on the bottom screen.
- [ ] Change art: the game's line (13 sp) and the note at its right ("Saved to …") on a narrow panel, a long title.
- [x] Nova, 2026-12-23. Artwork & Metadata without a SteamGridDB key: the key card's title (14) and text (12).
- [ ] Button layout editor: Cancel after a change asks "Discard changes?" (15 sp).
- [ ] Netplay, Host Game over Wi-Fi, a narrow upright phone at Android's largest font size: the device's name and address
      (23 sp) with the address whole; over a cable, USB.
- [ ] First setup on a tablet: the welcome page's parts, close together, on a large screen.

## Buttons: one text role (chore/ui-text-buttons): checks owed

A button's word is 16 sp everywhere (`NxTextSizes.button`), 14 in three narrow places, 20 on the welcome page and the
Bottom screen step; setup's buttons are the app's pill button. Seen on a test page only, on a phone and a 3.3"
emulator.

- [ ] First setup with a controller and with touch only: Continue / Skip, and the folder picker's Use … / New folder
      with a long folder name (it ends in "…", New folder whole).
- [ ] Pop-ups on a narrow upright phone, touch only and with a controller: the first launch's tip (Got it / Don't show
      again) and Quit Game's (Save & Quit / Quit) show every word whole.
- [ ] In a game: a notice with buttons (the DS / 3DS / Wii U layout tip, the PSP multiplayer tip).
- [ ] Touch shortcut pills, a phone upright with a controller attached and all four set: every word whole, the pills on
      two lines when one is too short.
- [ ] Two screens: the panel's shortcut tiles (two columns under about 384 dp of width), its Game pill and the Back pill
      of an achievement's details.
- [ ] Button layout editor, a phone upright: its four buttons (Reset group, Reset all, Cancel, Save) whole, at Android's
      largest font size and on a 360 dp wide screen.

## Cards and tiles: text roles (chore/ui-text-cards): checks owed

The words on cards and tiles are roles (`NxTextSizes`, "Cards and tiles"): figures 24 (18 on a narrow or landscape
card), a card's name 16 (14), the small grey line 12, a tile's name 12 (14 in Kids Mode and on the top screen's shelf),
words in place of a picture 14. Seen on a phone, a tablet-sized and a 3.3" emulator.

- [x] Nova, 2026-12-23. Two screens: the top screen's shelf (names 14, captions 12) and the game panel's slot strip on the bottom screen
      (seen on a test page only).
- [ ] Game Switcher, a game with no preview: "No preview" (14 sp) reads well on the full screen.
- [ ] Layout popup: every layout's name (12 sp) fits its cell, none cut; at Android's largest font size the words
      stay as they are.

## A setting's row: three text roles (chore/ui-text-settings): checks owed

A setting's name is 16 sp, its value and choice words 13, its description 13 on a 17 line, on every page that shows
settings (the Layout panel's names are 13). Seen on the Nova and two emulators.

- [x] Two screens: the game panel's Settings tab on the bottom screen (Nova, 2026-12-23).
- [ ] Fold's cover upright: a setting with long choice words (Screen Scaling) keeps its segments beside or under its
      name, none cut.

## Selection description: one text role (chore/ui-text-synopsis): checks owed

The selected game's description is one text role (`NxTextSizes.selectionSynopsis`), 13 sp as the facts beside it: the
Details panel's (was 14), a tablet's top block's (15) and the top screen's (16) come down to the captions'. Seen on the
Nova, and on a phone emulator set to a tablet's size.

- [ ] Tablet, a long title over two lines: the description's one line (three on a tall one) and the figures under it
      sit clear of the grid.

## Home's welcome card (fix/home-stat-card): checks owed

With no recent games, the card in Continue's place shows its whole text in every Grid and Carousel card size; the
Carousel has no All games card beside it and says "Pick a game" under the welcome line. The All games card's line is
the consoles alone, Most played's the time alone. Seen on a phone (upright) and a 3.3" emulator.

- [ ] Tablet, no recent games: the welcome card and its details in the Grid and the Carousel.
- [ ] Carousel, no recent games: play a first game, quit: Continue is selected and All games is left of it.
- [ ] Release note ("the welcome card on a new Home no longer cuts its text").

## App drawer: Add to Android games, App info, Uninstall; Remove from Android games (feat/drawer-uninstall): checks and docs owed

The drawer's menu adds Add to Android games, App info and Uninstall (apps the user installed only; Android's own
confirm, REQUEST_DELETE_PACKAGES); an Android game's menu adds Remove from Android games, its Home pin staying as the
app's. Settings → Library → Android games (the picker) is removed. Nova checked by adb (2026-12-22): system app without Uninstall, App info, Pin then Add to Android games (pin
moved), Remove from Android games on Home (pin back to the app), Uninstall Cancel and OK (drawer drops the app).

- [ ] Fold (touch): the same menu by long-press; App info opens as its own card in Recents.
- [ ] Play build: Uninstall shows Android's confirm (the permission is in the shared manifest).
- [ ] Docs (nx-redux-docs): App Drawer page (the three items), Android games page (Remove from Android games, the
      Home pin staying), Library page (the Android games picker row is gone: the drawer and the game menus replace it).
- [ ] Release note ("uninstall apps, open App info and add apps to Android games from the App Drawer; remove a game
      from Android games from its menu; Library's Android games picker is gone").

## RetroAchievements and Game Tracker list art order (fix/list-art-order): check owed

Both lists take a game's square art, else its 2D cover, else its screenshot (never a SteamGridDB hero), else its 3D
box. Unit-tested for RetroAchievements.

- [ ] Achievements and Game Tracker on a phone: games with square art show it; a game with only a 3D box still shows it.
- [ ] Release note ("achievements and Game Tracker lists show square art first").

## RetroAchievements: an online unlock is kept on disk (fix/ra-online-unlock): check owed

An unlock the server takes during play is written to the confirmed journal, so the menu shows it unlocked without a
sync, and an offline start does not pop it again. Unit-tested.

- [ ] Unlock an achievement online, quit: Achievements and the game's progress show it unlocked at once; start the game
      offline: no second pop-up.
- [ ] Release note ("achievements unlocked online show at once in the menu").

## Selection name: one text role (chore/ui-selection-name): checks owed

The selected item's name is one text role in the accent (`NxTextSizes.selectionName` and its steps): 18 sp (16 on a
small screen) on name lines, in Carousel and Backdrop captions and as the Game Switcher's Full screen name; 38 (30) for
Minimal's names and the launch cover; 40 on a tablet's top block and the top screen's game title. Seen on a phone
emulator against main: Home, Games and Consoles in Grid, the Game Switcher's Full screen name, the Games Carousel
caption.

- [ ] Launch cover (a game's home screen icon): the name at 38 in the accent; a long name wraps inside its room and is
      not cut; a game with no wheel art keeps the name.
- [ ] Small screen (under 360 dp tall): Carousel-Vertical and Backdrop-Vertical captions' name at 16; the Game
      Switcher's Full screen band (name at 16 over its subtitle); the left-anchored Carousel and Backdrop rows; the
      launch cover at 30.
- [x] Nova, 2026-12-23. Two screens: the top screen's game title in the accent with its badge in the accent; a console's or a
      collection's title still in the ink.
- [ ] Tablet: the top block's name on Home and a game list, unchanged.
- [ ] A system font size other than the default (largest and smallest): the name line's second line stays in place on
      a game list's Grid; the name is not cut.
- [ ] A name with accented capitals on a name line (Grid): the accents are not cut by the row above.

## Menu and game motion, second pass (feat/motion-pass-2): checks and docs owed

Fades, glides and finger-following swipes across the menu and the game screen: overlays fade out, in-game toasts and
the Game Switcher and save slot swipes, the 200 ms game open, "Starting…" on a slow launch, the keyboard as an overlay
that slides, widgets settling where dropped, the art panel's pick and search. Each part tried by hand on the Nova
(2026-12-18), before the last review's fixes.

- [ ] Setup's finish (needs a fresh install or cleared data): the last page fades out, Home fades in rising; a first
      tip or the Android games question opening at the same moment does not look broken; with Kids Mode chosen too.
- [ ] Fold (touch): the press on setup, Widgets and Kids buttons; a widget dropped and resized on the cover screen; the
      keyboard over a page on the cover and inner screens, the prompt above the keys.
- [ ] A dual-screen handheld with the menu below: what the top screen shows while "Starting…" is up; a prompt's
      keyboard there.
- [ ] Android 10 or older: opening a game keeps the menu drawn until the game covers it (no empty screen).
- [ ] Game Switcher: a slow resume frame after a swipe (a heavy console's): the old picture must not show at the
      arrival side for more than a frame.
- [ ] Home screen icon: quit a game, step through a recording: no frame of logo and spinner on the way home.
- [ ] Cheats & Patches: a download that ends well shows the bar full for a moment; a press in that moment does nothing
      unexpected. RetroAchievements sync and Device Sync still swap at once (not covered).
- [ ] A short landscape window (nx_333): the typed prompt above the overlaid keyboard still fits.
- [ ] Docs (nx-redux-docs): none needed for motion; release note ("smoother menus: fades, a faster game open, swipes
      that follow the finger").

## Tag pill: one component (chore/ui-tag-pill): checks owed

Every small word tag is one pill (`NxTagPill`) in one size: 10.4 sp pinned, 16 dp tall, 9.6 dp after its name, the
word's capitals centred; shrunk only in a text row shorter than itself. Three kinds differ by colour: a badge beside
the game name in the accent (Minimal's selected name's tag too), a genre filled, a row's tag grey (dark on the pill).
Seen on a phone emulator against main: Home List, Home Minimal, Games List / Grid / Carousel with a badged game and
genres. The rest is unit-tested for its numbers only.

- [ ] Artwork panel, "Which game is this?": MATCHED after the name and year, outlined grey, dark on the selected pill.
- [ ] Achievement lists (the Details panel, the in-game panel with a muted one, an achievement's type under its
      details, the RetroAchievements profile's Recent unlocks): points, Muted and the type in the grey tag, selected or
      not; rows keep their height.
- [ ] Context menu, Game Settings and the Details panel headers: the badge after the title, grey.
- [ ] A Carousel card with no picture and a badge: the tag above the centred title.
- [ ] Tablet / TV Home and a tablet's game details (40 sp names, the accent badge), the top screen's Details title
      (grey): the 16 dp tag beside the big title reads.
- [ ] Game Switcher: the genre in its info line, also where the line is scaled down (the tag shrinks with its row).
- [ ] A caption whose name wraps so the badge starts a line (Vertical Carousel / Backdrop, a long name): the tag's
      place at the line's start.
- [ ] System font size at its smallest and largest: tags keep their size on Home List, a Grid name line and a
      caption; no line grows or clips.
- [ ] A Backdrop caption over a bright picture: the accent badge and the genre still read.
- [ ] Game lists in Minimal show the badge after the name (seen on the Nova: the Games tab, Hack and Beta, through
      moves, a List and back switch and a tab switch). Still to see: a console's and a collection's list in Minimal;
      a long name cut with an ellipsis before its badge.
- [ ] Minimal, Home's and the game lists': the selected name's tag is in the accent, the others grey (seen on the
      Nova: Home's Continue, the Games tab's Hack). Still to see: on a phone, the tag's colour crossing over with the
      name during the select ease; Home's tools strip holding the selection, where the name is outlined and its tag
      stays grey.
- [ ] Unchanged: BIOS missing on the top screen's console stats, In use on an artwork choice.

## Motion: one set of timings (chore/ui-motion): checks owed

Every menu animation takes its time and easing from `NxMotion` (quick 120, glide 150, settle 180, travel 220, follow
300, a linear fade 150). No time moved by more than 40 ms. Tried by hand on the Nova; a phone emulator walked Home,
Games, Consoles, the Netplay and Details drawers and the Game Switcher.

- [ ] In-game toasts and the progress pill: they open and close with no jump of the ones under them.
- [ ] Widgets page: Edit's controls and veil coming and going, a widget gliding to a new cell, a resize settling.
- [ ] Setup's last page giving way to Home.
- [ ] Android's Remove animations on: no animation runs, nothing is stuck half way.
- [ ] A 60 Hz and a 120 Hz screen: held D-pad steps in a list, a Carousel and Minimal keep up.

## Bars: one bar in the accent, one section title (chore/ui-progress-bar): checks owed

Every bar is `NxBar`: the accent over the ink at 22%, round ends, 4 tall (the game panel's volume 14). The
RetroAchievements profile's section titles are Settings' own (`NxSectionTitle`). Seen on a phone emulator held upright
(1080 x 2400) with made-up data, in White and Sky, and looked at on the Nova.

- [ ] A real job (RetroAchievements Sync now, a Cheats & Patches download): the bar glides to each report, runs to full
      and the result follows.
- [ ] Two screens: the top screen's achievements bar with a set part done, none done (the track alone) and mastered.
- [ ] The game panel's volume: a tap, a drag and the volume keys move the bar at once; 0% draws the track alone.
- [ ] Settings' group titles (a page, a slide panel, the largest system font size) as they were.
- [ ] A small screen, a tablet and a phone held sideways: a progress page and the RetroAchievements profile.

## Waits and empties: one spinner, three blocks (chore/ui-spinner-empty): checks owed

Every wait shows the app's own spinner (`NxSpinner`: one arc in the hint grey, 1.2 × the text it sits with, above the
words) in place of the Material one; an empty state never does. An empty page, an empty or waiting box and the one line
in place of content are three blocks (`NxEmptyState`, `NxEmptyBoxMessage`, `CentredNote`) with six text roles. Netplay's
texts end in "…". A progress page's spinner takes the bar's place under the status line. Seen on a phone emulator held
upright (1080 x 2400) only: Device Sync Wi-Fi searching (the spinner under the status line), Netplay Select Host
searching, Change art's tab searching box and "Looking…" tile, search "No results", the Game Switcher with no recents
(the B Back pill with Button hints shown, none with them hidden, B going back), RetroAchievements' profile signed out
and Achievements "No cached games".

- [ ] Loading overlay (a source sign-in, Delete art, Scanning library…, Saving… on Save & Quit): the 24 dp spinner over
      the message, centred; record the screen, it is short.
- [ ] Launch cover from a home-screen icon: the spinner one diameter under the name or logo.
- [ ] Game panel (touch-only phone or the Nova's two screens): Cheats and Achievements tabs with none (16 title, 12
      body), the Patches tab while it loads (spinner over "Loading the game's patches…").
- [ ] Widgets page with no widget: the line, then Add widget 24 under it; in Edit, the line alone.
- [ ] Details panel's Achievements tab: "Loading…" and "Downloading this game's achievements…" with the spinner; "This
      game has no achievements." and the could-not-download line without.
- [ ] RetroAchievements profile: "Reading your achievements…" with the spinner, centred; an account with no unlocks:
      the centred 16 sp line under the three sums; a failed first read (offline with no cached data) says "Couldn't
      read your achievements." with no spinner, and opening Profile again brings the reading line back.
- [ ] Netplay: Host Game's page (the spinner over "Waiting for player…", the address and the Wi-Fi line above it);
      Join a real host (Connecting…, Receiving saves…, You are Player 2); USB Cable with no cable (the USB lines with the
      spinner, nothing cut); a GBA game's "Reading the game…".
- [ ] Progress pages that swap the spinner for a bar: RetroAchievements Sync now ("Starting sync…", "Checking your
      account…", then the bar) and Cheats & Patches "Checking for updates…": the status line not moving as they swap;
      at the largest font size the spinner clear of a detail line.
- [ ] In-game menu → Shaders → a shader with no parameters → its settings: "No settings for this shader." at 13.
- [ ] Game Switcher Full screen, a recent game with no picture at all: "No preview".
- [ ] RetroAchievements → a mastered game with Locked only: "Everything unlocked." centred at 16, and inside the
      Settings rows block on its left edge.
- [ ] Game Switcher with no recents on a touch-only screen: no button, the back gesture closes it.
- [ ] A small screen, a tablet, a phone held sideways, and the largest and smallest system font size: the spinner
      grows and shrinks with its words; nothing cut in the Change art box and tile, the Netplay sheet, the game panel.
- [ ] Docs: the docs site may quote "No Recents", "No Preview" or the netplay texts with "..."; update them to "No
      recents", "No preview" and "…".

## Selection facts: one text role (chore/ui-selection-facts): checks owed

The text that goes with the selection's name (console, genre, year, publisher, play time, trophies, why it is on Home,
its place, the line over the name) is one text role (`NxTextSizes.selectionFacts`): 13 sp on every screen, 12 on a
small screen where it shares a block with the name. A game list Grid's two-line name line is 44 tall (40 on a small
screen), its grid starting 4 lower than it did. The Game Switcher's Full screen bottom row shows the stats on one line
whole or leaves them out. Seen on a phone emulator held upright (1080 x 2400) only: Home, Games and Consoles Grid name
lines, the Game Switcher with hints shown (stats left out, the line under the name), the Games Carousel caption.

- [ ] Small screen (under 360 dp tall): Home Grid's reason line and a game list Grid's second line at 12 in their 40
      band, the grid where it was; a centred Carousel and Backdrop caption's rows at 12; the place after the name and
      the tabs' "Arcade · 34 games" at 13 beside a 16 name; left-anchored rows and Vertical captions at 13 (name lines
      kept and side cards' size against `reference-screens/nx_333`).
- [ ] A console's or a collection's list in Grid (no console word, the place in the top row): the facts line alone
      under the name, its letters' tails whole; with Page title → Name off too.
- [ ] A game list Grid's facts line with a play time and trophies (their icons), and with a genre pill (16 tall,
      whole): the console word and the facts on one baseline.
- [ ] A phone held sideways: Home, Games and Consoles Grid name lines, the grid's start, the Carousel caption.
- [ ] Carousel-Vertical and Backdrop (horizontal and vertical) captions: the rows and the line over the name at 13; an
      upright phone shows a synopsis where three lines fit at 13; the card does not move between games.
- [ ] Game Switcher where the stats fit: held sideways, a wide screen, Button hints hidden (the stats across the whole
      row, nothing unseen answering a tap), touch only (the row the stats' own; no dark strip left when they do not
      fit). Moving between a game whose stats fit and one whose do not: the fade comes and goes, the hints stay put.
      A tap on the row beside a hint never resumes the game; a tap on a hint still acts.
- [ ] Details panel: the facts line at 13, with a banner and box and without.
- [ ] Tablet: Home's top block (the kind word beside the badge, the facts line) and a game list's (the console over
      the name).
- [ ] Two screens: the top screen's game details (genre line, next achievement, play line under the title) and a
      console's stats page at 13.
- [ ] A system font size other than the default (largest and smallest): a game list Grid's facts line whole in its
      band; the Game Switcher's stats whole or left out, never cut.
- [ ] Real devices: the Nova (the Grid's band, captions, the Game Switcher with its pad) and the Fold (cover and
      inner screens).

## Device Sync and list-file safety (fix/sync-save-safety): checks owed

An empty handheld save no longer replaces the phone's; a failed ROM listing lets the saves sync first; a finished sync
stays Done when a DONE repeat cannot be sent; recents, pins and hidden games are not rewritten after a failed read; the
scan checks a disc playlist's name is still free right before writing. Unit-tested; nothing run against a handheld.

- [ ] Handheld: put a 0-byte, newer `<game>.sav` in its `Saves/<TAG>`, sync: the phone's save still loads and Done
      shows "1 empty save on the handheld was not copied: this phone's save is kept."; a real newer save still folds.
- [ ] Sync with ROMs on against a handheld whose ROM listing fails: the saves move (progress reads n/9), then the ROM
      failure page shows. A handheld without ROM sync reads "The handheld can't sync ROMs."
- [ ] Several cable syncs to a handheld end on Done, never "The network was lost."
- [ ] Release note (the empty-save guard).

## Tile frame: one component (chore/ui-tile-frame): checks owed

Every selectable tile takes one frame ([nxTileFrame]): an 8 dp corner, a 1 dp hairline of the ink at 14% dropped when
selected, the ring outside (3 dp black, 2 dp accent), nothing filled. The App Drawer's and Kids Mode's accent fill is
now the ring; main-menu tiles, the drawer, Kids, the art picker and the key card round at 8 dp, not 14 or 12. Seen on a
phone emulator against main: Consoles Grid, Apps Grid, Home Grid's Continue tile, the drawer with Original and Minimal
icons. Unit-tested: the numbers and which mark a tile wears.

- [ ] A game → Artwork panel: the selected choice is ringed outside its picture, the picture does not resize as the
      selection moves, and the ring stays clear of the label under it; the In use box and a "Looking…" tile match.
- [ ] Apps → Artwork with the SteamGridDB key card, a pad on its buttons: the card's ring is whole on every side, on
      a phone and on the split stage (a wide screen).
- [ ] Two screens, a game running: the panel's Save states strip, the picked slot ringed whole (first and last slot
      too), an empty slot and one with a screenshot; a tap still picks.
- [ ] Kids Mode home with a pad: the selected tile ringed, its name in the accent; with more tiles than fit, the ring
      at the top and bottom rows against the scroll fade. Kids Mode's Apps tab the same.
- [ ] Collections in Grid: a collection with pictures has its hairline unlit and the ring selected.
- [ ] Add widget: a widget selected in an open app's card, ringed, its preview on the tile ground.
- [ ] Tablet: the dock's tool squares and the two stat chips, selected and not (8 dp corners).
- [ ] Carousel Home: a side stat card's dim layer follows the card's corners (no undimmed corner).
- [ ] The drawer with Minimal icons on the default accent: the selected app still reads at a glance (ring, name and
      glyph in the accent).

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
- [ ] Step quickly through several slang presets in game: the last one picked is the one shown, no toast for the
      ones passed over.
- [ ] Netplay as the joiner: the game syncs and starts as before.
- [ ] A game that fails to load still shows the core's reason (a Dreamcast game with no BIOS).

## N64 C-Up and C-Right in Button Mapping, issue #368 (fix/n64-c-buttons): checks and docs owed

C-Up and C-Right rows start on None (the right stick still gives all four C buttons); a locked "C buttons: Right
stick" row sits under them. Unit-tested; installed on the Nova, not yet checked there.

- [ ] Nova: an N64 game's Button Mapping (in-game menu and Emulator Settings) lists A, B, C-Up, C-Down, C-Left,
      C-Right, L, R, Z with C-Up and C-Right on None; bind C-Up to R2: R2 is C-Up in game (Mario 64 first-person
      look), also as a pulled analog trigger; bind C-Right to A: the A row shows None; Reset to default restores.
- [ ] A game's own mapping with C-Up bound saves and loads (Save for game, relaunch).
- [ ] Docs (nx-redux-docs): the N64 Button Mapping rows and the right-stick note; release note; reply on #368.

## One pill button, one press dip, shared tap modifiers (chore/ui-buttons-press): checks owed

The hand-built pill buttons draw one component (`NxPillButton`): the main one filled with the accent, the second
ringed. Touch-only pages' buttons ("Add folder", "Add widget") go from 36 to 40 dp and from the ink to the accent; a
Settings button row from 42 to about 41 dp; Kids Home's Parent button from 38 to 40 dp; a toast's buttons from 12 dp
corners to full pills. Buttons and button-like controls that showed Compose's grey press overlay, or nothing, now dip
to 97%; `NxList` and `NxRichList` rows lose the grey overlay. Nothing a tap does changed. Not run on a device.
On the Nova (2026-12-21, debug build): a dialog's buttons (Reset on the accent with the pad ring, Cancel outlined),
Settings' Rescan button and the folder picker's New folder button look right; the press dip and the touch-only
40 dp buttons were not seen (a still picture, and the Nova is always framed).

- [ ] Touch only (no pad, no skin): an empty Games tab ("Add folder"), the Widgets page with none ("Add widget"), a
      detail list's buttons: 40 dp pills, the main one on the accent with black text, the other ringed; the row under
      a detail list sits 4 dp lower than before and clips nothing. Try a second accent (Red): the fill follows it.
- [ ] A dialog's buttons, the Netplay panel's Host / Join / Wi-Fi settings / Cancel / OK, Artwork's key card buttons:
      as before, with the pad's ring on the focused one.
- [ ] Settings rows with a button (Reset, Sign in, a button row such as Retry): the word sits centred as before, lit on
      the accent when selected; a tap dips it, a long press still opens the help or focuses the row. A switch, a
      picker's "Value ›" and the info circle dip; a pressed switch keeps its round ends.
- [ ] In game: a toast with an action (the layout tip): Close and the action are full pills, the toast no taller. The
      Panel pill over a DS game and the panel's Game pill: same size and ring, dip on press, still act on the tap.
- [ ] Game panel: shortcut tiles dip (a touch-button tile still shades and holds), "All options ›" and the Shader
      value dip, Back on an achievement dips; list rows, slot cards, segments and steppers are as before.
- [ ] In-game adjust strip arrows, a dialog's checkbox row, the Layout panel's cells and its value arrows, the Top
      screen button (dual screen), the button editor's toolbar (a disabled Reset group takes the tap and does
      nothing): each dips, each still does what it did.
- [ ] Onboarding: the welcome button (52 dp, unchanged), the setup pages' buttons and the second screen's "This is the
      bottom screen" button. Kids Home: the Parent button is 2 dp taller, an app tile dips; the parent bar's button
      looks as before.
- [ ] Lists on a touch-only phone (a game list, Settings' modal lists, RetroAchievements' rich list): no grey band
      across a pressed row; a tap selects, a second opens, a long press still opens the menu.
- [ ] Panels and covers still keep taps: a tap inside a dialog, the Layout panel, the pinned apps sheet, a slide
      panel, the keyboard, the launch and loading covers reaches nothing under it; a page fading out takes no touch.
- [ ] With an accessibility service on (the Nova's): the Layout panel's cells and arrows and the editor's toolbar
      buttons are announced and act as before.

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
- [ ] Pause when unfocused on, split screen: start a game and focus the other window while it loads: no sound or
      motion until focus returns; hold MENU through that and one MENU tap still opens the menu afterwards.
- [ ] Wii / 3DS / Wii U game with motion, another window focused: `dumpsys sensorservice` shows no accelerometer or
      gyro connection from the game; they come back with focus.
- [ ] Two phones on a cable, DS game on the automatic route, quit as the wireless comes on: the cable is not left
      running.
- [ ] NES: Hold Turbo Button's list has no X / Y; TA / TB on App fires at the Turbo Period. A normal repeat cheat
      still works.
- [ ] Release note (NES TA / TB Turbo row).

## Game screen split into controllers (refactor/game-activity): checks owed

Code moved, nothing should act differently: cheats and patches, the dialogs, the in-game notices, RetroAchievements,
the Adjust buttons editor, Kids Mode, the 3DS layout sync and local wireless with Download Play left `GameActivity`
for classes of their own, called from the same places. Built and unit-tested only; nothing run on a device.
On the Nova (2026-12-21): thirteen consoles launch, draw and quit on the shrunk perf build (NES, FDS, GBA, PS1,
Dreamcast, DS, N64, GameCube, PS2, 3DS, Wii, PSP, Wii U); the in-game menu's tabs, a confirm dialog and a clean quit
work on a NES game.

- [ ] Launch sweep (`tools/device-tests/launch_sweep.sh`, perf build) over the nine consoles: each game starts, the
      in-game menu opens and closes, Save & Quit and a resume work.
- [ ] Cheats and patches: a game with a saved cheat starts with it on; toggle one in the menu and on the second-screen
      panel, Save Changes, relaunch; PS2 and GameCube / Wii Patches tab lists, toggles, survives Reset and a state load.
- [ ] A launch that cannot start (a missing BIOS): the dialog shows once; Back, A and B on a controller leave it. Wii U
      software keyboard: OK types, Cancel leaves the notice, its Type button brings the box back.
- [ ] Notices: a core message, a toast with the menu open (Android's) and closed (in game), the speed indicator
      (hidden under the menu), a rotation and a pad skin (the toasts top-centre); a Cable Link delay indicator.
- [ ] RetroAchievements: game loaded notice, an unlock (toast, chime, screenshot), the menu's and the panel's tab,
      mute, quit while a session is live.
- [ ] Adjust buttons: open from the menu, Back / B, Save, Cancel, a rotation closes it; keys do not reach the game.
- [ ] Kids Mode: Locked blocks a launch; the menu's Options hidden for a kid and back in Parent mode; the 10-minute
      warning shows over a game in front, and as a notification with the game behind.
- [ ] 3DS: SELECT + Left / Right layouts, Large screen in portrait, a rotation, a half-fold and back, a second
      screen's split and its restore, stylus mode's cursor.
- [ ] DS and 3DS local wireless on two devices: join, the menu's Continue / Disconnect / Quit and its cap, Local
      Wireless off and on from the menu, Home and back, another window's focus; PSP ad hoc; the DS cable route.
- [ ] Download Play, DS and 3DS: the client's one screen, the child starts on both screens, the host quits (the
      guest's game ends with "The host left"), a game that fails to start shows the client again.
- [ ] Netplay launch (Wi-Fi and USB) and Cable Link still start: their launch extras moved with `GameNetplay`.

## Menu performance: fades, Minimal, Backdrop rows, settings rows, pager (perf/menu): checks owed

Cost only, nothing should look or act differently: the scroll and edge fades build their gradient once per size; a
Minimal step recomposes only the names it changes; a Backdrop picture that loads moves the row without recomposing its
items; the pager's neighbour tabs, the settings rows, the Fetch by console preview, the Game Tracker sessions page and
single-game art actions do less per step. On the Nova (2026-12-21, perf build, `ui_bench.py` over the six game-list
layouts and tab switches, twice per build): no change in janky frames, frame times or memory outside noise; nothing
looked at by eye.

- [ ] Every list with a scroll fade (Settings, a game list, the in-game menu options) and the Home top / bottom fades
      look as before, over art too: no banding, no seam, the fade gone at each end of the list.
- [ ] Carousel row, vertical stack, a short-box Carousel and a long tab row: the edge fades look as before.
- [ ] Minimal (Home and a game list): step, hold, wrap, drag and a far jump; the solid name and its tag follow the
      selection with no name left outlined or solid in the wrong place; B from a list still flies its title back.
- [ ] Backdrop game list, landscape and the short-box row, with art not seen before: the boxes space by their real
      widths as they load, a tap lands on the box under the finger, the caption starts past the selected box.
- [ ] Home Carousel / Backdrop with the bottom row: moving to the bottom row and back greys and colours the row
      (Appearance → Unselected art: Row focus).
- [ ] Dock on a tablet: the Most played picture shows when Home comes into view from another tab.
- [ ] Main menu, swipe between tabs after opening and closing a context menu and after a search: both neighbours show
      their current rows.
- [ ] Settings and Game Settings touch rows: selection, a switch, segments beside and under the text look as before.
- [ ] Artwork with a fetch running and Fetch by console highlighted: the preview's counts follow the fetch.
- [ ] Change art with Wheel or Mix off: the tabs shown fill with previews as before.
- [ ] Measure before / after (perf build) what the benchmark does not cover: a held scroll in Settings, a first scroll
      through a Backdrop list of unseen art, a step on a long Settings page.

## Artwork fetch code split into files (refactor/scrape-engine): checks owed

The art fetch engine was one 2,100-line class; its disk layer, Optimize images, the Android apps' fetch and the top
screen's browse fetch are now in files of their own, and a ROM game's wants and status in a small class. Code moved
only: nothing should look or behave differently. Unit-tested only (the art services answer only on a device).
On the Nova (2026-12-21, debug build): a single-game fetch ends DONE; with Replace existing art it rewrites box, 2D
box, screenshot, wheel and mix under the home's `.media` and nothing in the extra ROM folder.

- [ ] Fetch artwork for one game (game menu → Artwork) that has none: box, screenshot and the extras switched on
      arrive, the row reads Done with the sources, the art shows in the list without a rescan.
- [ ] Fetch all on a console, Pause mid-run and Resume; and once with Wi-Fi off mid-run ("No connection", then Resume):
      no game is fetched twice, the counts add up, games already Done stay Done.
- [ ] Replace existing art on a console: files are replaced, a picked or hand-placed picture stays.
- [ ] Change art: the tabs fill, pick a picture (it shows at once and survives a fetch with Replace), Delete one.
- [ ] Optimize images: the plan's count, a run that converts some, a second run that finds none; a Mix is trimmed once.
- [ ] Top screen with art missing for the highlighted game: the browse fetch brings the kind the layout shows, once.
- [ ] An Android app (Android games console): fetch its art, pick one in Change art, Mix on builds its mix.
- [ ] A game in an extra ROM folder: its art lands in the home tree (its console's `.media`, or `Roms/.sources/<id>/`
      with no console folder), nothing is written in the extra folder.
- [ ] Reset artwork on a console: the app's files go, hand-placed ones stay, empty `.media` folders are removed.

## No touch shortcuts by default, skin strip band dropped when empty, issue #366 (feat/touch-shortcuts-off-by-default): checks and docs owed

Save state / Load state are no longer on the touch slots out of the box (a player who never set the shortcuts loses
them on update; one who did keeps theirs). A one-screen skin with no touch shortcut set drops the strip's band: the
screen runs down to the frame's opening, the picture centred in it; the frame and the pad stay put. Unit-tested only.

- [ ] Nova + Fold, portrait and landscape skin, shortcuts never set: no strip, the picture centred in the black opening,
      no jump from the menu's layout.
- [ ] Set a touch shortcut in game (in-game Shortcuts page): the strip comes back and the picture moves up; clear it:
      the band goes again. Same for a rewind shortcut with the Rewind row turned off.
- [ ] Netplay with a shortcut set: buttons hidden, the band kept (the screen does not move as the session starts).
- [ ] DS / 3DS / Wii U: the strip still there with SWAP alone.
- [ ] Fold one-screen board with the panel: its piece strip untouched (the panel's tiles still default to Save / Load).
- [ ] Docs (nx-redux-docs): Controls → Shortcuts and the skin pages (no Save / Load out of the box); release note
      ("Save / Load touch buttons are off by default: set them in Controls → Shortcuts").

## Menu small bugs and Players tab A-first (fix/menu-small-bugs): checks owed

Twenty-three small menu fixes; the in-game Players tab now changes a pad only after A. On the Nova (2026-12-21):
Players tab A-first, the folder picker's LEFT / RIGHT to the actions and its wrap, the Layout panel arrows after a
style change, and a tab swipe cancelled by the pad all passed.

- [ ] Folder picker on an upright phone (actions under the list): DOWN from the last row slides the pill out under it
      and lights the action, UP brings it back from below; a folder with two or three rows shows no empty pill; the
      wrap between the top row and the actions does not sweep through every row. Every other pill list still glides.
- [ ] Players tab: a tap on a row still steps at once; the value does not jump sideways when the arrows appear.
- [ ] Game Switcher: a second A (or a double tap) during a launch leaves the switcher under the game.
- [ ] Carousel Home: the reason line follows Home → Info → Play time off and on, and a return from a game.
- [ ] nx_333: a Carousel game with play time and genres: pills and time fit the row.
- [ ] Value chooser fades out in the in-game menu and on the Widgets page; a menu notice draws in MiSans; a held DOWN
      on a long Details synopsis moves a full step a repeat.
- [ ] Dual screen with a controller: Panel / Game corner pills act only when the finger lifts on them.
- [ ] Kids PIN: after five wrong tries the first "Try again in N s" shows the full wait.
- [ ] Docs (nx-redux-docs): the Players tab steps (A, then LEFT / RIGHT); release note.

## Build, CI and tooling fixes (chore/build-ci): checks owed

`checkCores` reads the core list from `cores/Makefile`; libretrodroid's native code builds for arm64 only; PR checks
also run the nexlocal tests, the native host tests and the tools' unit tests; core patches re-apply on a reset tree
after a pin bump or a patch edit; the device scripts use the Dev app's home folder and take serials from options or
the environment. Unit-tested and tried in a scratch folder and a Linux container; no core built, no device used.

- [ ] The first PR run: the `Host tests` step passes on the x86_64 runner (clang with AddressSanitizer, the gpSP fetch
      of `test-gwl`, `:nexlocal:test` about 20 s); if `LocalOnlineTest` ever fails there on timing, leave that class out.
- [ ] `test_ndl` is left out of the PR checks: its `rejoin_after_leave_now_host_and_join` case fails on Linux (the
      room port is still bound, errno 98, when the host rejoins at once). Check on a phone whether a DS room host that
      leaves and comes back reopens its room; then fix and add `test_ndl` back.
- [ ] Cores: `gmake -C cores gambatte` on the existing checkouts re-applies the patches once and builds; a second run
      does nothing; editing a patch re-applies it with no `distclean`; a pin bump on a core whose patch adds files
      (mGBA or gpSP) goes through.
- [ ] A clean `assembleGithubDebug` and `assembleGithubPerf`: the APK holds `lib/arm64-v8a/liblibretrodroid.so`, a
      game starts; the clean native build time against `main` (four ABIs before, one now).
- [ ] Device scripts with `NX_PHONE_SERIAL`, `NX_BRICK_SERIAL` (and `NX_HOME` when the home is on a card):
      `sync_test.py` and `state_grid.py` (phone and Brick), `pacing.py --state ... --work` and `slang_shaders.py`
      (the state loads, the auto state is back after the run), `wiiu_local_online.sh` with `HOST`, `HOST_GAME`,
      `JOINER`, the two `extra-art-*` checks with their arguments.
- [ ] `CLAUDE.md` (not tracked, so not in the branch): the netplay test line becomes
      `make -C libretrodroid/src/test/native/netplay test`, the CI list gains `:nexlocal:test` and the host tests, and
      "After editing a patch, `gmake distclean-<core>`" goes (the next `gmake <core>` re-applies).

## Menu overlays fade in, touch buttons press (feat/modal-enter): checks owed

Dialogs, the Layout panel and the Pinned apps sheet fade in; the Layout panel's height eases; dialog buttons, top
icons and button hints shrink under the finger. Each part tried by hand on the Nova (2026-12-18), before two review
fixes: the Layout panel's ground now takes the travelling height, and the press reads its taps without redrawing the row.

- [x] Nova: Layout panel, Carousel → List → Minimal → Grid: the grey panel's bottom edge glides both ways with its
      corners round; a tap just under the shrinking panel does not close it early. (checked 2026-12-18)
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

- [ ] Cold start of the app, twice, and once from a phone home-screen game shortcut: the menu comes up, no crash at
      start (the collectors now start last), Continue and the stats strip fill, the top screen follows the highlight.
- [ ] Layout panel on Home, Consoles and a game list: open by the icon, d-pad through Layout, Orientation, Art and
      Backdrop, A picks, B closes; SELECT + Left / Right steps the layout with its notice, and does nothing under a
      dialog, a prompt or the Details panel.
- [ ] START on the main menu: the prompt opens on the last search, A searches, B on the results lands on the tab and
      row it was typed on. START in a game list: searches that list, a second query searches it again, B returns to
      the game highlighted in the results.
- [ ] Pad moves: a Grid by tiles and past its ends to the next tab, a Carousel row and a vertical stack, LEFT / RIGHT
      paging a List, L1 / R1 and L2 / R2 by letter, a held key stopping at the ends.
- [ ] Settings with a pad: UP / DOWN past the group labels, LEFT / RIGHT on a value, X for a row's info and for None on
      a Shortcuts bind row, Player name's prompt, Reset's confirm, removing an extra ROM folder's confirm.
- [ ] Update available popup over the main menu (A Update, B Not now, not answered by a press already on its way);
      About's update row: Check, Update to with its confirm, the percent while it downloads, Ready to install.
- [ ] First-launch tips on a fresh install: the main menu's, then a game list's, Got it and Don't show again. An empty
      DS or 3DS console asks "Keep Download Play?" once; Hide leaves the list and removes the console.
- [ ] A dialog over the menu (Android games question, a tip, the update popup, a Problem): A and B answer it, Back
      dismisses it, nothing under it reacts; with two screens, a tap on the top screen's shelf starts nothing.
- [ ] First setup on a fresh install with All files access: Permissions, the home pick's storage rows (a storage takes
      its NXRedux folder; the last row opens the picker), B back through the steps; and without the access, the media
      home taken with its note on the next page.
- [ ] Artwork: Fetch art and Change art on a ROM game, on an Android game and on a game in an extra ROM folder; Fetch
      by console's counts; the adb art hooks (`tools/device-tests`, the art ones) still answer.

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
- [ ] DS and Wii touch / pointer games: taps land where pressed, lifting ends the touch.
- [ ] Netplay: host a lockstep match and a GBA link and join: connects as before; host and cancel leaves at once.
- [ ] Handheld (nx-redux): whether the rewind budget and the netplay listener change need porting.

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
- [ ] Settings row help note (X on a long description): Scroll hint and steps as before.
- [ ] In-game menu, a long message page (an option's full description on a skin's small screen): the hint bar leads
      with the d-pad Scroll hint, gone when the text fits; UP / DOWN step it; a tap on the hint steps down, then back to
      the top; a second message opens at its top. Touch only (no pad): no hint bar change.
- [ ] Game list, X Details on a game with a long synopsis: UP / DOWN step 72 dp (was 60), a held key runs smoothly.
- [ ] Apps, RetroAchievements, Profile with enough unlocks to overflow (short screen): Scroll leads B Back, UP / DOWN
      scroll, B goes back; on a split window the Profile pane beside the page is unchanged (no pad scroll, by design).
- [ ] An achievement with a long description on a short screen, three places: Apps, RetroAchievements, a game, an
      achievement (Scroll hint + UP / DOWN); a game list's Details panel, Achievements tab, A on one (UP / DOWN scroll,
      B back to the same row; the panel has no hint bar); in game, Menu, Achievements tab, A on one (Scroll before L1
      Tab, UP / DOWN scroll, X still mutes, B back to its row). Each newly opened one starts at its top.
- [ ] Netplay panel on a short screen: Join a host running another game (Join anyway text) and a failure (error text):
      UP / DOWN scroll the text; while it overflows with a pad, Scroll shows beside Join / Back and beside OK; OK alone
      looks as before when the text fits.
- [ ] App Drawer and Android games with more apps than fit: the grid fades 20 dp at the edge with more beyond, none at
      the first and last rows; moving with the pad, the selected row stops clear of the fade; a wrap still jumps.
- [ ] Game Tracker, MENU on a game, Merge into with more than 8 other games: the list fades at its cut edge and the
      highlight stays clear of it; a list of 8 or fewer looks as before.

## In-game menu model split into parts (refactor/in-game-menu-model): checks owed

Code moved, nothing should act differently: the menu's types, the session's flags with the root page, the app
settings and shader pages, the core's options, Shortcuts / Turbo / Button Mapping and the game panel left
`InGameMenuModel` for files of their own; the model keeps the page stack, the keys and the functions the game screen
calls. Two repeats went with it: one helper rebuilds the open pages, and one place tells the option rows' kinds apart
for LEFT / RIGHT and for a tap. Built and unit-tested only; nothing run on a device.
On the Nova (2026-12-21, debug build, a NES game, pad): Screen Sharpness changes only after A and steps in the live
adjust strip, Fast Forward Audio flips on A, the Controls page lists its rows, B backs out page by page and the game
resumes.

- [ ] Root page: Continue, Save / Load (LEFT / RIGHT step the slot at once, the card follows), Reset (asks; Cancel and
      B come back), Options (the preview beside it, RIGHT and A open it), Quit (A saves and quits, X quits without, a
      tap asks); MENU and B close. A multi-disc game: LEFT / RIGHT on Disc swap at once, A shows its text.
- [ ] Tabs: L1 / R1 and the tab row step Menu, Achievements, Cheats, Patches, Players; UP from Continue reaches the tab
      row; B comes back to the Menu tab's words. Cheats and patches toggle with A and a tap; a patch that waits for a
      reset shows Reset game and it asks.
- [ ] Achievements tab: A opens one, UP / DOWN scroll it, X mutes, B back on its row, Y Locked only keeps the row.
- [ ] Players tab, two pads: LEFT / RIGHT do nothing until A; then they step the pad, A or B stop, UP / DOWN hold.
- [ ] An options page with each kind of row, on Display and Controls: a switch (A flips), segments (A, then LEFT /
      RIGHT, A or B stop; a tap sets at once), a picker (A opens, UP / DOWN, A picks), a visual row (A opens the strip,
      LEFT / RIGHT change the picture, UP / DOWN go to the next visual row, B back), a dimmed row (nothing), X on a
      long description. B goes back one level each time, LEFT too where the menu is split.
- [ ] Shaders: the Shader row opens the picker, a folder opens its level, a preset is used and its strip steps through
      that level; Shader Parameters rows adjust; Reset Parameters says so. With no shader, no Parameters row.
- [ ] Emulator: the page opens after a moment, a category opens, a value changes (A first), an option that hides
      others keeps the highlight on its row.
- [ ] Shortcuts and Turbo: A waits for a press and binds it (SELECT / START and the console's hotkeys refused with
      the reason), X sets None, Y goes back to the default, a touch button row steps after A; a turbo value steps
      after A and Y gives it back. With no controller the bind rows are gone and the intro text shows.
- [ ] Button Mapping: A waits for a key, a key the console keeps is refused, Back cancels, Reset to default.
- [ ] Save Changes: Save for console, Save for game and Restore defaults each come back to Options; after Restore
      defaults the Shortcuts, Turbo and Button Mapping pages show the defaults.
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
- [ ] Docs (nx-redux-docs): every "Tools" in the pages, the screenshots and Layouts pictures that show TOOLS or All
      Apps, the landing page; release note.
- [ ] Code comments that still say "Tools tab": swept only where they held a "Tools → …" path.

## One settings list, modal frame, edge fade and segmented control (chore/ui-settings-list): checks owed

The in-game options draw through Settings' list, the value picker stands in NxModal's frame, the stack, Carousel and
tab row fades are one dithered mask, Netplay's tabs are NxSegments, and the drawers share their scaffolding. Built and
unit-tested only; nothing run on a device.
On the Nova (2026-12-21, debug build, pad): the in-game Display, Gameplay, Controls and Emulator pages draw through
the Settings list (a segment steps only after A, a switch flips on A); the Netplay sheet's Connection tabs are full
pills; the Layout panel opens as before.

- [ ] In game, Menu, Options and each page under it (Display, Controls, Shortcuts, Turbo, Button Mapping, Shaders and
      its Parameters, a core category): descriptions are 13 sp on a 17 line, as Settings', and
      still two lines at most; a switch, a segmented row, a "Value ›" picker row, a value-only row and a `›` submenu
      look as before; Reset Parameters and the Save Changes rows are still words on the accent pill.
- [ ] Same pages by touch: a tap on a switch row flips it, on a picker row opens the picker, on a segmented row only
      selects it, on a visual row (Scaling, a shader parameter) enters adjust, on a submenu opens it. New: a long press
      on a row whose description is cut off or has a longer text opens its help note; on any other row it acts as the tap.
- [ ] Same pages with a pad: A, LEFT / RIGHT after A, the `<` `>` arrows round the control and the secondary plate while
      editing; the selection stays clear of the fades down a long page (a core's options) and back up.
- [ ] Shortcuts with no controller connected: the intro text sits above the rows, at the descriptions' size, and
      does not scroll with them. A dimmed segmented row (a locked Button Mapping key) shows its value as text on the right.
- [ ] Shaders: the Shader row is a "preset ›" picker row and opens the shader picker; a preset in the picker has no `›`,
      a folder has one. 3D Resolution reads "… · 2x now" while a game runs above its setting.
- [ ] The in-game menu on a short screen (under a pad skin) and in landscape: the first row sits level with the tab
      words (or right under the tabs) as before, no extra gap above it.
- [ ] Value picker in Settings, in game and on Widgets (Edit, tap a widget's menu): opens rising with the scrim,
      closes with the fade; same panel, card and row sizes as before; a tap outside closes it; a long list scrolls.
- [ ] A dialog, a text prompt over the NX keyboard and over Android's keyboard, in landscape on a short screen: the
      panel sits where it did (above the keys, tight under 200 dp), buttons under the card.
- [ ] Layout panel (the Layout icon): opens a touch slower (180 ms, as every modal) from under the icon.
- [ ] Carousel and Backdrop stood on end (Vertical) over dark covers: the top and bottom fades show no banding; on the
      first item there is no top fade, on the last no bottom fade; a caption or count near the body's edge is whole there.
- [ ] A horizontal Carousel and a Backdrop row's sides, and a left-anchored Carousel with games past either edge: the
      side fades start inside the screen's margin as before, no banding over art; with few games (none past an edge)
      the left-anchored row draws as before.
- [ ] Main menu tab row with more consoles than fit: the words fade at the cut side only; a row that fits looks as before.
- [ ] A long Settings page and a dialog's long text: the 20 dp scroll fades are unchanged.
- [ ] Netplay panel, Connection (Wi-Fi / USB / Cable Link) and Emulator tabs: the track and the picked plate are now
      full pills and the plate glides to a new pick; equal-width segments, the pad's ring a pill round the track,
      LEFT / RIGHT with a pad and a tap still pick.
- [ ] Each drawer closing with its content still drawn while it slides out: a game's context menu, Details
      (RetroAchievements), Change art, Game Settings, Netplay. L1 / R1 glyphs at the end of the context menu's, Details'
      and Change art's tab rows; Change art's "Looking for pictures…" and Details' "This game has no achievements." lines.
- [ ] Context menu rows and Netplay's Select host list: the same word list as before (34 dp rows, the selected word in
      the accent).
- [ ] An empty page (no ROM folder) and an empty box (Change art with nothing found), touch-only and with a pad: the
      buttons or hint pills under the text as before.
- [ ] App Drawer: a shown app's tick badge (the tick is the dialog checkbox's, a hair wider); a dialog's "Don't show this
      again" tick unchanged.

## Netplay sheet and Wii U local online fixes (fix/netplay-lifecycle): checks owed

The Join list drops a host that stopped and follows one that changed game; a Kids Mode lock closes the Netplay sheet;
the USB cable stops when the game after a handshake does not launch; the Wii U local server survives a cut-off or IPv6
packet, logs out a client that reconnects from the same port, frees its ports on a failed bind and compares sequence
ids across their wrap. Unit-tested (nexlocal over real sockets); nothing run between two devices.

- [ ] Two phones, Mario Kart 8 local online: a normal session; force-close on one phone and rejoin within a minute;
      the idle stop fires after both quit.
- [ ] Wi-Fi Join list: a host that stops leaves within about 5 s; a host that changes game shows the new one; the
      highlight stays on its host when a row above leaves; no flicker on weak Wi-Fi.
- [ ] Kids Mode: a play window ending under the Netplay sheet closes it.
- [ ] USB cable: an ordinary host and join keeps the cable up in the game; B pressed as the link connects, then a
      relink.

## One pill list core, one keep-in-view, two pills that glide (chore/ui-pill-list-core): checks owed

`NxList` and List Home's list share one core (the glide, the pill, each row's selected and lit state, the tap, the
label), and the four effects that keep a selection in view are one. Nothing of those should look or behave differently.
Meant to be seen: the value picker's pill and the widget picker's app-row pill now glide between rows (150 ms) where
they jumped. On the Nova: the benchmark below, and the Games tab in List by eye (pill, steps, a wrap).

- [x] Nova, perf build: `tools/device-tests/ui_bench.py` over the six game-list layouts against main: no more janky
      frames, no slower frame times on a held step.
- [ ] List Home by eye against `reference-screens/`: the 36 dp pitch, the pill's size and start, the tag right after
      the name, the top and bottom fades; a held step, a wrap (last to first and back), R1 / L1 pages, a tap on another
      row and on the lit one, a long press; focus on the strip above (no pill, no lit row) and back.
- [ ] A long game list, a tool list, the folder picker (grey pill, a selection on the buttons under the rows), a
      context menu and the in-game menu (word lists, no pill), the art panel's list, the play-time list: the pill, a
      held step, a wrap, a far jump, a fling coming to rest on a row, a long selected name scrolling, the muted
      secondary text, tags and chevrons.
- [ ] Keep in view: an options page (Emulator Settings in a game list's Options) rests on whole rows a row clear of the
      fade; Settings value pages and Game Settings keep the selection clear of both fades and show a footer picture;
      the game panel's list; the achievements list; a page opened deep in a list starts on its row with no travel.
- [ ] The app drawer and the Android games picker: a step scrolls just far enough, animated; a wrap goes at once; the
      first and last rows stop at the list's ends, the others clear of the fade.
- [ ] The value picker (Settings, Game Settings, the in-game menu, the Widgets page's menu): the pill glides one row
      per step and enters from one row off on a wrap or a jump past the seven rows; the words on it are dark only
      while it covers them; the dot of the value set; a long list keeps the cursor a row clear of the fade; touch
      scroll and tap as before.
- [ ] Add widget: the pill glides between app rows and stretches to each name; opening an app keeps it on its row; down
      into the card it is gone and a widget is ringed, back up it is on the row at once; a tap on a row past the open
      card: the pill never shows over or beside the card; a wrap; the list scrolling under it.
- [ ] Re-record the baseline profile (the list code moved between classes, so its old entries no longer match).

## Dead code removed (chore/dead-code): checks owed

Code no caller reached is gone: unused tile, list, tab-row and detail-page options in the menu, the built-in shader's
multi-pass framebuffers, the game view's own pad handlers, unused load paths and test-only members. Nothing should look
or behave differently. On the Nova (2026-12-21, shrunk perf build, before the last merges of main): nine consoles
(NES, FDS, GBA, PS1, Dreamcast, DS, N64, GameCube, PS2) launch, draw and quit with no log fault.

- [ ] Nova: the menu by eye: Home and a game list in Carousel (cards grey and colour as before, a
      game with no picture shows its name), the folder picker's bottom buttons, the tab row, the in-game menu's
      Shortcuts tiles.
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

- [ ] A game with the skin, upright and sideways, against a build of `main`: the board, the screen's rounded corners,
      every button, the words on the caps and the labels, pixel for pixel; each button held (its shade); the stick
      pushed each way (the knob follows, over L3 / R3 on a tablet sideways), let go (back at rest).
- [ ] A DS game on a fold's cover or a tablet upright: the two screens' holes and the black beside the touch screen; on
      a phone the one hole. A flat fold board: no seam where the hinge row was.
- [ ] Pad skin Off: the bare buttons over the game, their knobs, the touch shortcut pills.
- [ ] The in-game menu open in a skin, the strip's shortcuts set and unset, the stick / d-pad swap, a rotation and a
      fold: each redraws at once (nothing stale from the layout before).
- [ ] The main menu's pad against `main`: the same but for the icons on the caps (1 px at most); each button held.
- [ ] Adjust buttons (in a game and from Settings) on a console with sticks: the knobs centred in their rings, on top;
      the skin as the game draws it.

## Game shortcuts on the phone's home screen, issue #360 (feat/home-screen-shortcuts): checks and docs owed

Unit-tested only (menu rules, shortcut launch, recents, missing games); not run on a device yet.

- [ ] Nova: Add home screen icon shows the launcher's dialog and the icon carries the box art (the app icon without
      art); a tap with the app closed starts the game; with the menu open, the same; quitting lands on the phone's
      home screen; a tap while a game runs brings that game back.
- [ ] Nova: a ROM moved away, rescan: the shortcut greys out ("Game not found") where the launcher supports it; a tap
      on one still enabled shows the menu's Could not find message and stays in the menu.
- [ ] Long-press the app icon: the last games played (up to 4), each starting its game; none while Kids Mode is on, and
      the menu item is gone then.
- [ ] NX Redux as the home app: the item is hidden. A launcher without pinning (some OEM ones): the item is hidden.
- [ ] Fold: both screens; a crash or hang notice after a shortcut's game keeps the menu up.
- [ ] Launch cover (Fold, Nova): black with the game's wheel (its name without one) from the tap until the game, cold
      and with the menu open in the background; no menu frame on the way in or on quitting home; a refused launch
      (ROM gone, Kids Mode locked) lifts it to show the message. Nova with the menu on the second display: only this
      window is covered, the menu there may show a moment (decide whether it needs its own cover).
- [ ] Docs (nx-redux-docs): the context menu's new item and the app icon's recent games; release note.

## Hidden Home tab keeps nothing (chore/hidden-home-no-shelf): checks owed

With Layouts → Home → Visible on Hide, the menu reads and builds nothing for Home (recents, save state frames, shelves,
the month's stats) and lets go of what it had; shown again, Home builds as on a launch. Home still builds when it is the
only tab left. On the Nova (2026-12-21, debug build): Visible off leaves only the Visible row and the tab row loses
Home, Games and Apps work; Visible on brings the shelf rows back and Home shows Continue, the month's stats and Most
played in full.

- [ ] Nova, perf build, Home hidden: return from a game and bring the app to the foreground; compare the time to the
      menu's rows and the main-thread work against Home shown (no play-time window query, no save state frame reads).
- [ ] Home hidden: Recently Played, the switcher, a game's play time and Game Tracker are as before. Shown again: no
      flash of "Pick a game" on the way back.
- [ ] Home hidden, then every other tab hidden (and Kids Mode hiding Tools with no games): Home shows, fully built.
- [ ] Two screens (Fold, Nova) and the tablet dock with Home hidden then shown: the top screen and the dock's Most
      played follow as before.

## Touch Controls: Hide (feat/hide-touch-controls): checks owed

Emulator Settings / Game Settings / in-game Options → Controls → Touch Controls (Show / Hide, per console, per game).
Hide lays the game out as with a controller connected; Back opens the menu. Tried by hand on the Fold (2026-12-18):
works; the boxes below are not ticked one by one.

- [ ] DS and 3DS, portrait and landscape, Pad skin On and Off: Hide leaves no buttons, the screens get bigger, a touch
  anywhere on the bottom screen reaches the game, Back opens the menu, Show brings the pad back at once.
- [ ] A one-screen console: the picture fills, the corner touch shortcuts still work.
- [ ] A game's own value beats the console's.
- [ ] Controller connected: no change either way; a clip-on controller in portrait keeps its room below the game.
- [ ] Hide set, a controller attached, then the controller goes: no pad comes back, the toast shows once.
- [ ] Pad skin On on an ordinary phone (nx_phone): open the menu, switch Hide and Show: the menu fills the window
  without the pad and sits back in the skin's glass with it, no reopening needed.
- [ ] DS / 3DS stylus mode on, then Hide: a tap is still a direct touch.
- [ ] Hide set in Game Settings before launch: the pad never flashes at start, the toast shows once (not on rotation,
  not on leaving the menu).
- [ ] Dual-screen handheld and the Fold half-folded: the second screen's picture follows Hide and Show.
- [ ] Docs and a release note.
## Widgets page (feat/widgets-page): checks and docs owed

Run on the nx_333 and nx_phone emulators (API 35) and installed on the Nova: add, the allow prompt, cancel, setup OK and
cancel, sizes, the loop, rotation. Not yet checked:

- [ ] Fold (cover, inner, both ways round) and a tablet (Tab S10 FE): 60 dp cells, the width decides the columns, the
      grid centred; a widget wider than the grid is drawn at the grid's width and is its stored width again on the wider
      screen; a rotation keeps the widgets and Edit's step.
- [ ] Masonry: a narrow widget tucks in beside a taller one; the pad reaches every widget across a hole.
- [ ] Touch-only device: nothing selected on opening; the first tap selects, the next goes to the widget (its buttons,
      its own scrolling); a tap off the widgets selects none. With a pad: the ring starts on the first widget.
- [ ] Touch Edit: a long press selects (the widget's own long-click takes nothing); the body drags to reorder, the page
      scrolling near its top and bottom; left, right and bottom handles snap to cells, a left drag keeping the right
      edge; ✕ removes; the floating + adds; a tap off ends the step. Known limit: a bottom-handle drag does not scroll
      the page (the last widget on a short screen: use the pad's Size).
- [ ] Pad Edit: Y enters, A opens Move / Size / Remove, X adds, B steps out; system Back the same.
- [ ] Lock: long press and Y do nothing; a locked page with widgets has no hints row and no empty band; an empty locked
      page still adds its first widget.
- [ ] Button hints hidden (Layouts): no band under the widgets, the + sits at the bottom edge.
- [ ] A pad skin on: the page between the skin's boxes, the pad's moves, Y's Edit.
- [ ] Nova with the menu on the second display: no Widgets page in the loop (L1 from Home goes to the last tab); back on
      one screen, it returns; Add widget open at that moment closes.
- [ ] Kids Mode: no page in a play window; Add widget left open in Parent mode closes.
- [ ] Cancel at Android's allow prompt (Deny, Back) and at a setup screen: exported, and one only the system may start
      (the host's route, on Android 14/15 and 16); an optional setup is skipped (Android 12+). Nothing added, the page as
      it was, no stray ids (dumpsys appwidget, host 0x4E58).
- [ ] A widget's app uninstalled: it leaves the page on the next open, nothing else lost; ids the list does not hold are
      freed on opening.
- [ ] A list widget (a calendar, an inbox): its own scrolling against the page's. A sideways swipe that starts on a
      widget, selected or not: the tabs change, the widget takes no click.
- [ ] The pager: live widgets while the page slides in from Home and from the last page; the neighbour's top row and
      hints travel with it to and from the Widgets page and stay still between other tabs; Widgets and Home alone
      (every other tab hidden), the top row there; Settings and back from the Widgets page: a clock still ticks.
- [ ] Listening: stops in a game and in the background, returns; Visible → Hide stops it.
- [ ] Add widget: a row per app (icon, name, count); a row opens in place, previews at their own proportions (five rows
      at most); an app with widgets but no launcher entry (its name and icon); the pad's moves in an open panel against
      where the tiles are drawn; the selected tile kept clear of the fades.
- [ ] A responsive widget (Android 12+) told one size: its layout.
- [ ] Reset to defaults in Layouts: the page off and unlocked, the widgets back when it is turned on. Auto Backup onto
      another phone: the setting kept, the page empty.
- [ ] Later: MENU / START on the page (hidden tabs, search); one widget host for the process; a size list for responsive
      widgets; previewLayout previews; a bottom-handle drag that scrolls; stored widgets stay bound while the page is
      hidden (their apps still get update broadcasts).
- [ ] Docs: nx-redux-docs page for the Widgets page: Layouts → Widgets (Visible, Lock), where it sits (left of Home, right
      past the last page), selecting and using a widget, Edit by pad and by touch, Add widget, its limits (not in Kids
      Mode, not with the menu on the second display, per phone and not in Auto Backup), with screenshots.
- [ ] Release note at release time: the Widgets page, off by default (Layouts → Widgets).

## Held L2 / R2 letter jump (feat/held-letter-jump): checks and docs owed

Checked on the Nova: a held L2 / R2 keeps jumping by letter.

- [ ] Fold and a Bluetooth pad: a held L2 / R2 repeats (a pad whose triggers are axes only may send one press).
- [ ] Speed: one letter every 90 ms after 400 ms, the directions' timing; slow it down if it overshoots on long lists.
- [ ] Docs (nx-redux-docs): the letter jump keeps going while L2 / R2 (a console list's L1 / R1 too) is held; release note.

## Startup crash on a huge live-game file, issue #362 (fix/live-record-size-cap): checks owed

Unit-tested only (a 70 MB file is deleted unread). No emulator could run in the cloud session (no KVM, arm64-only APK).

- [ ] Arm64 emulator matching the AYANEO Pocket Air Mini (Android 11, 2 GB, 256 MB heap growth limit, 1280x960), on the
      Mac: `tools/device-checks/live-record-oom-check.sh setup`, then `check` with the v0.9.0 APK (expect CRASH) and
      with this branch's githubPerf APK (expect PASS: starts, the 70 MB file is gone).
- [ ] Ask the reporter on #362 to try v0.9.1; release note.
- [ ] Capped reads of small files and of text in ROM folders (fix/capped-small-reads): unit-tested only. On a device:
      one start, one game launch and quit, a collection and a resume still read.

## Home on a storage, Bring your saves on Skip (feat/home-location-choice): release note owed

Checked on the Nova (internal + SD card): the page lists both storages and Pick another folder, the card shows "SD card",
each makes or reuses NXReduxDev there; Bring your saves opens on Skip. Checked on the Fold (no card): setup takes
Internal storage/NXReduxDev without the page, the note says so, B shows the page. Docs: nx-redux-docs #126.

- [ ] Release note at release time: setup makes the NXRedux folder itself; Bring your saves opens on Skip.

## Listed in Android's Default home app (fix/home-app-listed): checks owed

- [ ] Fold (One UI): after a plain install NX Redux is in Settings -> Apps -> Default apps -> Home app, no "which home?"
      prompt; picked there, Home opens it; Use as home screen Off hands home back and the app is still listed after
      it is opened again.
- [ ] Docs: the launcher page can say Android's own Default home app setting works too (Android 10+); release note.

## Menu smoothness and memory (perf/menu-smoothness-memory): checks owed

Measured on the Nova only (`tools/device-tests/ui_bench.py`, perf build).

- [ ] Fold or a phone with a pad skin: launcher memory with a game in front, before and after (the skin boards never
      drawn are released while the menu is hidden; unit-tested, not measured on a device).
- [ ] Fold, folded and open: after a game quits, a rotation or a fold still finds its board at once.
- [ ] Fold + tablet: a greyed Grid tile (Home Grid, a games Grid) looks as before at rest and while it fades.
- [ ] Any pill list (Games List, an options menu, the in-game menu): the pill's ease-out reads right on a 120 Hz screen.
- [ ] `tools/device-tests/mem_bench.py`: one launch and Quit run after the Quit step changed to one Up from Continue.
- [ ] Later: tab switches still cost one long frame each (about 50 to 65 ms on the Nova); vertical Carousel held steps
      run just over the frame budget. Neither has a single cause (profiles in the PR).

## Skin held upright: Layout icon alone (fix/skin-upright-top-icons): checks owed

Checked on the nx_foldcover emulator: upright with the pad skin, the top row keeps the Layout icon alone and the tab words
fit; sideways with the skin and both ways without it, unchanged.

- [ ] The Fold cover upright with the pad skin, five tabs (Collections on): every tab word whole.
- [ ] A tablet upright with the two-screen skin (Tab S10 FE, the unfolded Fold): the Layout icon alone now, as without
      the skin; Recent and Search through SELECT and START.

## Top row toggles, lower rows with a pad, layout shortcut sides (fix/top-row-layout-toggles): checks owed

Installed on the Nova, the Fold and nx_333 (debug controller flag) while it was built; the final build is not yet checked
on a device. Docs: nx-redux-docs #125.

- [ ] Nova: SELECT + Left / Right with the Layout icon hidden; Home and game lists step through vertical left and right.
- [ ] Nova: the Games Grid with every top row item hidden starts at the top; a console list keeps its name with Tab name hidden.
- [ ] Nova and the Fold with a pad or the skin: 35 dp rows, tab words and hints not clipped, pinned tools' ring inside the row.
- [ ] Nova on two screens: the shortcut skips the vertical steps and the stored side comes back on one screen.
- [ ] Docs screenshots taken with a pad show the old 44 dp rows (not recaptured on purpose).

## Turbo follow-up: release fix, Shortcuts under Controls, TA / TB Turbo (fix/turbo-release-and-hold): checks owed

Checked on the Nova with a key trace: Hold Turbo with B held, both orders; GBA on gpSP with TA / TB Turbo at Emulator
and at App. Checked on the nx_nova emulator with a key trace: the skins' turbo caps on gpSP, mGBA and Gambatte at
Emulator (X / Y / L2 / R2 reach the core as themselves) and at App (A / B turbo; L / R turbo on mGBA only), and a touch
Hold Turbo button. Docs: nx-redux-docs #123.

- [ ] A touch Hold Turbo held while the touch buttons change (needs two fingers: a real phone).
- [ ] A GB/GBA link session that ends while X is held at App: the release lets X go.
- [ ] Mobile release note at the next release: TA / TB Turbo, Hold Turbo Button, Shortcuts under Controls in game.
- [ ] The in-game Turbo page's touch hint names Y by the pad's cap (TB DEFAULT on Game Boy).
- [ ] Next branch: a Shortcuts page in Emulator Settings.

## PPSSPP 2.0.1 (chore/ppsspp-2.0.1): matching changes owed

Checked on the Nova against a v2.0 build from the same states, on Vulkan and on OpenGL: Tekken 6, GTA Vice City
Stories and Patapon 2 auto states from older pins load and play on, a v2.0.1 state saves and resumes, the same CPU
load and the same frame rates as v2.0 (GTA Vice City Stories holds 60 fps on OpenGL and dips to the high 40s on
Vulkan, on both pins). Three cheats turned on are all kept in the core's cheat file (0011); Max Scale 3x to 1x
during play redraws at once, 1440x810 to 480x270 (0013). Audio sounds fine by ear. Nova + Fold, Tekken 6: the battle
lobby meets over the Wi-Fi (`psp_cable.py` `nocable`) and over the cable, and after a pull both meet over the Wi-Fi.
The source mirror is pushed.

- [ ] Brick: nx-handheld #384 (the same pin on tg5040 and tg5050; checked on the Brick), to merge.
- [ ] PSP cable, the rest of `psp_cable.py` with both phones on adb: the lobby meeting again on the cable after a
      replug (the cable came back up, but Android's USB attach put the main menu over the game), `idle`, `late`.
- [ ] `psp_cable.py` reads the link's log lines: Debug log must be on in the app on both phones, else every step
      reads "no answer". It should say so, or turn it on.
- [ ] Mobile release note at the next release: PPSSPP 2.0.1 (phone slowdowns of 2.0 fixed, older cheats and
      RetroAchievements work again, shader caches kept, game fixes).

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
- [ ] nx-redux-docs: setup screenshots not retaken (old step counters): first-run-artwork (don't publish an account
      name), first-run-permissions, first-run-found-games, first-run-android-games (a fresh install).
- [ ] Mobile release note at the next release: Text size gone (Android's font size instead), setup one step shorter,
      framed screens' 5 dp margins, Settings root near the top on short screens, Layouts pages with their path.

## App drawer: hide apps, Show hidden, icon style (feat/drawer-hide-apps): checks owed

- [ ] Regular weight on the Nova: Settings section words, in-game menu option words, the keyboard, the game info
      panel's description, dialog descriptions.

## Notifications on the panel colour (feat/notification-panel): checks owed

Checked on the Nova: the layout tip on the panel ground with the larger padding, Close in the teal accent.

- [ ] Fold (cover and inner) and nx_333: the toasts and the pill top-centre over the pad, and in the corners with a
      controller; a long toast wraps inside the width cap with the new padding.
- [ ] The menu pages' notice line (e.g. "Library rescanned") on the panel ground.
- [ ] Docs screenshots showing an in-game toast or the layout tip, if any: retake on the Fold.

## Arcade logo (feat/arcade-logo): checks owed

Checked on the Nova: Consoles Carousel, Arcade focused (accent colour) and as a neighbour. Docs menu demo
(nx-redux-docs #116) and handheld logo (nx-handheld #362) changed in their own PRs.

- [ ] Nova, still to look at: Consoles Grid / List / Backdrop layouts, the game panel and the top picture (dual-screen
      attachment was off).

## FBNeo 7d4e059d (chore/fbneo-7d4e059d): release notes owed

Checked on the Nova: 1942 resumes from its old state; Metal Slug's November state is refused cleanly (Neo Geo states
grew by 664 bytes, so patch 0001 rejects them) and the game boots; a new state saves and reloads; quit clean.

- [ ] Mobile release note at the next release: some arcade save states from earlier versions no longer load (Neo Geo
      at least; in-game saves and high scores are fine). About 30 fan-hack sets (Street Fighter Alpha/Zero, Final Fight
      EX, Darkstalkers…) moved to new versions, and a few sets were renamed or folded (4in1 is now 4funin1; the Killer
      Instinct versions are inside kinst/kinst2), so those old zips no longer match. 527 new sets, among them Sega
      Model 2 and Namco System 22 games.

## Azahar 2127.1 (feat/azahar-2127-1): release notes and follow-ups owed

Checked on the AYANEO (old Mario Kart 7 state refused cleanly, malisx2 Vulkan and OpenGL run), on the Nova and the
Fold (Mario Kart 7 local multiplayer: room listed, joined, race in sync) and on the Nova alone (bottom-screen touch in
Split and in every layout with the second screen off).

- [ ] Release notes and docs "What's new", written with the next release's notes: 3DS save states from earlier
      versions no longer load (in-game saves are fine). The release notes carry it; no message in the app.
- [ ] Later, own branch: ROM bundles (.bcci / .bcxi / .bcia: a game with its update and DLC in one file).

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
- [ ] Docs (nx-redux-docs): the DS / 3DS mic page names the Game Settings row.
- [ ] GameCube mic later: Dolphin's GameCube Microphone (`dolphin_enable_gamecube_mic`, slot B, its `dolphin_hotkey_activate_microphone`); mark Dolphin `microphone = true`; a Microphone row; the GameCube skins have no MIC cap.
- [ ] Wii mics later: Dolphin's Wii Speak and Logitech USB microphone options (which games use which).
- [ ] Wii U: Cemu's libretro build has no mic input (its mic reads cubeb); only with core work.

## Layouts settings reorganised (feat/layouts-settings): checks owed

Wired: each page's Info group (phone single screen only), Page title groups, Top row Tabs / Recent / Search, the Carousel end swipe; Extra info, Game info and Page title retired from the menus (kept only for the one-time migration). Setup simplified on the same branch: no page title / hints page, layout pages with only Layout, Orientation and Art type and the nx_nova reference screens as pictures, buttons in the bottom row, the menu pad hidden until its page, the d-pad stepping through a layout picture.

- [ ] Docs (nx-redux-docs): Layouts section rewritten (Tabs / Every page, Top row, Button hints, Info and Page title groups, Games takes Game lists, Orientation's three values, the Carousel end swipe).
- [ ] Settings' tablet check uses the whole window (Home's face rule): check it agrees with Home on the Fold unfolded and a tablet near the 600 dp line.
- [ ] sameSettingsRow could compare SettingsRow.info / title if rows ever follow an Info or Page title group.
- [ ] Device look on the Nova, the Fold folded and unfolded (Info rows leave on the tablet), nx_333: Info toggles in captions and name lines, Home's reasons without time, title parts hidden in place, the lone tab word, hidden Recent / Search icons, the Carousel end swipe (Home, a tab, the Games tab).
- [ ] Carousel end swipe "settled" is the selection resting 350 ms (CAROUSEL_SETTLE_MS): tune on the device if a long glide lets a swipe through.
- [ ] A game with an RA set and no stored genre, Details on and Achievements off: no "Game" stand-in, so its caption and header line are empty (gameInfoLines decides the stand-in before the Info filter).
- [ ] Home's Carousel end count uses the whole-window tablet check (MainMenuScreen) while Home's face uses the body frame: near the 600 dp line the end swipe may fire a card early or late.
- [ ] Docs (nx-redux-docs): First setup rewritten: no Page title and button hints page, the layout pages' rows (Layout, Orientation, Art type) and pictures, the Fetch artwork page (named links, Fetch now / Skip), the menu pad from its own page on, the buttons in the bottom row.
- [ ] Setup on a tablet: the bottom row's buttons and hints, a layout page's side picture (600 dp or wider) or the picture under the rows, the d-pad stepping through it.
- [ ] Reference screens: Home's shots are a first run (no play history on nx_nova); recapture with a played library if onboarding should show one. Settings → Layouts still shows the old onboarding_* captures.
- [ ] A DS game on a phone without the mic button: MENU alone, no well (the skin row fix); check a 3DS and a Dreamcast pad (pairs losing a button) on the Fold.
- [ ] Setup resumed on Accent, Kids or Done after a kill (customise answered Yes) keeps the menu pad hidden until the menu: startMain marks customise only for steps before Accent.
- [ ] Quick d-pad presses through a layout picture each cancel the step before (a third of the room per press, less when pressed fast); accumulate a target if it feels short.

## Extra folder games' art in the home console folder (feat/extra-art-home-media): checks and follow-ups owed

- [ ] Device check by hand: an extra offline (SD card ejected) keeps its art in `.sources` through a rescan or a bulk
      fetch, and moves on the next one once it is back (adb cannot unmount the card; the rest is automated in
      `tools/device-checks/extra-art-trigger-check.sh`, all passing on the Nova).
- [ ] Firmware parity (nx-redux): the handheld scraper (`scraper_scan.c`) still writes an extra folder's art to the
      `.sources` mirror; make it write the home console folder's `.media` as the app now does (the app reads the home
      `.media` first and the mirror only as a fallback).
- [ ] Docs (nx-redux-docs): Artwork pages, where art lives: an extra folder's games' art and info are in the home
      console folder's `.media` (shared by every copy of a game under one console); the old `.sources` mirror is moved
      there once.
- [ ] Left as it is: an extra game whose console has two home folders gets its art in the one the library names the
      console by; a home game in the other folder keeps its own. Unassigned extra games keep their mirror art (still
      shown); their extra is looked at again on each user rescan or bulk fetch until they have a console.
- [ ] Idea: remove `.sources` art of games no longer in the library on a user rescan (risk: a renamed ROM loses its art).

## Layout panel and Art types (feat/carousel-art-types): checks and follow-ups owed

- [ ] Device checks: Fold cover and inner, two screens, a tablet, an upright phone's Landscape Grid, and migration from
      a stored Backdrop / Carousel style (the Layout panel, its Art type rows and the Backdrop switch pick up the old choice).
- [ ] Docs (nx-redux-docs): Layouts, Layout panel, Art type, Backdrop, Grid Landscape art.
- [ ] Layouts onboarding pictures re-captured, including a Landscape Grid one.
- [ ] Change art refresh for SAF (`content://`) homes and extras: a pick over the same name keeps its ref, so the old
      picture stays in the memory cache (the `?v=` stamp covers `file://` only; a stamped content uri would need the
      mapper to strip the query).

## Tabs on top, Home's frame on every page (feat/home-tabs-top): checks and follow-ups owed

- [ ] Device checks: the tablet Games tab and console lists (Grid, Carousel) on the Fold inner screen; the Nova's two
      screens after the latest top-screen changes (hero background, synopsis, play line); a real tablet (Tab S10 FE).
- [ ] Art to fetch: 2D box, Wheel and Mix now default on, for existing installs too (never set before): their next
      missing-art fetch also gets those kinds. Say so in the release notes.
- [ ] Tablet List and Minimal game lists don't report their frame: after a fold or turn on them, the Layout panel's
      Orientation row follows the last Grid or Carousel page until one is shown.
- [ ] Next branch: onboarding Layouts pictures, docs screenshots (every page on Home's frame, two screens, tablet),
      Layout option tweaks.

## Card sizes, cut-out rows, small screens (feat/card-size-tuning): checks and follow-ups owed

- [ ] Device checks: the Nova (with its second screen), the Fold cover and inner, the tablet; Carousel, List and Grid in
      every art type against `reference-screens/`; the main menu Layout panel on each tab (Consoles' Orientation row).
- [ ] Optimize images on a real library: Mixes trimmed of their clear edges in place, nothing lost on a SAF home.
- [ ] Optimize images counts Mixes a download already trimmed until a run finds them tight; a fetch could add what it
      writes to the kept list ([OptimizeKept]) so the row's count is right before the first run.
- [ ] Small-screen Carousel Home: the facts line beside the card fits only the console; the band over the card is empty.
- [ ] Small-screen cut-out Carousel: the caption takes the new selection's width at once while the row still slides.
- [ ] Games tab with Page title off: nothing shows a game's console now that its rows carry no console tag.
- [ ] Docs (nx-redux-docs): the main menu Layout panel, small-screen layouts (Carousel, Grid, Layout icon alone).
- [ ] `androidApp/src/main/baseline-prof.txt`: regenerate; unchanged since #291, it still lists symbols the Layout
      panel and card-size work renamed or removed.

## In-game menu tabs, the panel's shader picker (fix/ingame-achievements-players-tabs): checks owed

- [ ] Players tab on the Nova with a second controller: LEFT / RIGHT step a slot's pad, the join note under the rows.
- [ ] 3DS on the dual screen with Shader Screens Both: the shader preview takes the panel down and its strip sits over
      the touch screen; the Fold's cover / inner split too.

## Android game Rename, Change art console search and states (feat/android-rename-search): checks owed

- [ ] Fold check: Rename an Android game, Change art's searching and nothing-found boxes, the Looking… tile, Which
      game is this? → ScreenScraper → Search another name → Which console? (cover and unfolded).
- [ ] Dual screen (Nova): Search another name with the menu on the second screen and Android's keyboard chosen: the
      NX keyboard opens there and the hint bars step aside.
- [ ] Docs screenshot (nx-redux-docs): a new Change art picture for docs/mobile/artwork.md (the old one-page panel's
      was removed in docs #118).
- [ ] Device check of #312's accent tab rows (in-game menu with and without tab focus, Details, RetroAchievements).

## Scraper matches, tabbed Change art, square art (feat/scraper-matches): checks and follow-ups owed

- [ ] Device review by the user first (Nova, then Fold): Change art tabs per kind (L1/R1, the hint row,
      ≡ Delete, Y Which game is this?, a MATCHED row, Search another name), the full-screen panel in landscape and
      portrait, Reset artwork by kind (Delete and turn off), the SteamGridDB key tip and its Get a key link, square
      Grid and Carousel tiles (narrower game Carousel cards: spacing, swipe), wide Home tiles taking square art.
- [ ] ScreenScraper: confirm the live API answers a game lookup by gameid (sent together with romnom + systemeid).
- [ ] Device check (Nova) of fix/change-art-refresh: a Change art pick over the same file (Square, Mario Kart 8) shows
      the new picture at once in game lists (every art type), Home tiles, the top screen, Game Switcher and backgrounds
      (file homes only; see the SAF follow-up in the Art type section). Extra folders' own art is not covered.
- [ ] Layouts pictures `onboarding_games_carousel*` re-captured with square cards, only after the user's device review.
- [ ] Docs pictures: a new Artwork Settings picture (removed in docs #119), the first-setup Fetch artwork picture (still
      shows a TheGamesDB row), and the docs Carousel pictures re-captured after the device review.
- [ ] Minor follow-ups from review: the Fetch missing count can exceed what a bulk run queues (counts ignore deleted
      and picked kinds); the ScreenScraper game list shows its first name with no region preference; a deleted 2D box
      stops a missing 3D box being fetched; the tip's key prompt returns to Settings on B.
- [ ] Device checks of the later parts: Fetch missing details (info-only lookups), SteamGridDB Square / Landscape /
      Portrait / Hero switches and their "none" memory, Optimize images (Settings → Storage) on a large library, WebP
      art read by the handheld after Device Sync (hero folder included), Android apps' art in
      `Roms/Android (ANDROID)/.media` (first-start move from private storage, 2D box / wheel / 3D box from a fetch),
      Backdrop and List backgrounds (Hero first, right-aligned on tall screens), Portrait in the Backdrop box chain.
- [ ] Android 8–9 device: screenshots stay PNG (lossless WebP needs Android 10).

## Multi-disc playlists (#284): device checks owed

- [ ] A PS1 set with disc 1 already played (back up its save, state and resume pointer first): after a rescan it lists
      once, Continue resumes disc 1's state, the memory card holds disc 1's saves, the in-game Disc row swaps to disc 2.
- [ ] The same in an extra folder (the .m3u is written there; art comes from the home console folder), and in a
      read-only extra (one game, discs swap through the launch-time playlist).
- [ ] A Saturn or Dreamcast set: the written .m3u boots and swaps discs; the DC VMU and Saturn .bkr follow it.
- [ ] Device Sync to the Brick: the .m3u and the renamed saves arrive, and the Brick lists the game once.
- [ ] Left open: a launch of disc 1 from a list already on screen while a scan moves its data can start without it
      (the scan waits for games running or launching, not for a tap that comes during it).
- [ ] Not moved: art in an extra folder's own .media, art picks and the art/info logs, cheat files named after disc 1's
      file name, RetroAchievements game pointers (they follow the next launch).
- Decided: disc 2's own memory card, states and play time (from when each disc was its own game) stay under disc 2's
  names, unused; the docs always asked for an .m3u for a multi-disc game.

## Home revamp (#283): checks and follow-ups owed

Checked on the Nova (one screen) and on the emulator at the Nova's size: every Home layout, the Games tab and a
console's list in every layout, the Tools grid and drawer, This month, SELECT + Left / Right, L2 / R2, Page title off.

- [ ] The Fold (cover and unfolded): Home in all four layouts, a console's list, the Tools grid.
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
- [ ] Scraping a game that has no art, a collection, Kids Mode's PIN.
- [ ] Menu and game process: an update does not install over a running game; play time is not closed while a game
      runs; a game that is hung or crashing still reads as alive.
- [ ] A BIOS import, a custom GPU driver install, a save transfer.
- [ ] The in-app update on the signed github release, and a first start on a clean install (onboarding).
- [ ] The Fold: start, both menus, one game each.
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
  handheld and a phone: Page title, Button hints, the Info groups, Home stats; touch only versus a controller on a phone
  (game lists keep the bar's row); two screens: Consoles vertical Carousel keeps its spacing, Games <-> Consoles in List
  keep their rows.
- Game list Carousel and horizontal Backdrop: Info toggles off and two screens never move the selected card.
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
  no flicker, the choice holds after a restart; the eleven-row collection menu.
- [ ] Details panel: a game with a wheel only, with a screenshot only, with no screenshot; the facts
  wrapping beside the box; scrolling the Details tab; the box and wheel after a rotation or an unfold.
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
- [ ] Games tab hints upright and with long tab words (fewer than three); Jump taking a free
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

## PSP ad hoc over the USB cable

To fix (both reproduce with `tools/device-tests/psp_cable.py`, checks `late` and `replug`):

- [ ] A cable plugged into a running Wi-Fi lobby drops the lobby: as the cable starts the link logs `left`, `serve off`, `log in again`, though a running session should be kept. Looks like Android's USB dialog pausing the game; not traced in code.
- [ ] A pull and a re-plug within about 10 s: the host-side phone reports `cable up` 2 s after the plug on a cable that is not linked yet, moves onto it and serves alone, then goes back to the Wi-Fi about 20 s later. For PSP count only a peer in link shape as up (`AndroidUsbCable.peer()`).

Still owed:

- [ ] Quit crash seen once on the Fold: SIGSEGV in PPSSPP's `DrawEngineGLES` constructor under `retro_unload_game`, a quit before the game finished booting behind a USB dialog.
- [ ] After a pull, both phones re-enter the lobby and meet over the Wi-Fi (not run: the phones were on different subnets).
- [ ] `psp_cable.py`: with only the switch phone's USB data off, the host still sees the cable (it is a USB device on
      the other phone's power), so `nocable` holds for it on the host and `pull` sees no `cable none` there (it moves
      to the Wi-Fi about 30 s later, when the link times out). A Fold tap is missed now and then: hold the press.
- [ ] From review, not seen on a device: the Wi-Fi lost mid-game is never told to the runner (`LaunchPipeline` `onLost` only clears `pspWifi`; `pspWifiUpdate` sends nothing for no address), so with a cable coming the election may serve alone on the old Wi-Fi address after the hold.

## Skin review pass (DS / 3DS SWAP in the strip, every device's boxes): device checks owed

- [ ] DS / 3DS: SWAP sits in the middle of the touch shortcut strip and swaps the screens; no SWAP left on the pad.
- [ ] A nudge saved on the DS / 3DS row (MENU, SELECT, START) before the upgrade still applies after it.
- [ ] Fold 8 Ultra inner screen sideways, flat: every console on the dual-screen board (game over the hinge, controls under it), the menu too; half-folded the same with the hinge drawn.
- [ ] Fold inner screen upright, flat and half-folded: controls 12 dp up, DS columns, the GameCube's two-pad blocks; 3DS / Wii U bottom screens as the N64's / GameCube's.
- [ ] Flip cover screen sideways (near square, no crease): one-screen games keep the landscape shell, not the dual-screen board.
- [ ] Phone, tablet, Fold cover, Flip inner, each way up: a console of each kind looks as on its review sheet (nx-skins `renders/review/`).
- [ ] Known limit: a non-folding tablet upright of 1.33–1.4 aspect gets the inner screen's 12 dp lift.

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

## MSU-1 / MSU-MD (PR #147)

Device checks still owed:

- [ ] Play build (no All files access): an MSU-1 pack streams.
- [ ] Device Sync of an MSU pack in an extra folder: the folder arrives whole; a loose set's `.msu`/`.pcm` or cue and tracks travel with its ROM.

Follow-ups, after #147:

- [ ] More badges ([IndexedGame.badge] is general): from bracketed file-name tags ((Hack), [h], (Homebrew), (Translated), (Beta)/(Proto)) via a small table, a per-game choice in Options (wins over detected ones), or a DAT/ScreenScraper match. One badge per game today. Tag table + per-game Badge merged #196 (phone-checked on the AYANEO 2026-11-23); DAT/ScreenScraper source and arcade titles owed.

## PS2 (ARMSX2 3.0.3): device checks owed

Device checks still owed (the areas the core patches touch):

- [ ] Memory cards: save in game, quit, relaunch → the save is there; a card from an older pin still loads. (Nova 2026-11-22: card unchanged across quits and a kill; an in-game save needs play to a save point.)
- [ ] Two players: second controller claims port 2 and plays.
- [ ] 16 KB pages (nx16k): a PS2 game starts and runs on 3.0.3.
- [ ] Custom GPU driver on a build with the slang merge (#144): one launch on the Nova with a Turnip package. (Nova 2026-11-22: no driver installed in the dev app.)

Left on the devices (2026-11-16):

- [ ] Nova: Debug log on; `/sdcard/NXRedux/drivers` and the installed drivers from the GPU driver tests.

## Codebase review (comments, stale code, repeated code, simplifications, AppState split): device checks owed

Checked on the emulator only (GBA game starts, draws, quits; first setup up to Permissions). On real devices:

- [ ] Custom GPU driver: add a package from a zip on Android 9–12 (needs a device on 9–12). Nova passed with Turnip v26.0.0 R8 (2026-11-23).
- [ ] First setup end to end on a fresh install (permissions → folders → Device Sync step → artwork and
      RetroAchievements sign-in → Done); kill the app mid-setup and reopen. (Needs a fresh install.)
- [ ] Netplay: host advertises over Wi-Fi and over the cable; a second device finds it. Wi-Fi passed (AYANEO found "Mario Kart 64 (192.168.1.13)", 2026-11-22); cable owed.

## Found 2026-11-23: open

- [ ] DS Large layout with a translucent inset (Pad skin off): a dark rectangle ~40 px bigger than the inset darkens the big screen around it, also at 100% opacity (seen on the AYANEO; check on the Nova). Check whether intended.
- [ ] DS Layout row with a controller (built-in or plugged in, so no skin): it applies, not "Unavailable — The pad skin places the screens". Fixed; Nova check owed. Under a shown skin the DS rows stay hidden (Fold cover 2026-11-24).
- [ ] Update row: after "Update failed" (a redirect), A retries the same release; checking again needs an app restart (Nova, local feed). Check whether intended.

## Sega netplay: both players on the host's Controller Type
Automated: `tools/device-tests/netplay_pads.py` (Fold host, Nova client, then AYANEO host, Nova client, 2026-11-25: all pass).
- [x] Phone ↔ Brick: the handheld sends `pad=` since nx-handheld #394; Brick↔Nova PicoDrive 6-button and GPGX 3-button
      ran the same frames (checked from the handheld side).
- [ ] A phone hosting PicoDrive whose settings read fails (fix/sega-pad-picodrive-fallback): it sends `pad=3` or
      `pad=6` from the header (6 with none), never `auto`; a Brick joiner logs the same Controller and stays in step.

## Dreamcast: HLE BIOS when dc_boot.bin is missing
- [ ] No `dc_boot.bin`: a disc boots on the HLE BIOS, the notice shows on the first launch only.
- [ ] With `dc_boot.bin` back: the real BIOS boots, no notice.
- [ ] Save for game / Save for console during an HLE launch, then add the BIOS and relaunch: the real BIOS boots.
- [ ] An auto state made on HLE resumes with the BIOS present (and the reverse).
- [ ] Netplay with no BIOS on one phone: the session starts, both sides on HLE, no drift.

## Wii U on Cemu

Device checks owed:
- [x] Nova, 2026-12-24. Wind Waker HD name screen: the Keyboard box opens; touch typing + OK names the file; A sends the account's name; B then "Type" brings the box back; START still answers.
- [ ] Fold: Performance 2x on Mario Kart 8 draws right; fold/unfold and a second display mid-game keep the launch scale.
- [ ] Fold inner portrait and half-folded skin (round 13 layout); phone landscape with a skin starts Single screen (the TV alone).
- [ ] In-game menu after SWAP hides the lower-glass screen (DS, 3DS, Wii U).
- [ ] Core message toasts: no noisy core floods (a long shader compile, the FDS disk swap, Azahar wireless on a second display).
- [ ] Release build: the Cemu core from CI loads (no local jniLibs).
- [ ] Layout and Big Screen defaults with nothing picked: the TV is the big screen everywhere (a skin's top glass included); landscape is Single screen on a regular phone, the Flip, the Fold cover and the Nova, Large screen on the Fold inner screen and a tablet; portrait is Large screen over the touch pad and Stacked with a controller; SWAP shows the GamePad; a picked layout or Big Screen is kept.
- [ ] Extra controllers as Pro Controllers: two-player Smash; a slot set to Empty on the Players page unplugs its Pro Controller. Passed on the Nova: Donkey Kong Country: Tropical Freeze and Mario Kart 8 two-player, and an 8BitDo joining at Mario Kart 8's menu. An 8BitDo Ultimate 2 in Switch mode reports its bottom button as B, so its A and B land swapped.

Follow-ups:
- [ ] Install a game's update and DLC separately (today the update must be inside the .wua).
- [ ] Players 2-4 as Wii Remotes for titles without Pro Controller support (Nintendo Land, Mario Party 10, Wii Party U): a per-game controller choice. Cemu numbers WPAD channels over the connected ports only, so a pad alone in slot 3 is player 2 until slot 2 fills.
- [ ] Load Cemu's shader/pipeline cache without blocking the first frame (the start watchdog waits 120 s).
- [ ] Bindable SWAP shortcut; the swapped-screen backdrop under the menu.
- [ ] Docs: Wii U page layout and Big Screen defaults (the TV first; Single screen, Large screen or Stacked by window and orientation).
- [ ] Deferred simplifications: WiiuLayout pip/centred shared with NdsLayout; the strip's even-share maths in one place; one layout-tip getter.
- [ ] Mii names and faces in games: the player name reaches the account, and its Mii only when that is a valid one (cores/patches/cemu/0005); Cemu's placeholder Mii is not, so games draw it headless and nameless. A generated Mii (version 3, valid CRC, name and creator set) was tried and dropped: with the Mii resources in the MLC (FFLResHigh/Middle.dat via Bios/WIIU) Mario Kart 8 still drew it headless, FFL rejecting it on a field rule the published format does not give. Next: a real console Mii as the template (only the name and ids changed), or FFL's validity rules. With the Mii resources in the MLC, Mario Kart 8 draws a filled red square around the player's own kart in races (both phones, gone without them): Import BIOS and Cemu no longer take FFLRes*.dat until Miis draw properly.
- [ ] Missing letters in game text (e.g. "oin ?" for "Join ?" in Mario Kart 8): not the fonts (the real console fonts and Cemu's Noto stand-ins both loaded show it), and which letters go differs run to run, and phone to phone (one Nova of two in the same online race): likely Cemu missing some of the game's updates to its glyph cache texture. Its own task in the core's texture cache.
- [ ] Game Settings (outside a game) does not list a game's graphic packs: the core declares them only once the game is loaded.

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

- [ ] An achievement unlocks (if not: Saturn is show-only).
- [ ] Saturn on a physical pad: C and Z are reachable.
- [ ] Device Sync carries a Saturn `.bkr` to another phone.

## Sharp X68000 (PX68K)

- [ ] A game that writes to its zipped disk keeps the write after a relaunch (the `.pxo` journal in the save dir).
- [ ] Docs: X68000 page (BIOS names, zip vs loose disk writes, L2 and R2).
