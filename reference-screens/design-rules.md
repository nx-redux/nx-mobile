# Design rules: general, Home, Grid

As agreed up to 2026-12-08 (branch `feat/home-tabs-top`). All sizes are dp. Where a rule has a constant in the code, it
is named in brackets.

The rules are in three layers, each adding to the one above:
1. **General**: the whole app, or every main menu tab.
2. **Home**: every Home layout (Grid, List, Minimal, Carousel).
3. **Grid**: Home Grid and the Games tab's grid.

---

# Part 1. General rules

## 1.1 Every screen in the app

**Margins: touch-only or framed.**
- A device is **framed** when a controller is connected (a handheld's own controls, or a phone in a clip-on controller)
  or the pad skin is showing.
- Anything else is **touch-only**. Its screen runs nearly to the edge of the device, so everything keeps off the edge.

| | Top / bottom edge | Sides |
|---|---|---|
| Touch-only (phone, tablet) | 12 ([SCREEN_EDGE]) | 27 ([PAGE_INSET_TOUCH] = 12 + 14 + 1) |
| Framed: a controller | 5 (the frame, [FRAMED_SCREEN_EDGE]) | 20 ([PAGE_INSET_FRAMED] = 5 + 14 + 1) |
| Framed: the skin showing | 5 (the same frame) | 20 |

- Each side margin is the screen's frame, a highlight's room (14, [nxListInset]) and 1 more, so the selection pill
  always clears the frame.

- One side value on every screen and orientation, the in-game menu and Settings included. The old 30 upright, 38
  sideways and 62 tablet are gone.
- A camera cutout on a side wins when it is deeper than the side margin ([pageInsetSide]).
- A black frame round every page, the opening's corners rounded 16 ([ScreenEdges], [screenFrame]): the edge margins
  on all four sides (touch-only, 12), or 5 on a framed screen (a controller or the skin). Nothing is laid out under the frame: the top
  and bottom rows sit inside it, as the side insets do. A Backdrop picture, the rows' see-through ground and a Carousel stop short of the device's edge;
  a Carousel's 20 dp side fades start inside them ([rowEdgeFade]).
- The side margin is where text, tab words, tiles, hints and icons start and end. Only a highlight (the selection ring,
  a list row's pill) reaches outside it.
- The controller check is the one the menu already uses for button hints and hiding the skin. A debug build on an
  emulator fakes one with `adb shell setprop debug.nxredux.controller 1`, then a restart of the app.

**Layout.**
- The content area is the screen less the margins, the top row and the bottom row. Moving the selection never moves
  where a layout starts or resizes its tiles and rows. On/off settings (Button hints, Home stats) keep a layout where
  it is, but a setting that leaves a row or line empty gives its room back: a dropped top or bottom row makes the
  content area taller, so its ends (and anything centred in it) follow, and hidden Page title and Info parts close up
  (Top row, below).
- A word list that rests on the bottom (the Settings root's sections) stays there only while it leaves a quarter of
  the page or more above it. Tighter (a small handheld held sideways), it starts near the top, its label 24 dp down
  where a Settings page's first row is ([settingsRootBlockY]), so no thin empty band sits over words pressed to the
  foot.

**Scrolling.**
- A layout has only two fades, top and bottom: the standard 20 dp gradient, each shown only while more content lies
  beyond that edge. A fade runs from clear to the rows' ground (black at 90%, 50% over a Backdrop), so it meets the top or bottom row's
  ground without a step. Content that fits shows neither; its ends are sharp. Rows are never dimmed instead.
  Home Grid alone differs: its tiles dim as they leave the page, under longer fades of its own (3.0).
- Every fade over art is dithered ([drawDitheredVerticalGradient]): a 20 dp fade over a dark picture spans only a few
  of the screen's shades, which a plain gradient shows as bands. The scroll fade, the grid's fades and the stat cards'
  fades all draw this way.

**Input.**
- Value rows change only after A. LEFT / RIGHT never change a value on their own.
- A game opens on the second tap; the first selects it. A pinned tool also takes two taps.

**Look.**
- Pure black ground, one accent colour.
- One tag pill everywhere ([NxTagPill]): a word in a full pill after a name or in a line (why a game is on Home, a
  game's badge such as Hack, a genre, an achievement's points, MATCHED). Its kind ([NxTagKind]) picks the colours
  and nothing else ([nxTagColors]):
  - a tag beside the selection's name where that name is in the accent (a game's badge on Grid name lines, Carousel,
    Backdrop and Vertical captions, the tablet title and the top screen's game title; Minimal's selected name's tag): outlined, the word in the
    accent, the outline the accent at 70%;
  - a genre in an info line: filled with the ink, a black word, no outline; it fades with a see-through line;
  - a tag in a row or beside a plain name (List rows, Minimal's unselected names, a panel's header, a card with no
    picture, achievement points): outlined, word and outline the ink at 38%
    ([NxColors.inkDim]); black at 70% on the accent selection pill, where the accent cannot show.
- One tag size on every screen, List rows included ([nxTagSize]): the word 10.4 on a 12.8 line
  ([NX_TAG_TEXT_SP], [NX_TAG_LINE_SP]), padded 6.4 × 1.6 ([NX_TAG_PAD_X], [NX_TAG_PAD_Y]), so 16 tall
  ([NX_TAG_HEIGHT]); a 1 outline; 9.6 after the name ([NX_TAG_GAP]). Pinned: the system font size does not move it.
- A tag is never taller than the text row it sits in ([nxTagRowHeight]): in a shorter row the whole tag shrinks to
  the row's height, its word, padding and gap with it. It never grows beside a bigger name.
- One tile frame everywhere ([nxTileFrame]): a selectable tile is framed the same on every screen (Home's and the
  Grids' game tiles and stat cards, the main menu's logo, name, tool and collection tiles, the App Drawer, Kids Mode's
  tiles, widgets and the widget picker, the tablet dock, the Pinned tools sheet, the art picker, the game panel's save
  slots, the Artwork key card):
  - one corner, 8 ([NX_TILE_RADIUS]), whatever the tile's size;
  - unlit, one hairline over the tile: 1 of the ink at 14% ([NX_TILE_HAIRLINE], [NX_TILE_HAIRLINE_ALPHA]). The
    selected tile drops it, so no faint line shows inside its ring. A bare tile (a widget outside
    Edit) has none;
  - selected, the ring outside the tile: 3 of the ground's colour (black; a panel's own colour on a panel), then 2 of
    the accent ([NX_TILE_RING_GAP], [NX_TILE_RING_WIDTH], [HOME_RING_OUT] = 5). Nothing is scaled, filled or drawn
    inside the tile; the tile's name or glyph may take the accent (the App Drawer, Kids Mode, a save slot);
  - a picture's ground, where there is no picture or it does not fill the tile: #121212 ([nxTileGround]); the art
    panel's tiles, on a panel of that colour, keep #1A1A1A. A tile with no picture of its own (a logo, a tool, a stat
    card) stays on the page's black; Home's (This month, the pinned tools, All games, Show others) are #161616
    (`cardGround`), so they read as cards beside the covers. The tablet's dock has no ground.
- Not tiles, each keeping its own frame: a Carousel card (14 corners, a black plate, a 2 edge of the ink at 8%, no
  ring: its place and size are the selection, [NxMenuTile]) and List Home's Pick a game card drawn like it (alone on the page; with a pinned tool or a shelf under it, a plain row); Carousel
  Home's stat cards (the hairline, no ring, below); a Layouts
  picture; the Game Switcher's picture; the in-game menu's save slot card; a list row's round picture; the game
  panel's shortcut buttons.
- The word's capitals are centred in the pill ([NX_TAG_CAP_HEIGHT]), not its line box, so a word of capitals and
  digits does not sit low.
- BIOS missing (alert colours) and In use (a small solid mark on a picture) are not this tag.
- No gradients inside tiles; the stat cards' bottom fade is the exception.
- The unselected art setting (Row focus / Full colour / Greyscale) greys game art only. It never greys tools, text cards
  or the stats' text. It holds on the grids and on every Carousel (cards and cut-outs, Home's and the game lists'):
  Full colour never greys the side items, Greyscale always does, Row focus only while the row does not hold the
  selection (a tablet's dock does) ([unselectedGreys]).

**Waits and empties.**
- A wait (something is on its way, how long is not known) shows the spinner over its words; an empty state (there is
  nothing to show) never has it. The same spot may be both: Select Host's "Searching for hosts…" spins, its "No host
  found" does not; Change art's "Fetching art…" spins, its "None found" does not.
- One spinner ([NxSpinner]), the app's own: one arc of three quarters of a turn with round ends, no ring behind it, in
  the hint grey on every ground (never the accent), turning once a second at a constant speed. Its one measure is the
  text it sits with: 1.2 × that text's size ([NX_SPINNER_OF_TEXT]), through the system font size as the text is; the
  stroke a tenth of that ([NX_SPINNER_STROKE_OF_DIAMETER]); 0.75 × the text between it and the words under it
  ([NX_SPINNER_GAP_OF_TEXT], [NxSpinnerAbove]). Above the words, centred, never beside them; a progress page is the one
  exception (below). A screen reader
  hears it as a wait. Sizes at the default font size: 24.18 over the loading overlay's 20.15 sp message and on the
  launch cover (which has no words: the overlay's spinner, one diameter under the name or logo); 19.34 over a page's
  16.12 sp line and under a progress page's status; 19.2 over an empty box's 16 sp title; 14.4 over a panel's 12 sp line and
  in Change art's "Looking…" tile (its 12 sp caption).
- Three blocks say it, each with its text roles ([NxTextSizes], "Empty and waiting states"):
  - **a whole page** ([NxEmptyState]): the NX mark 64, 16, the title ([emptyTitle], the headline, 23.17 sp, ink,
    semibold), 12, the description ([emptyBody], the secondary size, 16.12 sp, hint grey, on a 1.2 line), 24
    ([NX_EMPTY_ACTIONS_GAP]), the ways out (hint pills; touch only, buttons, B Back left out; with Button hints hidden,
    none and no room for them, the Game Switcher's too); 32 at the sides ([NX_EMPTY_SIDE]); the
    parts rise in one after another. Never a spinner. Game Tracker, RetroAchievements' cached games, Apps, the
    widget picker, the Game Switcher with no recents. The Widgets page with none shares its description, sides and
    gap: the line, then Add widget;
  - **a box where rows or tiles would be** ([NxEmptyBoxMessage]): in the tiles' look, the title ([emptyBoxTitle],
    16 sp, ink, semibold), 8, the body ([emptyBoxBody], 12 sp, hint grey, on a 1.2 line, 420 wide at most); waiting,
    the spinner over the title. Change art's tabs (searching, nothing found) and the game panel's tabs (none, Patches
    loading);
  - **one line in place of content** ([CentredNote]), centred, in the hint grey, its size by where it sits
    ([NxNotePlace]): on a page ([emptyNote], the secondary size, 16.12 sp, 1.2 line: the game list's "No results",
    RetroAchievements' profile lines, a whole-page rich list's "Everything unlocked."); in a modal, sheet or slide panel
    ([emptyNotePanel], 12 sp, 1.2 line: Change art before its tabs, the Achievements tab of the Details panel, the
    Netplay sheet's Select Host, Progress and Hosting lines); in the in-game menu (its own 13 sp on a 17 line).
    Waiting, the spinner over the line.
- A progress page ([NxProgressBody]) with no measure yet (searching, signing in, checking) shows the spinner in the
  bar's place, under its status line: the bar and the spinner are one wait shown two ways, so they share one slot
  ([nxProgressSlot]: the status size, then the 4 bar; 20.12 at the default size) and the status line never moves as a
  job's steps swap them. The spinner is centred on the bar's line ([nxProgressSpinnerTop]) and may reach past the
  slot's foot; once the step has a total, the bar.
- Empty titles are in sentence case ("No recents", "No preview", "No cached games"). A wait's words end in the
  ellipsis character "…", never three dots; the one exception is a core's own line shown as it is (Dolphin's
  "Waiting for player 2...").

**Bars and section titles.**
- One bar ([NxBar]): how much of a whole is done or in use, filled from the left in the accent over the ink at 22%
  ([NxColors.barTrack]), both with round ends. 4 tall where it is only read ([NX_BAR]): a progress page's (70% of the
  width), the top screen's achievements, the RetroAchievements profile's games in progress. 14 for the game panel's
  volume, which a finger sets. A little shows as a dot, never a sliver; nothing done draws the track alone.
- A progress page's bar glides to each report (220 ms, linear); the volume follows the finger; the others do not move.
- One section title over a group inside a page or a panel ([NxSectionTitle]): 11 sp capitals, 1 sp apart, semibold, the
  hint grey everywhere, 8 over its first row in a list ([NX_SECTION_GAP]). Settings' groups, the RetroAchievements
  profile's Recent unlocks and In progress, the game panel's Save states, Kids Mode's Let them play and For you, the top
  screen's shelf and its Achievements 12 of 96. Never in the accent.

**Motion.**
- One easing ([NxMenuEasing], cubic-bezier 0.2, 0.8, 0.2, 1) and one set of timings ([NxMotion]), each named by what
  moves; no site writes its own:
  - **quick, 120:** a small control changing (a switch, a segment, a swatch's ring, a press going down) and anything small
    leaving (a modal, a notice, the help note, a Minimal page's other names);
  - **glide, 150:** the selection's pill, a tile's colour as it is selected, a press let go, the help note rising in;
  - **settle, 180:** a modal's panel, a notice arriving, a box changing size, a drawer or the keyboard
    leaving (quicker than it came);
  - **travel, 220:** a drawer or the keyboard arriving, the tab row and its words' colour, a widget to its new cell, an empty page's parts and
    a Minimal list's names rising in, a progress bar to its new share (linear);
  - **follow, 300:** the content following the selection in every layout, Minimal's lit name, Home after setup;
  - **fade, 150, linear:** a scrim or a picture coming or going in place.
- The Game Switcher over a main page, and back: the page lifts a quarter of the height as it fades out, the switcher
  rises the last quarter as it fades in 50 later (follow, fade); closing is the reverse. From a game it is a cut.
- Set apart: the page slide (250, ease-out cubic, NextUI's), a Minimal folder's morph (280), the Backdrop's crossfade
  (600), the wrong PIN's shake, the spinner, the caret, and the beat between parts that arrive one after another (an
  empty page's, a Minimal list's names). A drag's release uses a spring, and so does the Game Switcher's row of cards.
  Home Grid's drag let go inside the grid takes follow to its row; past an end, a spring.

## 1.2 Every main menu tab (and the Games tab)

**Top row** (35, [HOME_TOP_ROW]), from the top edge:
- Its ground: plain black at 90% ([MENU_TOP_ROW_ALPHA]) from the screen's top to the row's foot, on every tab and
  layout, whatever passes under it. No eased band or icon scrim below it.
- The tab words from the start side's margin; the selected tab in the accent colour.
- The icons at the end side's margin: Recent, Search and Layout on a wide screen; only Layout on a small screen or a
  phone held upright. A small screen is a window under 360 dp tall ([SMALL_SCREEN_MAX_H]).
- The tab words and the icons sit on one line and never jump between tabs. Nothing is placed by the old icons' line
  (38); the top row moves the icons with the words ([menuTopLift]).
- The top row shows while anything is in it. Top row → Tabs may hide the tab words (the current tab's name stays,
  lit, unless Tab name hides it too), and Recent / Search / Layout / Details icon may hide those icons. With nothing
  left in it (no word, no icon the device draws, no Kids Mode lock; on a console's list no title name or count either)
  the row is dropped as an empty bottom row is: the content starts 12 under the screen's edge ([HOME_EMPTY_ROW_EDGE]).
  Settings decide this, never the selection, so moving never makes the content jump. The tab row keeps no pad focus: L1 / R1 switch
  tabs. LEFT / RIGHT switch them too only where they scroll nothing (List, Minimal, a Vertical Carousel): scrolling
  never leaves the tab. A Horizontal Carousel or Backdrop row goes round past its ends on a fresh press and stops there
  on a held one, as UP / DOWN do in a list; a Grid's row, a tablet's dock and the Widgets page stop at their ends.
- Each page's Info group (Home, Games and every game list) hides game info element by element on a phone's single screen
  only; on a tablet and on two screens everything shows. A hidden title part (Page title group) is left out: the rest of
  its row closes up, and a row goes only with all of it hidden. A Carousel keeps room only for what the settings show
  (title lines, info elements, Description), so the card and its caption centre on that; moving between games never
  moves the card for a fact one game lacks.
- Home on a game (Continue, a pin, a shelf game) with something to show adds the info icon at the end, on a small screen
  too, and an X Details hint: the game lists' Details panel on that game. A tool or a card selected: no icon, no hint.
- The Layout panel opens right under the icons, wherever the top row puts them. Its option rows sit 6 under the layout
  cells, 2 apart.

**Bottom row** (the hints row, 44, [MENU_TAB_ROW_HEIGHT]), on every page of the app:
- 44 tall whenever it shows; the content ends on its top. With no hints (Button hints off or a touch-only screen) it
  is dropped and the content runs to 12 above the bottom (2.3).
- The hints sit at the start side's margin, in line with the tab words above, on every main menu tab, the Games tab
  and the game lists; only under a tablet's dock with tools do they sit at the end, one on it upright, two sideways.
- A console, collection or tool row says A Open first, then its other hints.
- The row shows as many as fit its width, the least wanted left out first (A Open, Options, Details,
  Netplay, then Recent and Search), drawn in pad order.
- The Games tab picks its hints by priority.
- The Game Switcher: a row of 4:3 cards, the selected one ([switcherCardSlot]) 60% of the width ([SWITCHER_CARD_WIDTH]),
  480 at most, those beside it 90% of its size ([SWITCHER_CARD_SIDE_SCALE]) on its middle line, growing and shrinking as
  the row slides; 8 between edges, corners 14 at either size, the tiles' hairline over each, so a dark picture keeps
  its shape (none where the game's own picture takes over from the card or gives way to it), in the middle of the room between 12 from the top and the
  two rows at the foot (76, [SWITCHER_CARD_ROWS_DP]). A picture of the game's screen fills its card, cut evenly; box
  art, a wheel or "No preview" sits whole inside it. The neighbours fade out at the sides, the standard 20 fade, only
  with a card beyond.
  - At the foot, the name with its place among the recents, and right under it the bottom row ([SwitcherStateRow]): the
    game's console and state joined by a dot (Nintendo DS · Saved 11 min ago) at the start side's margin, the hints at
    the end, 24 at least between them ([SWITCHER_STATE_GAP]); no stats. Where it does not fit whole the console goes by
    its short tag, then "Saved" goes (NDS · 11 min ago), then the console ([switcherLines], [switcherStateRoom]). With hints the name reaches 8 into the row's room,
    closer to its line. The row is as tall with no state, with Button hints hidden and on touch only. It has no fade and no ground of its own.
  - LEFT / RIGHT move the row on a spring with no bounce, and quick presses carry it on without a stop. A swipe keeps the
    card under the finger and, let go, glides on at its speed as a Carousel's does, a hard one past several cards, a
    short flick to the next at least ([SwitcherRow.swipeTarget]); the name, the line and hints that differ fade over (150, [NxMotion.fade]).
  - A on a card showing the game's own frame grows it (180, [NxMotion.settle]) to where that game's picture will be,
    uncut and with square corners at the end, all else fading out; the game then opens as a cut. The same way back to
    the running game. A card showing art opens its game at once.

**List and Minimal on every page** (Home, Consoles, Collections, Tools, the Games tab and a console's game list) share
Home's frame ([FramedListBody], [FramedMinimal]): no header, the rows right under the top row, down to the content
area's end over the bottom row, the hints over it, the two overlay fades only with more beyond. A console's game list
has a top row as the tabs': its title and place ("3 / 15") at the start (on Grid too: its name line then drops the
place), the page's icons at the end, on the 90% ground. Home alone adds its pinned tools and its stat cards. A row's tag
on Home says why the game is there; a game list's List row and Minimal name carry the game's badge; a Consoles List row
its folder when two consoles share a name.

**Carousel stood on end** (Vertical, on every page) runs on under the top and bottom rows with the two overlay fades,
each only with an item beyond ([CarouselGrounds]), laying out every item that fits up to both edges ([stackSteps]). On a
screen held upright a card taller than Landscape (Portrait, Square) takes the column's width, up to 55% of the body's
height, not the Landscape card's height, and the box art and Mix slots take that same width, so every Art type is
one width there; sideways a box keeps its slot (as tall as the cards, never wider than 30% of the body) and Mix takes
the cards' width ([backdropStackGeometry]); a Wheel stack's stat cards are Landscape cards as wide as the slot (a horizontal Wheel row's fill its slot's height).
Carousel Home's stat cards never take the selection ring, the centre card being the selection: each keeps its grey
hairline ([LocalHomeRing]). Its caption is three groups, 14 apart, not the horizontal caption's three lines: what the
game is (the console, on Home with why the game is there: Game Boy Advance · Continue playing, [homeStackReason]; the name; genre · year · publisher on
one row), its synopsis, then the play (the trophies with the next goal, the play time last; Home's Most played says only when,
its card having the time). A column under 240 wide gives the console, the reason, the genre and the release a row each;
on a small screen it keeps four short rows instead, with no synopsis ([smallStackCaptionParts]): the console, the name, the first genre with
the year, then after the gap one row, the play time, else the reason, else the trophy count (under 190 wide, beside a Landscape card, the genre without
the year and the play time without when).
The synopsis is its first paragraph in grey at the rows'
size, as many lines as the block keeps 36 clear of the body's edges, 3 at least (else none: a small screen) and at most 10 upright, 5 sideways
([CaptionSynopsis], the page's Description on). A horizontal Carousel has no overlay fades, nothing passing under the rows.

**Carousel on the game lists** (the Games tab and a console's list, cards or Backdrop cut-outs, every orientation) is
Carousel Home's: no header, its box the content area, the hints over the bottom row, a console list's title in its top
row; a Backdrop's picture full-bleed at 15% opacity ([BACKDROP_OPACITY], no dim layer or shade), the same under the
rows; over a Backdrop the rows' ground and the fades' row end are 50% black ([BACKDROP_ROW_ALPHA], [rowGroundAlpha]), not 90%, so the
picture shows through them, easing between the two as a Backdrop page comes or goes, and they still meet with no seam. Its
caption is three lines on every screen, the console, the name and one info row, with the selected game's synopsis where the box keeps room for 3
lines or more (an upright phone or a large screen, never a handheld; 5 at most, where the vertical caption takes 10; 80% of the caption's width, 560 at most; [gameSynopsisLines], from the box alone so the card never moves): under
the info row, or over it when that is the trophies or the play time. Carousel Home's info row is [homeCaptionLine]: the reason with when, never what
the card says already (Continue: Continue playing · 3 days ago; a pinned game: its play time, else Pinned; Most played: Last played 3 days ago, else the
trophies; New, Not started, Pick up again: the reason). On two screens
(the skin's top screen or a second display has the game's details) a game list's or Home's Carousel shows no caption
at all ([captionHidden]): on a narrow box (under 1.25 wide to tall: the skin's bottom screen) its art grows into the
caption's room; on a regular one (a 4:3 bottom screen) it keeps its usual size, centred; and every Carousel runs across, a
vertical one drawn horizontal with its stored orientation kept for one screen, the Layout panel offering no
Orientation there; and no Backdrop picture under a game list's or Home's Carousel there, plain black (the setting
kept for one screen). With landscape-like art (Landscape cards, Wheel: twice as wide as tall or more) on a box not much
wider than tall (under 1.25: the skin's bottom screen) the Carousel is the lifted row ([RaisedRow]); Square, Portrait,
box art and Mix keep the row, their card grown: the selection lifted out at 80% of the width, the others in a strip under it at 30% of its size,
24 below it, the previous ones left of the hole it left and the next ones right; an item rises and grows into the
selection as the row slides. The top screen's synopsis is its first paragraph, 5 lines at most. Its name (3 lines at most, the selection's name at its display step, in the accent; a console's or a collection's title there stays in the ink) and its genre line run
across the whole width over the details; its synopsis keeps 5 lines whatever the screen's height; its picture on the right shows only for a game with a resume save, uncaptioned (the play line
says when, from the save's time when there is no play record); without one the details take the width. Its genre line and play line wrap to a
second line rather than being cut. Behind the details, the game's hero (else its screenshot) as tall as the screen at its own aspect,
against the right edge, at the Backdrop's 15%, shaded darker towards the bottom left under the details ([TopBackground]). A Grid on two screens has no name line
(Home's, the tabs', the game lists'): the grid starts right under the top row ([HomeUnits.nameLine]). Otherwise the caption is three lines at most, the name the selection's name ([NxTextSizes.selectionName]: 18 sp, 16 on a small screen, under 360 dp tall, in every caption: centred, left-anchored, vertical) and the grey rows the selection's facts ([NxTextSizes.selectionFacts]: 13 sp),
except a small screen's centred caption, whose rows are 12 ([nxSelectionBlockFacts]): the console in grey (the Games
tab's only), the name (up to two lines beside a small screen's card), then the stats on one row, the Grid name line's
([gameListHeaderLine]: the play time, else genre · year · publisher, else achievements). On a small screen the left-anchored row as Home's: beside a tall card the
caption sits over the side cards (the name on up to two lines; the side cards shrink a little for the console line),
under a wide card it goes under the row ([leftCarouselPlace]); its info row is cut to what fits there: one genre, the year, the trophy count, Home's reason without its time ([leftCaptionLine]).

**Grid on every page** shares Home's unit grid and frame: the name line under the top row, the grid to the content area's
end, the hints over the bottom row. Consoles' logos and Collections' names take two-square tiles, the name line saying
the name and its games ("34 games"). A collection with games shows its first two games' pictures side by side
(their square art, else the screenshot), its name at the lower left over a bottom fade; an empty one keeps its name
alone. Tools take square tiles smaller than the drawer's: 68 on every screen ([TOOLS_TAB_TILE]), 8 apart, never
stretched to the width and never smaller on a small screen (so the Fold cover upright and the Nova match), the icon
0.6 of the tile; in the fewest columns that hold every tool in the rows in view, never fewer than a square block's
([toolsColumns]; more tools than fit: every column that fits, the rest scrolls), the block centred across ([toolsGridUnits]) and, when it fits, from top to bottom ([toolsCentred]), the line saying the tool's place ("3 / 15"). The game lists keep their
game name line, on two lines on every screen (44 tall, the grid 20 lower; on a small screen 40 and 16, [homeDetailsHeight]): the name and its place ("4 / 298"; the Games tab only, a console or collection list has it in its top row), then
the console (the Games tab's) and the stats. Every tab's grid wraps UP from its top row to the bottom row on a fresh press; a held key stops at the edge. A selected tile is ringed as Home's (3
black then 2 accent outside it), its logo, name or icon brightening from dim to full, never tinted the accent.

The Layout panel lists the layouts by name: Carousel, Grid, List, Minimal (Carousel vertical after Carousel where a tab
turns). Its Art type rows (and Settings → Layouts') offer only the art types whose art is fetched (Apps →
Artwork → Art to fetch, every switch on by default), plus the one in use; 3D box art, the screenshot and None always,
the Grid's two (with the screenshot behind them) always.

---

# Part 2. Home (every layout)

Adds to Part 1.

## 2.1 The frame

**The content area is the screen less the margins (1.1), the top row and the bottom row.** It runs from the top row's
foot to the bottom row's top (12 above the screen's bottom when the bottom row is dropped), and ends in the standard
20 fade. Each layout has a fixed place where its content starts and fixed sizes, worked out from the screen alone; only
the content area's end follows the bottom row's state.

Every Home layout but the Grid, and the Games tab, share one frame, top to bottom (Home Grid's own: 2.2, 3.0):

| Band | Size | Holds |
|---|---|---|
| Top edge | 12 touch-only, 0 framed ([SCREEN_EDGE], [menuEdge]) | nothing |
| Top row | 35 ([HOME_TOP_ROW]) | the tab words, the icons |
| Name line (Grid, Carousel) | 24 ([HOME_NAME_H]): the name's row in its top 20 (one row whatever the name's size, [homeNameRowPx]), 4 padding under ([HOME_NAME_PAD]) | the selection's details |
| Gap | 10 ([HOME_NAME_GAP]) | nothing; the selection ring fits in it |
| Content | the rest | the grid, list or carousel |
| Bottom fade | 20 ([HOME_FADE]), the content area's last 20 | the content fading into black |
| Bottom row | 44 when it shows; none when empty | button hints |
| Bottom edge | 12 touch-only, 0 framed; 12 on every device when the bottom row is dropped ([HOME_EMPTY_ROW_EDGE]) | nothing |

- The top row and the bottom row both stand on black at 90% ([MENU_TOP_ROW_ALPHA]), from the screen's edge to the
  content area. Every layout ends sharp at the content area's end unless more lies below (1.1).
- The frame is the same on every screen size.
- **List and Minimal have no name line**: the pill (List) or the big name (Minimal) already names the selection, so
  the console and stats are not shown, and there is no gap. Their content starts right at the top row's foot
  ([homeUntitledTop]): List's first row, its pill inside it; Minimal's band, the selected name a third of the way
  down it. They end sharply at the content area's edges; a list runs on to its end. Both use the grid's two overlay
  fades ([HomeTopFade] from the top row's foot, the bottom row's [HomeBottomBand] fade), over the names and the
  picture alike, each only while rows lie beyond that edge; the names draw no fades of their own. A list that fits starts at the top, never dropped to the bottom. A tablet keeps its own layout.
- List's order: Continue, the pinned games, the pinned tools, then the shelves Most played, New, Not started (and Pick up again). Each
  row's tag after its name (the tag pill, 1.1) says why it is there: Continue, New, Not started; a pinned tool's says App; a Most played game
  its play time, a Pick up again game when it was last played (e.g. "3 weeks ago"). A pinned game's row shows its
  badge (Hack, MSU-1) when it has one. Every shelf has a Show / Hide in Layouts → Home, Pick up again too.
- Minimal's names carry the same tags as List's, the same tag pill after the name, centred on the name's x-height;
  the selected name's tag is in the accent as the name is, crossing over with it as the selection moves (grey while
  a tablet's dock holds the selection), and does not grow with the name.
  A game list's Minimal names carry the game's badge the same way, as its List rows do (1.2).
- List's picture is the page's background, the lowest layer, drawn as the Games tab's List draws it, by Home's own
  List art ([AppSettings.homeListArt], Layouts → Home and Home's Layout panel, apart from the game lists'):
  Screenshot fills the screen with the long diagonal fade, dimmed under the names; Mix, 3D box art, 2D box art and
  Wheel sit whole in a box on the right at full strength, with no fade or dim, the names stopping short of it; None
  is plain. The top and bottom rows' 90% grounds sit over it. A pinned tool or Pick a game selected: plain black.
- The selection's name is one text role ([NxTextSizes.selectionName] and its steps), always in the accent: 18 sp, 16 on
  a small screen, on a name line, in a caption (Carousel and Backdrop, either orientation, the left-anchored rows) and
  as the Game Switcher's name; 38, 30 on a short band or a small screen, where the name is the page
  (Minimal's names, the launch cover: [NxTextSizes.selectionNameLarge]); 40 where it is read from further away (a
  tablet's top block, the top screen's game title: [NxTextSizes.selectionNameDisplay]).
- The selection's facts are one text role ([NxTextSizes.selectionFacts]), the text that goes with the name: its
  console, genre, year and publisher, its play time and trophies, why it is on Home, its place ("12 / 340"), the dot
  between them and the line over the name. 13 sp on every screen: beside the name on a name line, under it on a game
  list Grid's second line, a caption's rows (Carousel and Backdrop, either orientation, the left-anchored rows), the
  Game Switcher's lines, the Details panel's facts line, a tablet's top block, the top screen's lines. 12 only on a
  small screen, and only in a block that shares fixed room with the name ([nxSelectionBlockFacts]): Home's reason
  line, a game list Grid's second line, a centred caption's rows and the line over its name.
- The selected game's description is one text role ([NxTextSizes.selectionSynopsis]), at the facts' size, 13 sp on a
  1.35 line: the captions', the Details panel's, a tablet's top block's, the top screen's.
- A setting's row has three text roles, the same wherever a setting is (Settings and options pages, the in-game Options
  page and adjust strip, the game panel's Settings tab, the Layout panel): its name 16 sp ([NxTextSizes.settingName]);
  its value 13 ([NxTextSizes.settingValue]), whatever draws it (the text, a picker's, a stepper's, a choice's word in a
  segmented control); the text that explains it 13 on a 17 line, Regular ([NxTextSizes.settingDescription]);
  the lines under a page's title are the page's, 16 sp ([NxTextSizes.pageText]). In the
  Layout panel the name is 13 ([NxTextSizes.settingNameCompact]): at 16 the longest name touches its arrow.
- A card's and a tile's words are text roles by what they are ([NxTextSizes], "Cards and tiles"), the same on every
  layout: a card's main line in words 16 ([NxTextSizes.cardTitle]: the most played game (only with Page title's Name off or on two screens: the page says the name otherwise, and the card shows the time as a figure, [homeMostPlayedCardName]), a collection, the tablet
  dock's chips), a figure that is the point 24 ([NxTextSizes.cardFigure]: the month's time, the library's count, a
  tablet's stats); 14 and 18 on a narrow card (under 150 dp) or a landscape one, whose lines share a low box with the
  label and the day grid (the RetroAchievements profile's sums, side by side, are 18 too). One line across a whole
  picture card is 20 ([NxTextSizes.cardTitleLarge]: Pick a game). The small grey line, a card's label at its top
  included, is 12 ([NxTextSizes.cardSmall]). A tile's name is 12 ([NxTextSizes.tileName]), 14 where tiles are large and
  few ([NxTextSizes.tileNameLarge]: Kids Mode, the top screen's shelf). The words in place of a missing picture are 14
  ([NxTextSizes.artPlaceholder]: the game's name, "Empty", "No preview"). The welcome card has its own steps, the
  largest its whole text fits at, and a console without a logo or a collection without pictures writes its name as the
  tile's own mark, at the list label's size.
- A button's word is one text role, 16 sp ([NxTextSizes.button]), whichever button it is: a modal's, a setup page's, a
  Settings row's, a notice's, the game panel's (its shortcut tiles too, their value under it the small grey line, 12),
  the Game and Panel pills, a touch shortcut's, the Kids Mode bar's. 14 only in a fixed, narrow room
  ([NxTextSizes.buttonCompact]: the PIN pad's keys, the button layout editor's four in a row, a modal's segmented
  choices); 20 only where the button is its screen's one thing to press ([NxTextSizes.buttonLarge]: the welcome page's,
  the Bottom screen step's). A pill button is [NxPillButton]: 40 tall, 38 in a settings row, on a setup page and for the
  panel's Back, no taller than its word over a game (a notice's, the Game and Panel pills), 52 on the welcome page; its
  word never grows with its place. A modal's buttons side by side are one width, or as wide as their words ask when that
  would cut one. Touch shortcut pills that do not fit in one line over the game take a second.
- A title is one text role by what it heads. A panel or a pop-up: 16 sp ([NxTextSizes.panelTitle]: a slide panel's, the
  game panel's game, a modal's, Pinned apps), its small grey line 13 ([NxTextSizes.panelLine]: the console, the
  progress, the play time, the clock beside it, a netplay session's lines, Settings' own title and status lines, a setup
  page's step). A page that is one step or one tool: 30 ([NxTextSizes.displayTitle]: a setup question, RetroAchievements,
  the welcome's NX Redux). A page's one bold line: the headline (an achievement, Parent PIN, the address to join). A
  group: the section title.
- Over a picker's choices and a help note's text, the row's name is a label, not a title: 12 sp in the ink, so what it
  names is read first ([NxTextSizes.modalSmall]).
- A game's own boxes (could not start, a notice before it starts, a core's text entry) are the same modal in a window over
  the whole screen, pad and all. Under a keyboard that leaves less than 200 of height, whichever keyboard it is, a
  prompt is its field alone, named inside it: the keyboard's Done answers, and its
  buttons come back while the pad is on one.
- The lines on a page under its big title, or alone on it, are 16 sp ([NxTextSizes.pageText]: a tool's description, a setup
  step's lines, the welcome's line, when Kids Mode's games open).
- A list of bare words, the selected one in the accent, is 22 sp ([NxTextSizes.wordList]: the in-game menu, a drawer's
  list), 26 where the words are the page ([NxTextSizes.wordListLarge]: Settings' sections).
- A row of the game panel (a player, a cheat, a patch, an achievement) has a setting's sizes: its name 16, the line under
  it and its value 13.
- A short message that appears, and a standing warning, are 15 sp ([NxTextSizes.notice]: the in-game notices, the menu's
  message, the warning box, the Kids Mode bar, a wrong PIN). A mark on a disc is a share of the disc
  ([NxTextSizes.badge]).
- The welcome page's parts sit close, as one group: the mark, 12, the name, 2, the line, 12, the button.
- On one line, whatever follows the name is the facts, grey, after the separator dot: "Name · Game Boy
  Advance · Continue playing", "Game Boy Advance · 34 games", "Name · 4 / 298".
- The name is centred in the top 20 of its line, with 4 of padding under it ([HOME_NAME_PAD]), so it sits nearer the
  tab words than the content. Every text of the line takes one row, a 16 line's, and is centred on it
  ([homeNameRowPx]), so an 18 name adds no height and the line under it never moves; the badge, the name and the facts
  share one centre, the name's baseline a little under the facts'.
- A game list Grid's second line adds 20 to the line ([HOME_FACTS_H]): its 13 line's row, and what the name's row
  takes past its 20, so the facts and the tails of their letters are drawn whole. On a small screen it adds 16
  ([HOME_FACTS_H_SMALL]), as Home's reason line does.

## 2.2 Name lines: Home Grid, Carousel Home

- Home Grid has no tab names and no top row: two lines at the start, on the top icons' line, the selected item's name (its
  badge after it) over its console, why it is on Home and its play time ([homeGridFacts]): Continue "Continue playing", a
  recent game "Last played 3 days ago", a pin "Pinned", a suggestion its genre and "Try this one", This month "Played on 2
  of 9 days", Browse all games "Every console and collection", a pinned tool "Pinned app". An upright screen says fewer
  words. L1 / R1, a swipe and Browse all games lead to the other tabs. Two screens and a pushed Home keep the top row.
- Carousel Home is drawn as the game lists' Carousel (cards or cut-outs, the small-screen left-anchored row too), by
  Home's own Art type and Backdrop ([AppSettings.homeCarouselArt], [AppSettings.homeCarouselBackdrop]; Home's
  Layout panel and Layouts → Home), and its Orientation as the game lists' (Horizontal, Vertical left or right,
  [AppSettings.homeCarouselAlignment]; Vertical: the game lists' stacks; UP / DOWN
  along the stack, LEFT / RIGHT switch tab). All games, Most played and This
  month stay Home's own cards, then the pinned tools' group (2.4), before Continue. Before the first play there is no All games card: the welcome card in
  Continue's place has the same count, and the reason line says "Pick a game".
  Under the selection the game lists' caption: the console in grey, the name (up to two lines beside a small screen's
  card), then one info row ([homeCaptionLine]). Its box is the content area.
- The small-screen row is centred in its box, from under the tab words ([carouselBox]) to the bottom row: as far from
  the tab words as from the hints.
- On a small screen the Games tab shows only the badge and the name.

## 2.3 Bottom row: two states (every page)

The row holds the hints alone. Home's pinned tools are in its content (2.4), on a tablet in the dock.

**Hints showing.**
- The hints sit at the start side's margin, in line with the tab words above, as on every tab; on a tablet's Home, at
  the end side's under a dock with tools.
- They stay centred on the same 44 line as on every other tab, so they never jump between tabs.
- The row is 44 tall ([MENU_TAB_ROW_HEIGHT]), 35 with a controller or a skin ([MENU_FRAMED_ROW_HEIGHT]): the content
  ends on its top, where every other page's content ends.

**No hints.**
- The bottom row is dropped.
- The content (and its 20 fade) ends 12 above the screen's bottom on every device, controller or not
  ([HOME_EMPTY_ROW_EDGE]).
- To the eye, this gap matches the space above the tab words.

## 2.4 Home's pinned tools

- **Grid and Carousel: one group**, a 2×2 of tool squares filling one card's place ([HomeToolsGroup]), the grid's gap apart, each
  with the tile's hairline and corners, the icon 0.46 of its shorter side. On a 640-wide screen the Grid's squares are
  about 64, so a finger hits them.
  - Grid: after every game, right before Browse all games; with Landscape games it is as wide as a game.
  - Carousel: the card right before Continue, so one LEFT (or UP in a vertical stack) reaches it. Under it the caption is
    the selected tool's name.
  - Four places. Fewer tools leave the rest empty; more put "+N" in the last, which opens the Pinned apps sheet.
  - The selected tool wears the ring, in the Carousel too. The first tap selects a tool, the second opens it.
  - The d-pad goes from square to square, then out past the group's sides to the next card. It enters at the side it
    comes from: LEFT the right-hand square, DOWN a top one, UP a bottom one, the nearer of the two. An empty place is
    never landed on. In a vertical stack LEFT / RIGHT switch tab only past the group's sides.
- **List and Minimal: rows** like the games', with the tag "App", every tool, after the pinned games and before the shelves.
- **Tablet: the dock**, in every layout.

---

# Part 3. Grid (Home Grid, and the Games tab's grid)

Adds to Parts 1 and 2.

## 3.0 Home Grid

- **Order**: Continue, This month, the 2 games played before it, every pinned game, 3 suggestions, the pinned tools' group,
  Browse all games ([homeRows]). No game twice: a recent game that is pinned shows among the recent ones. No shelves and
  no Most played. A tablet's dock has the tools, This month and Browse all games.
- **Suggestions** ([HomePicks]): games never played, the built-in list of well-loved ones ([WELL_LOVED]) first, then others,
  those with a cover first; the same ones all day. Layouts → Home → Game suggestions hides them (shown by default).
- **First run**: suggestions fill the page, the first one the big tile, then Show others (the next suggestions) and Browse
  all games; on a small screen Show others is beside the big tile. The setting does not hide these.
- **Tiles** ([homeGridUnits]): square, 3 across at least, none wider than 160; more across until two rows fit with 25 of
  black over and under them. 12 apart, 10 on a small screen. The first game is 2 × 2 tiles, on a small screen 2 × 1, with
  Landscape art one landscape tile.
- **Browse all games** takes what is left of the last row; with nothing left, a bar of its own, 56 tall (96 upright).
- **Place** ([HomeGridPlan]): the rows in view are centred between the name and the bottom row (a tablet: the details and
  the dock), a little higher on an upright phone.
- **Scrolling**: by whole rows, never resting with the big tile cut. A small screen shows one whole row and the next one
  under it, and ends with its last row just over the hints. A finger pulls the grid a little past either end, less and
  less, and a flick runs into it; both spring back with no bounce the other way. The pad never does.
- **Fades**: the rows past the page show at their own place, each tile under an even 62% black, with a fade over them to
  full black at the screen's edge. A moving tile dims as a whole as it leaves the page: no shade's edge ever crosses it.
  Where the fade has under 36 of its own, it reaches into the page while the grid moves and draws back as it rests.
  None on a side with no more rows.

The rest of this part is the Games tab's grid, and Home Grid's where 3.0 says nothing else.

## 3.1 Units and tiles

- A unit grid ([homeUnits]): an even number of square units, 4 at least, 12 apart ([HOME_GAP]).
  - The grid takes the most columns whose unit is still 56 or more ([HOME_MIN_UNIT]).
  - On a body too short for the top block, a row and the bottom row, it adds two columns at a time, down to a 40 unit.
- A game is 2 × 2 units.
- **The welcome card** ([HomeWelcomeCard], in Carousel Home's Continue's place before the first play, and in the Grid's with no game to suggest):
  "80 games ready" over "The last game you play waits here", both wrapping, never cut: the largest of 22 and 13 sp (a
  card 200 wide or more), 17 and 12 (150 or more), 16 and 11, 14 and 10 whose text fits, the last two with "80 games"
  alone. A card too short for both lines (a phone's Vertical Carousel of Landscape art) has the count alone. The sizes
  ignore the system font scale, as the card cannot grow.
- Continue alone shows its save's frame; every other game shows its art by the Art type, with its fallbacks.
- **Art type** (Home's own, [AppSettings.homeGridArt], in Home's Layout panel and Layouts → Home): Square art (the
  default), each game 2 × 2 of its square art; Landscape art, each game 4 × 2 (two squares and their gap wide) of its
  landscape art, else its hero, else its screenshot, as the game lists' landscape Grid. The stat cards go 4 × 2 too
  (This month's day grid on the right, as tall as the card, its title and play time on the left);
  the grid takes whole landscape tiles across its width ([gamesGridUnits]: a multiple of 4 units, 8 at least), so a
  row of games ends at the grid's edge.
- Every tile fills its room. The selected one does not grow: a ring marks it, 3 black then 2 accent outside the tile
  ([HOME_RING_OUT] = 5).

## 3.2 Where it starts

- The first row starts at top row 35 + name 24 + gap 10 = **69** below the top edge (81 on a touch-only
  device, with the 12 edge). The ring clears the name.
- A game list's Grid, under its two-line name line (1.2), starts 20 lower: 35 + 44 + 10 = **89**; on a small screen
  16 lower, 85.

## 3.3 Scrolling

- The first row rests at the top.
- Any later row is centred in the visible room: from the name line's foot (its padding included) to the bottom row's
  top (the screen's bottom less 12 when the bottom row is dropped). So the centred place follows the bottom row's
  state; the rows, tiles and start do not.
- The last row stops with its ring clear of the bottom fade.
- The d-pad: the grid wraps on itself, UP from the first row to the last and DOWN from the last to the first; on a
  tablet through the dock.

## 3.4 Fades

- The top fade (20, from the name line's foot, its padding included) shows only once the grid has scrolled.
- The bottom fade (20, over the content area's end) shows only while rows lie below; a grid that fits, or one
  scrolled to its end, ends sharp.
- Both fades follow a smoothstep curve ([smoothFadeStops]), flat at each end, so neither shows an edge where it meets
  the clear rows or the 90% ground.
- Rows scroll under both fades and on under the top and bottom rows to the screen's edges ([homeGridClipTop]), so they
  show faintly through the rows' 90% grounds; behind the name line, once scrolled, the same 90% ground.

---

# Still open

- Tablet (TV face) Home Grid: the selection's name in the accent, wrapping to 2 lines; a game's synopsis, its first
  paragraph, under its genre line, 3 lines at most (5 on a tablet 900 or taller, whose grid starts 40 lower), 2 fewer
  under a 2-line name; the name and synopsis 60% of the width held sideways, 80% upright. With no hints the bottom row is dropped and the dock sits 12 over the
  foot, plus its selection ring's room.
- Tablet List and Minimal Home: the rows end at the dock's margin, as the grid's, their fade over that end only with
  more below. Minimal Home's names are the game lists' size ([minimalNameSize]), not larger.
- Tablet game lists (the Games tab, a console's list): Grid and Carousel under Home's details area (the console over the
  name, the genre line, the synopsis, the stats), no name line or caption; the Carousel never vertical. Consoles and
  Collections keep their own layouts.
- Tablet Carousel Home: the Grid's frame (the details area at the top, the dock at the bottom with the tools and the stat
  chips), the row across in the grid's room, no caption under it; never vertical, its Layout panel offering no Orientation. Its
  card 1.25 times the usual size at most ([TABLET_CAROUSEL_GROW]); its games either side of Continue, the 1st right, the
  2nd left and so on ([homeBalanced]), so the row opens balanced.
