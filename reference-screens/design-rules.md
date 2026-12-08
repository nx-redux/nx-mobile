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
| Touch-only (phone, tablet) | 12 ([SCREEN_EDGE]) | 27 ([PAGE_INSET_TOUCH] = 15 + 12) |
| Framed: a controller | 0 | 15 ([PAGE_INSET_FRAMED]) |
| Framed: the skin showing | 0 | 15 |

- One side value on every screen and orientation, the in-game menu and Settings included. The old 30 upright, 38
  sideways and 62 tablet are gone.
- A camera cutout on a side wins when it is deeper than the side margin ([pageInsetSide]).
- The side margin is where text, tab words, tiles, hints and icons start and end. Only a highlight (the selection ring,
  a list row's pill) reaches outside it.
- The controller check is the one the menu already uses for button hints and hiding the skin. A debug build on an
  emulator fakes one with `adb shell setprop debug.nxredux.controller 1`, then a restart of the app.

**Layout.**
- On/off settings (Page title, Button hints, Extra info, Home stats) never move a layout. Top and bottom rows are
  overlays on a content area that keeps its start and sizes, so removing one only shows more of the content.

**Scrolling.**
- One standard 20 dp gradient scroll fade on every scroll edge with more beyond it. Rows are never dimmed instead.

**Input.**
- Value rows change only after A. LEFT / RIGHT never change a value on their own.
- A game opens on the second tap; the first selects it. A pinned tool also takes two taps.

**Look.**
- Pure black ground, one accent colour.
- No gradients inside tiles; the stat cards' bottom fade is the exception.
- The unselected art setting (Row focus / Full colour / Greyscale) greys game art only. It never greys tools, text cards
  or the stats' text.

## 1.2 Every main menu tab (and the Games tab)

**Top row** (35, [HOME_TOP_ROW]), from the top edge:
- The tab words from the start side's margin; the selected tab in the accent colour.
- The icons at the end side's margin: Recent, Search and Layout on a wide screen; only Layout on a small screen or a
  phone held upright. A small screen is a window under 360 dp tall ([SMALL_SCREEN_MAX_H]).
- The tab words and the icons sit on one line and never jump between tabs. Nothing is placed by the old icons' line
  (38); the top row moves the icons with the words ([menuTopLift]).
- The tabs are visible at all times. The tab row keeps no pad focus: L1 / R1 switch tabs.
- The Layout panel opens right under the icons, wherever the top row puts them.

**Bottom row** (the hints row, 44, [MENU_TAB_ROW_HEIGHT]):
- Its content ends 36 above the bottom ([MENU_BOTTOM_ROW_ROOM]).
- The hints sit at the end side's margin. One on a phone held upright, two sideways.
- The Games tab picks its hints by priority.

**Content under the tabs:**
- Pages with no title line (Consoles, Collections and Tools in List or Minimal; game lists with Page title off) start
  under the tab row.

---

# Part 2. Home (every layout)

Adds to Part 1.

## 2.1 The frame

**The content area covers the whole screen, less the margins** (1.1). The top row and the bottom row are overlays on
it, on solid black with the content fading under them. Each layout has a fixed place where its content starts and fixed
sizes, worked out from the screen alone; no setting moves or resizes them.

Every Home layout and the Games tab share one frame, top to bottom:

| Band | Size | Holds |
|---|---|---|
| Top edge | 12 touch-only, 0 framed ([SCREEN_EDGE], [menuEdge]) | nothing |
| Top row (overlay) | 35 ([HOME_TOP_ROW]) | the tab words, the icons |
| Name line | 24 ([HOME_NAME_H]): the name in its top 20, 4 padding under ([HOME_NAME_PAD]) | the selection's details |
| Gap | 10 ([HOME_NAME_GAP]) | nothing; the selection ring fits in it |
| Content | the rest | the grid, list or carousel |
| Bottom fade | 20 ([HOME_FADE]), where the bottom overlay begins | the content fading into black |
| Bottom row (overlay) | 44 with tools; 36 with only hints; none when empty | pinned tools and button hints |
| Bottom edge | 12 touch-only, 0 framed; 12 on every device when the bottom row is dropped ([HOME_EMPTY_ROW_EDGE]) | nothing |

- The frame is the same on every screen size.
- The name is centred in the top 20 of its line, with 4 of padding under it ([HOME_NAME_PAD]), so it sits nearer the
  tab words than the content. Its text splits its spare line height evenly over and under the letters, so the badge,
  the name and the facts share one centre.

## 2.2 Name line

- Home Grid and Carousel: a kind badge (16 dp icon) and the selected item's name, then its facts (console, play time,
  last played).
- On a small screen, only the badge and the name; the console and the facts are hidden. The Games tab's line does the
  same.

## 2.3 Bottom row: three states

**Tools pinned.** The row is 44 tall ([MENU_TAB_ROW_HEIGHT]).
- The tools sit from the start side's margin: bare icons, no square border, the icon 0.9 of a 32 square
  ([HOME_BAR_SQUARE]), 8 apart.
- The selected tool's ring stays inside the row, even on the screen's edge.
- As many tools as fit beside the hints' room (200 sideways, 110 upright). Past that, the last place shows "+N", which
  opens the Pinned tools sheet.
- The hints, when on, sit at the end side's margin (as on every tab). The tools never push them.

**No tools, hints showing.**
- The hints move to the start side's margin, in line with the tab words above. This is the one place hints leave the
  end side.
- They stay centred on the same 44 line as on every other tab, so they never jump between tabs.
- The content ends 36 above the bottom ([MENU_BOTTOM_ROW_ROOM]), where every other tab's content ends.

**No tools, no hints.**
- The bottom row is dropped.
- The content (and its 20 fade) ends 12 above the screen's bottom on every device, controller or not
  ([HOME_EMPTY_ROW_EDGE]).
- To the eye, this gap matches the space above the tab words.

---

# Part 3. Grid (Home Grid, and the Games tab's grid)

Adds to Parts 1 and 2.

## 3.1 Units and tiles

- A unit grid ([homeUnits]): an even number of square units, 4 at least, 12 apart ([HOME_GAP]).
  - The grid takes the most columns whose unit is still 56 or more ([HOME_MIN_UNIT]).
  - On a body too short for the top block, a row and the bottom row, it adds two columns at a time, down to a 40 unit.
- A game is 2 × 2 units, Continue 4 × 2. The This month and Most played cards come right after Continue.
- Every tile fills its room. The selected one does not grow: a ring marks it, 3 black then 2 accent outside the tile
  ([HOME_RING_OUT] = 5).

## 3.2 Where it starts

- The first row (Continue) starts at top row 35 + name 24 + gap 10 = **69** below the top edge (81 on a touch-only
  device, with the 12 edge). The ring clears the name.

## 3.3 Scrolling

- The first row rests at the top.
- Any later row is centred in the visible room: from the name line's foot (its padding included) to the bottom row's
  top (the screen's bottom less 12 when the bottom row is dropped). So the centred place follows the bottom row's
  state; the rows, tiles and start do not.
- The last row stops with its ring clear of the bottom fade.

## 3.4 Fades

- The top fade (20, from the name line's foot, its padding included) shows only once the grid has scrolled.
- The bottom fade is always there: the content fades out over its last 20 dp, then solid black runs to the screen's
  bottom.
- Rows scroll under both fades.

---

# Still open

- **General, not yet applied everywhere:**
  - The other tabs' content under the tabs (Games List, Consoles, Collections, Tools, the small-screen tab grid) still
    uses the old top. They have not moved up with Home.
  - Whether the bottom row's three states (2.3) become a general rule for every tab.
- Console lists (not tabbed): whether their title and rows line up with the Games tab's.
- Carousel Home has no bottom fade; with no tools, its bottom row is unchecked.
- Tablet: the dock band for the This month and Most played chips; only the tools moved to the bottom row.
- The design system README still says the tab words are at the bottom. It is rewritten when this branch ends.
