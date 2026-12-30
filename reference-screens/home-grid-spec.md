# Home Grid proposal: Mode U / U5 (Unified Section)

**As built.** [design-rules.md](design-rules.md) 3.0 has the rules now. What was built differs from the proposal and its
boards below in these:

- Small screens (`nx_333`): square tiles, one whole row with the next showing under it, not two rows of low tiles.
- This month keeps its day grid behind the time, on the handheld card and the tablet's chip.
- After Playing adds the 2 games played before Continue (after This month) and 3 suggestions of games not played (after
  the pinned games, Layouts → Home → Game suggestions). The pinned tools come after the suggestions.
- Browse all games opens the Games tab.

Finalized Home Grid design specification as agreed on 2026-12-30. All layout sizes are
in dp (typography in sp). Where a rule maps to an existing constant or role in the codebase, it is named in brackets.

This proposal builds on the general system rules in [design-rules.md](design-rules.md) and [../DESIGN.md](../DESIGN.md).
Both documents remain unchanged while describing currently shipped code; Part 2 below lists every exact delta this
proposal introduces for Home Grid.

---

## Part 1. Alignment with DESIGN.md and design-rules.md (Invariants Preserved)

**Margins (`design-rules.md §1.1`, `DESIGN.md §Layout`).**
- **Framed** (controller connected or pad skin showing): 5 dp screen frame ([FRAMED_SCREEN_EDGE]), 20 dp side inset
  ([PAGE_INSET_FRAMED]). Physical gaming handheld bezels already supply the dark outer frame merging into `#000000`, so
  the header, grid, and bottom hints stay locked flush to `20 dp`.
- **Touch-only** (upright phone or tablet with no controller/skin): 12 dp screen frame ([SCREEN_EDGE]), 27 dp side inset
  ([PAGE_INSET_TOUCH]).
- Only the outer selection ring ([HOME_RING_OUT] = 5 dp) passes the side inset. A deeper camera cutout still wins
  ([pageInsetSide]).

**Colors, One Ink, One Lit Mark, and Tile Frame (`DESIGN.md §Colors`, `design-rules.md §1.1`).**
- Pure `#000000` ground; `#D8D8D8` ink at its fixed alphas (never `#FFFFFF`); `#999999` hint grey; `#121212` picture
  fallback ground ([nxTileGround]); `#000000` ground for text, stat, and tool cards.
- Selection uses `LocalNxColors.current.accent` (default Pill White `#E4E4E7`; reference boards below are captured with
  the Teal `#2DD4BF` player preset).
- Every tile uses `[nxTileFrame]`: 8 dp corner ([NX_TILE_RADIUS]), 1 dp hairline of ink at 14% ([NX_TILE_HAIRLINE],
  [NX_TILE_HAIRLINE_ALPHA]) dropped on the selected tile, outer selection ring of 3 dp ground ([NX_TILE_RING_GAP]) plus
  2 dp accent ([NX_TILE_RING_WIDTH]), and no gradients inside tiles.
- `[LocalUnselectedArt]` (`Greyscale` as the reference look, matching `reference-screens/`) greys game art only—never
  tools, text cards, or stats ([unselectedGreys]).

**Typography — The Ask-a-Role Rule (`DESIGN.md §Typography`, `design-rules.md §2.1`).**
Every Home Grid string maps to an existing `NxTextSizes` role in `MiSans Semibold` (zero ad-hoc font sizes):

| Element | Role (`NxTextSizes`) | Size | Notes |
|---|---|---|---|
| Handheld / phone top title | `[NxTextSizes.selectionName(smallScreen)]` | `18 sp` (`16 sp` under `360 dp` tall `[SMALL_SCREEN_MAX_H]`) | Accent colour |
| Tablet / Fold (`TV` face) title | `[NxTextSizes.selectionNameDisplay]` | `40 sp` (`46 sp` line) | Accent colour, max 2 lines |
| Selection facts / reason line | `[NxTextSizes.selectionFacts(small)]` | `13 sp` (`12 sp` under `360 dp` tall `[nxSelectionBlockFacts]`) | Hint grey `#999999` |
| Tablet synopsis | `[NxTextSizes.selectionSynopsis]` | `13 sp` (`1.35×` line `[selectionSynopsisLine]`) | `60%` width landscape / `80%` upright |
| `This month` figure & `TV` stat values | `[NxTextSizes.cardFigure(small)]` | `24 sp` (`18 sp` on `< 150 dp` narrow or landscape card) | Ink `#D8D8D8` |
| Action card titles & `HomeDock` chip titles | `[NxTextSizes.cardTitle(small)]` | `16 sp` (`14 sp` on `< 150 dp` narrow or landscape card) | Ink `#D8D8D8` |
| Card top labels / subtitles & `TV` stat captions | `[NxTextSizes.cardSmall]` | `12 sp` (`1 sp` letter-spacing on uppercase `TV` labels) | Hint grey `#999999` |
| Bottom hint words | `[NxTextSizes.hint]` | `10.8 sp` (`60%` of `18 dp` glyph) | Pinned, hint grey |

---

## Part 2. Delta vs. Current `design-rules.md` (`2026-12-08`)

Mode U / U5 introduces five targeted refinements to Home Grid (Parts 2–3 of `design-rules.md`) while keeping Part 1
general rules intact:

| Area | Current `design-rules.md` | Mode U / U5 Home Grid Proposal |
|---|---|---|
| **Home Top Block** (`§1.2`, `§2.1`, `§2.2`) | `35 dp` 5-tab word row (`HOME · GAMES · CONSOLES · COLLECTIONS · TOOLS`) + `24/40 dp` Name Line + `10 dp` `[HOME_NAME_GAP]`. | Drops the `35 dp` 5-tab bar on Home Grid (`topRow = false`). Single two-line top block (`selectionName` over `selectionFacts` at start inset; utility icons at `38%` ink flush end, collapsing to `Layout` only on `< 360 dp` tall or upright phone via `[topIconsLayoutOnly]`, optically flush via `[TOP_ICON_INSET]`). Library browsing moves into the grid's `Browse all games` card/bar and `Search` / `Recent`. |
| **Vertical Placement & Sky** (`§3.1`, `§3.2`) | Row 1 always pinned `10 dp` below the Name Line (`y = 69 dp` / `85 dp`), leaving excess slack or half-sliced rows at the bottom. | **Gestalt Unified Section:** keeps internal gaps tight (`10 dp` on compact `< 360 dp`-tall `nx_333`; `[HOME_GAP] = 12 dp` everywhere else) and vertically centres the whole-row block between the header foot and bottom row top, creating `29–72 dp` of open `#000000` vertical sky (`2.6×–9.1×` sky-to-gap ratio). |
| **Column Counts & Units** (`§3.1`) | Even half-units with `[HOME_MIN_UNIT] = 56 dp` (dropping portrait phone to 2 games across), `40 dp` short-screen fallback, and fixed `[HOME_TV_COLS] = 12` on `TV` face. | **nx_333** (`427×320`): 3 game cols (`6` units), `122/123 × 84` landscape tiles (`255 × 84` `2×1` hero), `10 dp` gap. **Nova 4:3** (`640×480`): 4 game cols (`8` units, `141` tile, `294` hero). **16:9 Mode U5** (`854×480`): 5 game cols (`10` units, `153.2` tile, `318.4` hero). **Upright Portrait Phone** (`411×890`): **3-Col Mode U** (`6` units, `unit = 49.5`, `111` tile, `234` hero; lowers upright portrait min half-unit from `56` to `48`). **TV Face**: adaptive `10` / `14` / `8` half-units (`5` / `7` / `4` game cols on Fold / Landscape Tablet / Portrait Tablet) instead of fixed `12`. |
| **First Run & Cards** (`§2.4`, `§3.1`) | First run shows text `[HomeWelcomeCard]` (`"80 games ready"`); After Playing includes `Most played`, a 7×5 dot-matrix heatmap inside `[HomeMonthCard]`, and `[HomeToolsGroup]` before pinned games. | **First Run** opens directly on a playable `2×2` (`2×1` on `nx_333`) starter hero cover + starter picks + `Show others` (swap picks) + `Browse all`—zero `"Try this"` overlays on cover art. **After Playing** drops `Most played`, simplifies handheld/phone `[HomeMonthCard]` to pure typography (no dot-matrix heatmap), and places `[HomeToolsGroup]` (`2×2` quad) + `Browse all games` at the end of the pinned grid. On `TV` face, `[HomeDock]` pairs left `56 dp` tool squares (`+N` overflow on upright tablet) with right `This month` + `Browse all games` `268 × 56 dp` chips, leaving the middle grid 100% pure game covers. |
| **Scrolling & Fades** (`§3.3`, `§3.4`) | Standard `20 dp` smoothstep fade into `90%` `[MENU_TOP_ROW_ALPHA]` ground; scrolling can leave rows or the `2×2` hero half-cut at rest. | **Whole-Row Stepping + Symmetrical Heavy Scroll-Fade:** vertical scroll steps cleanly by whole row blocks (never slicing the `2×2` hero or active rows). When off-screen rows exist above or below, the adjacent row continues at its natural `10–12 dp` pitch under a deeper dithered smoothstep scrim (`0% → 62% → 90% → 96% → 100%` `#000000`), starting strictly outside `[HOME_RING_OUT]` (`5 dp`). Zero text scroll labels. |

---

## Part 3. Complete Viewport & Geometry Table (`dp`)

Note that for square game tiles of width `2 * unit + gap`, `N` game columns of `(W - (N - 1) * gap) / N` are algebraically
identical to `2N` half-units in `[homeUnits]`, allowing `[HomeToolsGroup]` (`2×2` quad) to subdivide a game slot cleanly
using the same `[HOME_GAP]`.

| Device / Surface | Viewport (`dp`) | Edge Inset | Half-Units (`cols`) & Game Grid | Tile (`dp`) | Hero (`dp`) | Internal Gap | Top / Bottom Sky (`dp`) | Sky : Gap Ratio |
|---|---|---|---|---|---|---|---|---|
| `nx_333` (Framed) | `427 × 320` | `20` | `6` (`3` cols, landscape rows) | `122/123 × 84` | `255 × 84` (`2×1`) | `10` | `29 / 33` *(y = 77..255)* | `3.1×` |
| `Nova 4:3` (Framed) | `640 × 480` | `20` | `8` (`4` cols, `unit = 64.5`) | `141 × 141` | `294 × 294` (`2×2`) | `12` | `37 / 48` *(y = 100..394)* | `3.5×` |
| `16:9` **Mode U5** (Framed) | `854 × 480` | `20` | `10` (`5` cols, `unit = 70.6`) | `153.2 × 153.2` | `318.4 × 318.4` (`2×2`) | `12` | `29 / 33.6` *(y = 92..410.4)* | `2.6×` |
| Portrait Phone **3-Col** (Touch) | `411 × 890` | `27` | `6` (`3` cols, `unit = 49.5`) | `111 × 111` | `234 × 234` (`2×2`) | `12` | `87 / 131` *(5 rows, y = 156..759; First Run 3 rows y = 240..597)* | `9.1×` |
| Unfolded Fold (`TV` Face) | `832 × 696` | `27` | `10` (`5` cols, `unit = 67`) | `146 × 146` | `304 × 304` (`2×2`) | `12` | `34 / 34` *(between Details & Dock, y = 282..586)* | `2.8×` |
| Tab S10 FE Landscape (`TV`) | `1152 × 720` | `27` | `14` (`7` cols, `unit = 67.3`) | `146.6 × 146.6` | `305.1 × 305.1` (`2×2`) | `12` | `47 / 48` *(between Details & Dock, y = 291..596)* | `4.0×` |
| Tab S10 FE Portrait (`TV`) | `720 × 1152` | `27` | `8` (`4` cols, `unit = 72.8`) | `157.5 × 157.5` | `327 × 327` (`2×2`) | `12` | `72 / 72` *(4×4 square block, y = 338..1004)* | `6.0×` |

---

## Part 4. Symmetrical Top & Bottom Heavy Scroll-Fade State Matrix

Built on `[drawDitheredVerticalGradient]` and `[smoothFadeStops]` (`design-rules.md §1.1, §3.4`), the overlay scrim runs
from `0%` (strictly outside the `5 dp` `[HOME_RING_OUT]` reach of the active unit) → `62%` black at the adjacent
off-screen row's inner edge → `90%` (`[MENU_TOP_ROW_ALPHA]`) across the header or hints band → `96%` → `100%` `#000000`
at the screen's top/bottom bezel seam.

| Scroll State | Top Edge (`0 .. y0`) | Bottom Edge (`y_last .. H`) |
|---|---|---|
| **First Run / 1-Page Fit** | Pure `#000000` sky (no fade) | Pure `#000000` sky (no fade) |
| **Top of List (`After Playing`)** | Pure `#000000` sky (no fade) | **Bottom Heavy Fade** over `Row 3` (or `Row 6` on portrait phone) |
| **Mid-Scroll (tall library)** | **Top Heavy Fade** over previous row under header | **Bottom Heavy Fade** over next row under bottom row area |
| **Scrolled to End** | **Top Heavy Fade** over previous row under header | Pure `#000000` sky (no fade) |

- **Hidden bottom row & touch-only (`Layouts → Button hints → Hide` or `noBar = true`):** Because the scroll affordance
  is purely spatial with zero text labels, hiding controller hints or disconnecting a controller requires no fallback
  copy—the bottom heavy fade melts cleanly to `#000000` at the bottom bezel in every mode.
- **`TV` Face (Fold & Tablet):** When `gridRows > visibleRows`, the same symmetrical heavy fade runs inside the grid
  clip between `TvDetailsBlock` (`solidTop = true`) and `[HomeDock]` (`homeDockTop(u) - HOME_STRIP_MARGIN`).

---

## Part 5. Visual Reference Boards

### Handhelds (`nx_333`, `Nova 4:3`, `16:9` Mode U5 — Symmetrical Bottom & Top Heavy Fades)

![Handhelds Mode U / U5](home-grid-proposal/handhelds.webp)

### Upright Portrait Phone — 3-Col Mode U (`411 × 890 dp`, Touch-Only `27 dp`)

![Upright Portrait Phone 3-Col Mode U](home-grid-proposal/portrait-phone.webp)

### Unfolded Fold & Tablet (`TV` Face: `TvDetailsBlock` + Mode U Grid + `HomeDock`)

![Tablet and Unfolded Fold Mode U](home-grid-proposal/tablets-fold.webp)

---

## Part 6. Compose Implementation Touchpoints

When implementing Mode U / U5 in `shared/src/commonMain/kotlin/com/nxredux/mobile/ui/`:

- **`layouts/HomeUnits.kt`**: Column rules (`6` half-units landscape on `< 360 dp` tall `nx_333` with `10 dp` gap; `8` on
  `Nova 4:3`; `10` on `16:9` Mode U5; `6` on upright portrait phone with `48 dp` min half-unit; adaptive `10 / 14 / 8`
  half-units on `TV` face) and vertical whole-row centring math between header foot and bottom row top.
- **`layouts/HomeGridScreen.kt` & `layouts/HomeToolsStrip.kt`**: Whole-row viewport paging (stepping past the `2×2` hero
  without slicing active rows), symmetrical top & bottom heavy dithered scroll fades (`0% → 62% → 90% → 96% → 100%`
  `#000000`, starting past `[HOME_RING_OUT]`), and `TV` `[HomeDock]` with `This month` + `Browse all games` chips.
- **`MainMenuScreen.kt`, `games/HomeTopBlock.kt`, & `components/TopIcons.kt`**: Drop the 5-tab word row on Home Grid
  (`topRow = false`), two-line `selectionName` / `selectionFacts` header flush start, utility icons flush end with
  `[TOP_ICON_INSET]` optical alignment.
- **`games/HomeCards.kt`**: Playable starter hero + `Show others` + `Browse all games` cards for First Run; typography-only
  `HomeMonthCard` (no dot-matrix heatmap on handheld/phone); drop `Most played` card; move `[HomeToolsGroup]` (`2×2`)
  and `Browse all games` bar to the end of the pinned grid.
