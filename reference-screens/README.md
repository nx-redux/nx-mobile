# Reference screens

Screenshots of agreed layouts, one folder per device or emulator, to compare against when the UI changes. Each emulator
window is shown on the Mac at the real device's physical size; Android's default font size; Appearance → Unselected art
Greyscale, so the unselected items read grey. The rules the layouts follow are in [design-rules.md](design-rules.md).

The `nx_nova/` shots are also onboarding's layout pictures, bundled at 640×480 as
`shared/src/commonMain/composeResources/drawable/layout_ref_<name>.webp` (hyphens as underscores). After replacing a
shot, convert it again: `dwebp <shot> -o t.png && cwebp -q 80 -resize 640 480 t.png -o layout_ref_<name>.webp`.

| Folder | Screen |
|---|---|
| `nx_333/` | Small 4:3 handheld: 960×720 px at 360 dpi (427×320 dp) |
| `nx_phone/` | Phone held sideways: 2400×1080 px at 420 dpi (914×411 dp) |
| `nx_nova/` | Retroid Pocket Nova, 4.5" 4:3: 1280×960 px at 320 dpi (640×480 dp) |
| `nx_foldcover/` | Foldable cover screen sideways: 1972×1248 px at 420 dpi (751×475 dp) |

Every page has Home's frame: a top row (the tab words, or a game list's title) on its 90% ground, a bottom row with the
button hints from the start side, and the content between them. The game list shots are the Game Boy Advance console's
own list: its top row reads "Game Boy Advance" and the selected game's place ("20 / 28"), the page's icons at the end,
and its hints are Options, Netplay, Details and Open.

## Game list, Carousel (`game-list-carousel-<art>.webp`)

Mario Kart - Super Circuit selected. One file per Art type: `portrait`, `square`, `landscape` (cards), `2d-box`,
`3d-box`, `wheel`, `mix` (cut-outs), Backdrop on: the game's picture behind the whole page, under the rows' ground.

- The caption under the selection: the name in the accent, then one stats row, the Grid name line's (the play time,
  else achievements, else the genre pills · year · publisher). The Games tab adds the console in grey over the name.
- **nx_phone**, **nx_nova**, **nx_foldcover**: the selection centred, the neighbours greyed, stepping down and running
  past both edges with fades; the block centred between the top row and the bottom row.
- **nx_333** (small screen, left-anchored): beside a tall card (Portrait, Square, 2D and 3D box, Mix) the card sits at
  the left and the caption (the name on up to two lines, then the stats row) rests on the side cards; under a wide one
  (Landscape, Wheel) the caption goes under the row, left-aligned. The card is centred between the tab words and the
  hints.

## Game list, Carousel Vertical left and right (`game-list-carousel-vertical-<left|right>-<art>.webp`)

Mario Kart - Super Circuit selected. The items stood on end on the left (or the right), the selected one large and in
colour, the previous and next smaller, greyed and cut by the rows; the caption (name, then the stats row) beside the
selection and centred on it, right-aligned on the right. One file per Art type.

## Game list, Minimal (`game-list-minimal.webp`)

Advance Wars selected (the list's first game). The names alone right under the top row, the selected one larger and in
the accent, the others outlined and fading on down to the bottom row. No facts line: Minimal stays simple.

## Game list, List (`game-list-list-<art>.webp`)

Advance Wars selected. One row per game right under the top row, the selected row on the accent pill, the rows fading at
the bottom row. By List art: `screenshot` the selected game's picture behind the page, dimmed; `mix`, `3d-box`,
`2d-box`, `wheel` its picture whole in a box on the right (38% of the width, 28% on nx_333), the rows narrowed beside
it; `none` plain black.

## Game list, Grid (`game-list-grid-<square|landscape>.webp`)

Advance Wars selected. The name line under the top row, on two lines: the name in the accent and its place ("1 / 22"),
then the stats row. The selected tile ringed and in colour, the others greyed, the last row fading at the bottom row.
Landscape art makes the tiles two squares wide.

## Consoles (`consoles-<layout>.webp`)

The tab words on the top row (Consoles lit), the page's icons at the end; A Open in the bottom row (Recent and Search
there too where the icons are not shown).

- `carousel-horizontal`, `carousel-vertical`: Nintendo 3DS selected ("3DS Download Play": no games, Download Play
  kept). The logos in a row (or stood on end), the selected one in the accent over its controller, the others grey with
  their counts, centred between the tab words and the hints.
- `minimal`: Game Boy Advance selected. The names right under the top row, the selected one larger and in the accent.
- `list`: Nintendo ES selected. One row per console, the selected one on the accent pill, its controller dimmed on the
  right.
- `grid`: Arcade selected. The name line ("Arcade · 1 game") under the top row, the logos on two-square tiles, the
  selected one ringed and in the accent.

## Home (`home-<layout>.webp`, nx_nova)

A first run's Home (no game played yet): the welcome card, 76 games ready, "Pick a game" and the New and Not started
shelves. The tab words on the top row (Home lit), the page's icons at the end. `list`, `grid`, `minimal`,
`carousel-horizontal`, and `carousel-vertical-left` / `-right` (the Carousel stood on end on either side).

## Collections (`collections-<layout>.webp`, nx_nova)

Nine collections (Castlevania to The Legend of Zelda), Castlevania selected; Options and Open in the bottom row.
`list`, `grid`, `carousel` (Collections' Carousel does not turn), `minimal`.

## Tools (`tools-<layout>.webp`, nx_nova)

App Drawer selected; Options and Open in the bottom row. `list`, `grid`, `carousel` (no turn), `minimal`.
