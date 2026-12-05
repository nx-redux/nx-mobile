# Reference screens

Screenshots of agreed layouts, one folder per device or emulator, to compare against when the UI changes. Each emulator
window is shown on the Mac at the real device's physical size; default text size. The selected game in game list shots
is Mario Kart - Super Circuit.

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
