# Reference screens

Screenshots of agreed layouts, one folder per device or emulator, to compare against when the UI changes. Each emulator
window is shown on the Mac at the real device's physical size; default text size. The selected game in game list shots
is Mario Kart - Super Circuit. The rules the layouts follow are in [design-rules.md](design-rules.md).

| Folder | Screen |
|---|---|
| `nx_333/` | Small 4:3 handheld: 960×720 px at 360 dpi (427×320 dp) |
| `nx_phone/` | Phone held sideways: 2400×1080 px at 420 dpi (914×411 dp) |
| `nx_nova/` | Retroid Pocket Nova, 4.5" 4:3: 1280×960 px at 320 dpi (640×480 dp) |
| `nx_foldcover/` | Foldable cover screen sideways: 1972×1248 px at 420 dpi (751×475 dp) |

## Game list, Carousel, Portrait art (`game-list-carousel-portrait.webp`)

- **nx_333** (small screen, left-anchored): the cover at the left with the previous game peeking at the left edge, the
  name (up to two lines) and one info line (first genre · year) resting on the side covers, the next games fading at
  the right edge. Title to cover, cover to tabs, details to side covers and tabs to the screen's bottom all about 18 dp.
- **nx_phone** (one info line): the cover centred with neighbours to both edges, the name and one line (genres · year ·
  publisher) under it; the block evenly spaced between the title and the tabs.
- **nx_nova**, **nx_foldcover** (several info lines): the name, then the release, then the genre pills last, so the
  centred lines narrow down; the block centred on the lines the game draws, evenly spaced between title and tabs.

## Game list, Carousel, Square art (`game-list-carousel-square.webp`)

The same layouts as Portrait art with square cards. On nx_333 the square cover is drawn at 0.92 of its room (about
196 dp), centred in the band with even gaps over and under it (about 26 dp), the caption and side cards following it.

## Game list, Carousel, Landscape art (`game-list-carousel-landscape.webp`)

- **nx_333**: a wide card's caption goes under the row, left-aligned at the page inset (one name line, then the first
  genre · year). The cover is large (about 141 dp tall), the previous and next games peek at the edges with fades, and
  title to cover, cover to name and info line to tabs are three even gaps (about 24 dp).
- **nx_phone**, **nx_nova**, **nx_foldcover**: the centred layout with wide cards; the caption is the name, the
  release, then the genre pills; the block evenly spaced between the title and the tabs.

## Game list, Carousel, 2D box art (`game-list-carousel-2d-box.webp`)

Cut-outs: each cover whole at its own shape (a GBA cover is almost square), never cropped into a portrait case, the
row's gaps measured between the covers' drawn edges. On nx_333 the cover sits at the left with the caption beside it,
as with Portrait art; the others step the side covers down as the Portrait row does, the row running past both edges
with fades.

## Game list, Carousel, 3D box art (`game-list-carousel-3d-box.webp`)

Cut-outs with their drop shadow, spaced by their drawn widths. On nx_333 the box sits at the left at 0.88 of a card's
place, the name (two lines) and one info line beside it resting on the side boxes, the next game fading at the right
edge (a game without 3D box art shows the plain case). The others step the side boxes down as the Portrait row does,
the row running past both edges with fades, the caption under the selection.

## Game list, Carousel, Wheel art (`game-list-carousel-wheel.webp`)

The game's logo, the name kept under it. The logo is as wide as a Landscape card on the same screen and sits on the
floor of a logo-shaped slot, so the caption is the row's gap under it whatever the logo's shape.

- **nx_333**: the logo at the page inset (about 298 dp wide, the Landscape card's width), the caption under the row,
  left-aligned, the next logo peeking at the right edge.
- **nx_phone**, **nx_nova**, **nx_foldcover**: the logo centred (about 295 dp wide on the Nova), the side logos
  stepping down and greyed, the caption under it.

## Game list, Carousel, Mix art (`game-list-carousel-mix.webp`)

Mixes written without the mix canvas's clear sides (after Optimize images), so the row's gaps are between the drawn
pictures.

- **nx_333**: as Square art, the Mix at the left at the half width's full size, the name (two lines) and one info line
  beside it resting on the side Mixes, which are a little smaller than a card's side items.
- **nx_phone**, **nx_nova**, **nx_foldcover**: the Mix in its own shape at a Square card's height, the side Mixes
  stepping down and greyed, the caption under it.

## Game list, Minimal (`game-list-minimal.webp`)

Advance Wars selected (the list's first game). The selected game's facts (genre pill · year · publisher) under the
page title; the names as a list, the selected one in the accent and larger, the others outlined and fading toward the
tabs. On nx_333 the Layout icon alone sits at the title's right and long names end in an ellipsis.

## Game list, List, Screenshot art (`game-list-list-screenshot.webp`)

Advance Wars selected (the list's first game). The selected game's facts under the page title; one row per game, the
name alone (the page title names the selected game's console), the selected row on the accent pill; the selected
game's screenshot fills the right side behind the list, dimmed, and the rows fade toward the tabs.

## Game list, List, Mix art (`game-list-list-mix.webp`)

Advance Wars selected. The same rows as with Screenshot art, the list narrowed to leave the right side to the
selected game's Mix, drawn whole beside it, dimmed; a name too long for the narrowed row ends in an ellipsis. The box
takes 38% of the width, 28% on nx_333 so its names reach further.

## Game list, List, 3D box art (`game-list-list-3d-box.webp`)

Advance Wars selected. As with Mix art: the rows narrowed, the selected game's 3D box drawn whole and dimmed in the
box on the right (38% of the width, 28% on nx_333).

## Game list, List, 2D box art (`game-list-list-2d-box.webp`)

Advance Wars selected. As with 3D box art: the selected game's 2D cover drawn whole and dimmed in the box on the
right (38% of the width, 28% on nx_333).

## Game list, List, Wheel art (`game-list-list-wheel.webp`)

Advance Wars selected. The selected game's logo drawn whole and dimmed in the box on the right, centred in its
height (38% of the width, 28% on nx_333).

## Game list, List, no art (`game-list-list-none.webp`)

Advance Wars selected. Plain black behind the rows, the names reaching the full width.

## Game list, Grid, Square art (`game-list-grid-square.webp`)

Advance Wars selected. The selected game's name in the accent as the page title with its position, its console and
facts under it; square tiles, the selected one ringed and in colour, the others greyed, the last row fading toward the
tabs. Three across on nx_333, four on nx_nova, five on nx_foldcover, six on nx_phone.

## Game list, Grid, Landscape art (`game-list-grid-landscape.webp`)

Advance Wars selected. As with Square art, the tiles two squares wide: two across on nx_333 and nx_nova, three on
nx_phone and nx_foldcover, the grid filling the width between the page insets.

## Game list, Carousel Vertical left, Mix art (`game-list-carousel-vertical-left-mix.webp`)

Mario Kart - Super Circuit selected. The Mixes stacked on the left over the selected game's picture (none here: the
plain background), the previous and next games greyed above and below and fading at the edges; the caption (name,
genre pills, year · publisher) to the right of the selection. Each picture is placed by its drawn height, so the
neighbours are the stack's gap from the selected Mix.

## Game list, Carousel Vertical left, Square art (`game-list-carousel-vertical-left-square.webp`)

Mario Kart - Super Circuit selected. Square cards stacked on the left, the selected one large and in colour, the
previous and next smaller, greyed and cut by the top and bottom edges; the caption (name, genre pills, year ·
publisher) to the right of the selection, centred on it.

## Game list, Carousel Vertical left, Landscape art (`game-list-carousel-vertical-left-landscape.webp`)

Mario Kart - Super Circuit selected. Wide cards stacked on the left, the selected one large and in colour, the
previous and next smaller and greyed; the caption to the right of the selection, centred on it (the name on two lines
on nx_333 and nx_nova, where the wide card leaves it less room).

## Game list, Carousel Vertical left, Portrait art (`game-list-carousel-vertical-left-portrait.webp`)

Mario Kart - Super Circuit selected. Tall cards stacked on the left, the selected one large and in colour, the
previous and next smaller, greyed and cut by the top and bottom edges; the caption to the right of the selection,
centred on it, the name on one line.

## Game list, Carousel Vertical left, 3D box art (`game-list-carousel-vertical-left-3d-box.webp`)

Mario Kart - Super Circuit selected. 3D boxes stacked on the left, each placed by its drawn height, the previous and
next smaller, greyed and cut by the top and bottom edges; the caption to the right of the selection, centred on it
(the name on two lines on nx_333).

## Game list, Carousel Vertical left, 2D box art (`game-list-carousel-vertical-left-2d-box.webp`)

Mario Kart - Super Circuit selected. Each cover whole at its own shape (a GBA cover almost square), placed by its
drawn height, the previous and next smaller and greyed; the caption to the right of the selection, centred on it (the
name on two lines on nx_333).

## Game list, Carousel Vertical left, Wheel art (`game-list-carousel-vertical-left-wheel.webp`)

Mario Kart - Super Circuit selected. Logos stacked on the left in a logo-shaped slot as wide as the Landscape card's
in this stack (about 310 dp on nx_nova), each centred in it and placed by its drawn height; the selected one in colour
beside its caption, which starts past it (the name on two lines on nx_333 and nx_nova), the others smaller and greyed.
A logo's own clear margin can make its gap look a little larger.

## Game list, Carousel Vertical right (`game-list-carousel-vertical-right-<art>.webp`)

Mario Kart - Super Circuit selected. Vertical left mirrored: the stack on the right, the caption to its left,
right-aligned, ending the caption gap before the stack. One file per art type.

## Consoles, Carousel horizontal (`consoles-carousel-horizontal.webp`)

Nintendo 3DS selected (its count line reads "3DS Download Play": no games, Download Play kept). The console logos in a
row, the selected one in the accent over its controller, the others grey with their game counts, the row running past
both edges; the title row holds only the icons. On nx_333 (Android selected) the row is at 85% and only the Layout
icon shows.

## Consoles, Carousel vertical (`consoles-carousel-vertical.webp`)

Nintendo 3DS selected. The console logos stacked down the middle, the selected one in the accent over its controller,
the others grey with their counts, fading at the top and bottom edges. On nx_333 the stack is at 85%, as its
horizontal row, and only the Layout icon shows.

## Consoles, Minimal (`consoles-minimal.webp`)

Game Boy Advance selected, with a game on every console the emulators run (14 or 15 consoles). The console names as a
list, the selected one larger and in the accent, the others outlined; no title, so the names run on up past the
icons' row and fade at the page's top (the selection where it is with the title's room), and at the tabs. The icons
alone at the top right over a dark band (the Layout icon alone on nx_333).

## Consoles, List (`consoles-list.webp`)

Nintendo ES selected. One row per console, the selected one on the accent pill, the selected console's controller
dimmed on the right. No title: the rows rest where a titled list's do (the selection on the Games tab's lines), the
rows above them reaching up by whole rows to the page's top, the top row under the scroll fade as the bottom one is.

## Consoles, Grid (`consoles-grid.webp`)

The console logos on tiles, the selected one's logo in the accent, its name and game count at the top left (Android on
nx_333, Arcade on the others). The first row starts on Home's line, with the same room from the header's text to the
tiles as from the tiles to the tab words. nx_333 (small screen) lays them out as the Games tab's Landscape Grid: two
across, the third row peeking under the fade. Three across on nx_nova, four on nx_foldcover, five on nx_phone.
