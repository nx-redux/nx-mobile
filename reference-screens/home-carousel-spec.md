# Home Carousel proposal: Tabless, Symmetrical Vignettes & Unified Order

Finalized Home Carousel design specification as agreed on 2026-12-31, awaiting Compose implementation. All layout sizes
are in dp (typography in sp). Where a rule maps to an existing constant or role in the codebase, it is named in
brackets.

This proposal builds on the general system rules in [design-rules.md](design-rules.md), the sibling Home Grid spec in
[home-grid-spec.md](home-grid-spec.md), and [../DESIGN.md](../DESIGN.md). Both `design-rules.md` and `DESIGN.md` remain
unchanged while describing currently shipped code; Part 2 below lists every exact delta this proposal introduces for
Home Carousel.

---

## Part 1. Alignment with DESIGN.md and design-rules.md (Invariants Preserved)

**Margins & Screen Frame (`design-rules.md §1.1`, `DESIGN.md §Layout`).**
- **Framed** (controller connected or pad skin showing): 5 dp `#000000` outer frame ([FRAMED_SCREEN_EDGE]) with a 16 dp
  rounded inner viewport ([SCREEN_EDGE_CORNER]), 20 dp side inset ([PAGE_INSET_FRAMED]). Physical gaming handheld bezels
  supply the dark outer border merging into `#000000`, so the utility icons, left-anchored cards, and bottom hints stay
  locked to `20 dp`.
- **Touch-only** (upright phone or tablet / unfolded Fold with no controller or pad skin): 12 dp screen edge
  ([SCREEN_EDGE]), 27 dp side inset ([PAGE_INSET_TOUCH]).
- A deeper hardware camera cutout still wins ([pageInsetSide]).

**Colors, Backdrop, Card Framing, and Unselected Art (`DESIGN.md §Colors`, `design-rules.md §1.1, §1.2, §2.4`).**
- Pure `#000000` ground; `#D8D8D8` ink at its fixed alphas (never `#FFFFFF`); `#999999` hint grey.
- **Backdrop (`[NxAmbientBackdrop]`):** Game screenshot rendered behind the full viewport at `[BACKDROP_OPACITY] = 0.15f`
  over `#000000` when a game is focused; crossfades to pure `#000000` whenever a non-game card (`All games`, `Pinned
  apps/tools`, `This month`, `Show others`) holds focus.
- **Card Framing (`[LocalHomeRing]`):** Carousel stat and action cards (`[HomeAllGamesCard]`, `[HomeMonthCard]`,
  `[MainRow.ShowOthers]`) draw with `LocalHomeRing = false`—center scale plus the 1 dp hairline frame ([nxTileFrame])
  marks selection without an outer accent ring. Inside `[HomeToolsGroup]` (`2×2` pinned apps/tools), `LocalHomeRing` is
  overridden to `true` so the focused individual tool square wears the outer accent ring (`design-rules.md §2.4`).
- `[LocalUnselectedArt]` (`Row focus` / `Greyscale`) dims or greys unselected game art only—never tools, text cards, or
  stats ([unselectedGreys]).
- Selection text and accents use `LocalNxColors.current.accent` (default Pill White `#E4E4E7`; reference boards below
  are rendered with the Teal `#2DD4BF` player preset).

**Typography — The Ask-a-Role Rule (`DESIGN.md §Typography`, `design-rules.md §2.1`).**
Every Home Carousel string maps to an existing `NxTextSizes` role in `MiSans Semibold` (zero ad-hoc sizes):

| Element | Role (`NxTextSizes` / Component) | Size | Notes |
|---|---|---|---|
| Handheld / phone selection title | `[NxTextSizes.selectionName(smallScreen)]` | `18 sp` (`16 sp` under `360 dp` tall `[SMALL_SCREEN_MAX_H]`) | Accent colour |
| Tablet / Fold (`TV` face) title | `[NxTextSizes.selectionNameDisplay]` | `40 sp` (`46 sp` line) | Accent colour, max 2 lines |
| Selection console, reason, facts, trophy & time rows | `[NxTextSizes.selectionFacts]` / `[nxSelectionBlockFacts]` | `13 sp` (`12 sp` in compact `nx_333` blocks) | Hint grey `#999999`; inline `12 dp` trophy/clock icons |
| Game synopsis (Vertical, Portrait Horizontal, `TV` face) | `[NxTextSizes.selectionSynopsis]` | `13 sp` (`1.35×` line `[selectionSynopsisLine]`) | Hint grey `#999999` |
| Name badge & genre tags | `[NxTagPill]` (`NAME_BADGE`, `GENRE`) | Sized to row (`[nxTagSize]`) | `NAME_BADGE` outlined in accent; `GENRE` solid `#D8D8D8` pill with `#181818` ink |
| `All games` count, `This month` figure & `TV` stat values | `[NxTextSizes.cardFigure(small)]` | `24 sp` (`18 sp` on `< 150 dp` narrow or landscape card) | Ink `#D8D8D8` |
| `Show others` & `HomeDock` chip titles | `[NxTextSizes.cardTitle(small)]` | `16 sp` (`14 sp` on `< 150 dp` narrow or landscape card) | Ink `#D8D8D8` |
| Card top labels / subtitles & `TV` stat captions | `[NxTextSizes.cardSmall]` | `12 sp` (`1 sp` letter-spacing on uppercase `TV` labels) | Hint grey `#999999` |
| Bottom hint words | `[NxTextSizes.hint]` | `10.8 sp` (`60%` of `18 dp` glyph) | Pinned, hint grey |

**Preserved Game Details Arrangement (`[StackCaption]` & `[NxBackdrop]`).**
The existing game details hierarchy is kept verbatim in every orientation:
- **Vertical Carousel (`[StackCaption]`, `NxStack.kt`):** Retains all three groups separated by `[CAPTION_SYNOPSIS_GAP]`
  (`14 dp`):
  1. **Head** (`[STACK_CAPTION_GAP]` between rows): `Console · Reason` over-line (`Game Boy · Continue playing`),
     `Title` + `[NAME_BADGE]` pill (`Alleyway [Hack]`), and `[GENRE]` solid pills + `· Year · Publisher` (`[Action]
     [Breakout games] · 1989 · Nintendo`).
  2. **Synopsis:** up to `[CAPTION_SYNOPSIS_MAX] = 5` lines sideways and `[SYNOPSIS_MAX_LINES] = 10` lines upright (when
     at least `[SYNOPSIS_MIN_LINES] = 3` lines fit).
  3. **Tail:** `[Trophy] unlocked of total · Next: goal` (fitted via `[fitCaptionRows]`, splitting `Next:` onto its own
     line when narrow) and `[Clock] duration · last played`.
  - Mirrors cleanly between `VerticalListAlignment.LEFT` (default: stack left, left-aligned caption right) and
    `VerticalListAlignment.RIGHT` (stack right, right-aligned caption left; icons stay to the left of their text).
  - On `< 360 dp` tall `nx_333` (`smallScreen = true`), collapses cleanly via `[smallStackCaptionParts]` to console,
    title + badge, first genre + year, and play time with no synopsis.
  - On upright portrait phone (`width = 185 dp < [STACK_FACTS_ROW_MIN] = 240 dp`), sets `wide = false` so console,
    reason, genre pills, and year/publisher stack cleanly onto separate rows above the full synopsis and split `Next:`
    row.
- **Horizontal Carousel (`[NxBackdrop]` / `[NxCarousel]`):** Retains the 3-line centered caption (`Console` / `Title` /
  `[homeCaptionLine]`; non-game cards omit the console over-line), adds up to 5 centered synopsis lines via
  `[gameSynopsisLines]` on tall upright portrait screens (`411 × 890 dp`), and anchors the selected box on the left via
  `[LeftCutOutRow]` / `[leftCarouselPlace]` below `[CAROUSEL_LEFT_BOX_MAX] = 260 dp` (`nx_333`).

---

## Part 2. Delta vs. Current `design-rules.md` (`2026-12-08`)

This proposal introduces four targeted refinements to Home Carousel (Parts 2 of `design-rules.md`) while keeping Part 1
general rules and existing caption/geometry systems intact:

| Area | Current `design-rules.md` | Home Carousel Proposal |
|---|---|---|
| **Home Top Edge & Tabs** (`§1.2`, `§2.1`, `§2.2`) | `35 dp` 5-tab word row (`HOME · GAMES · CONSOLES · COLLECTIONS · APPS`) on `50%` (`[BACKDROP_ROW_ALPHA]`) or `90%` (`[MENU_TOP_ROW_ALPHA]`) ground. | Drops the `35 dp` 5-tab bar on Home Carousel (`topRow = false`), matching [home-grid-spec.md](home-grid-spec.md). Utility icons (`Recent`, `Search`, `Layout`, `Details`) float at `20 dp` / `27 dp` end inset (`[topIconsLayoutOnly]` collapses to `Layout` only on `< 360 dp` tall or upright portrait phone; `Details (i)` is omitted when a non-game card is focused). In tabless Vertical Home Carousel, `LEFT / RIGHT` past `[HomeToolsGroup]` no longer switches main-menu tabs. |
| **Top & Bottom Vignettes** (`§2.1`, `§2.3`, `[CarouselGrounds]`) | Hard `35 / 44 dp` opaque black bar rectangles (`50%` over Backdrop, `90%` otherwise) creating visible horizontal seams across the Backdrop artwork. | Replaces both top and bottom hard bar rectangles with **symmetrical seamless eased edge vignettes** (`[nxEasedFade]` / `[easedFadeAlpha]`, `~78%` `#000000` at the outer edge easing with zero slope to `0%` over `~44–48 dp` on `nx_333`, `~58–62 dp` on `480 dp` handhelds, `~72 dp` on `890 dp` portrait phone). Removes both letterbox seams while keeping bright top-edge HUD pixels subdued behind top icons and bottom hints legible. |
| **Unified Item Order & First Run** (`§2.2`, `§2.4`, `[homeRows]`) | `All games`, `Most played`, `This month`, `Pinned tools`, `Continue`, `Other games`; First Run shows non-playable `[HomeWelcomeCard]` (`"76 games ready"`) with no `All games` card. | Drops `Most played` (`[MainRow.MostPlayedCard]`, matching Home Grid) and locks **one unified order across both Horizontal (left-to-right) and Vertical (top-to-bottom)**: **`[0] All games`** (`[HomeAllGamesCard]` 2×2 mosaic) → **`[1] Pinned apps/tools`** (`[HomeToolsGroup]` 2×2) → **`[2] This month`** (`[HomeMonthCard]` 7×5 activity grid, after first play) → **`[3] Continue`** (`[homeInitialIndex]` initial focus) → **`[4+] Other games`** (`recents`, `pins`, `tries`). `This month` sits directly adjacent (`d = -1`) to `Continue`, with `Pinned apps/tools` between `All games` and `This month`. On **First Run** (`This month` absent), `All games` and `Pinned apps/tools` precede a playable starter pick (`[Home.picks]`, `"Try this one"`), followed by remaining starter picks and `Show others` (`[MainRow.ShowOthers]`). On **`TV` Face**, `Pinned apps/tools`, `This month`, and `All games` sit permanently in `[HomeDock]`, leaving `[tvCarouselBox]` 100% pure game boxes (`[homeBalanced]` around `Continue`). |
| **Leading Primary `A` Hint** (`§1.2`, `§2.3`) | Bottom hints show `OPTIONS · NETPLAY · DETAILS` without leading `A`. | When controller hints are shown, leads with the primary `A` action—`A RESUME` (played game), `A PLAY` (unplayed game), or `A OPEN` (non-game card)—matching Home Grid. |

---

## Part 3. Complete Form-Factor & Geometry Table (`dp`)

| Device / Surface | Viewport (`dp`) | Edge / Inset | Top Icons | Horizontal Mode | Vertical Mode |
|---|---|---|---|---|---|
| `nx_333` (Framed, `smallScreen`) | `427 × 320` | `5 / 20` | `Layout` only | `[LeftCutOutRow]`: `This month` peeking left, `Continue` anchored left, `16 / 12 sp` caption over right side boxes | `[NxBackdropStack]` (`114 × 148` box): `This month` above `Continue`, compact `[smallStackCaptionParts]` (no synopsis) |
| `Nova 4:3` (Framed) | `640 × 480` | `5 / 20` | `Recent`, `Search`, `Layout`, `Details`* | Centered `Continue` (`148 × 192` box), `This month` (`d = -1`) & `Tools 2×2` (`d = -2`) on left, 2 games on right; 3-line caption | Full 3-group `[StackCaption]` (`Left` default & `Right` mirror, `174 × 226` box), `This month` (`d = -1`) above `Continue` |
| `16:9` Widescreen (Framed) | `854 × 480` | `5 / 20` | `Recent`, `Search`, `Layout`, `Details`* | Centered `Continue` showing all 7 slots (`d = -3..+3`) on open: `All games`, `Tools 2×2`, `This month`, `Continue`, and 3 games | `85 dp` outer margin (`[SIDE_MARGIN_SHARE] = 0.1`), `This month` above `Continue`, wide `472 dp` `[StackCaption]` (3–4 synopsis lines) |
| Upright Portrait Phone (Touch) | `411 × 890` | `12 / 27` | `Layout` only (no hint bar) | Centered `Continue` (`137 × 178`), `This month` peeking left, game right + 5-line centered synopsis (`[gameSynopsisLines]`) | Full `d = -3..+3` vertical spine (`All games`, `Tools 2×2`, `This month` stacked above `Continue` + 3 games below) beside narrow `185 dp` upright `[StackCaption]` |
| Unfolded Fold (`TV` Face, Touch) | `832 × 696` | `12 / 27` | `Recent`, `Search`, `Layout`, `Details`* | `[HomeTvDetails]` (`58%` width, `40 sp` title + stats) + 5-box `[homeBalanced]` pure-game shelf + 4-tool `[HomeDock]` (`240 dp` `This month` & `All games` chips) | `TV` face uses horizontal shelf (`stack = !tv && vertical`) |
| Tab S10 FE Landscape (`TV`, Touch) | `1152 × 720` | `12 / 27` | `Recent`, `Search`, `Layout`, `Details`* | `[HomeTvDetails]` + 7-box `[homeBalanced]` pure-game shelf + 4-tool `[HomeDock]` (`268 dp` chips) | `TV` face uses horizontal shelf |
| Tab S10 FE Portrait (`TV`, Touch) | `720 × 1152` | `12 / 27` | `Recent`, `Search`, `Layout`, `Details`* | Upright `[HomeTvDetails]` (`80%` width) + tall 5-box `[homeBalanced]` shelf (`220 × 284` hero) + `[HomeDock]` (`1` tool + `+3` overflow + `252 dp` chips) | `TV` face uses horizontal shelf |

*\*`Details (i)` is omitted automatically whenever a non-game card (`All games`, `Pinned apps/tools`, `This month`, `Show others`) holds focus.*

---

## Part 4. Unified Item Sequence & Edge-Fade State Matrix

Both Horizontal (`[rowEdgeFade]`) and Vertical (`[nxEdgeFades]`) enable their start-edge scroll fade only when
`at() > 0f` and their end-edge scroll fade only when `at() < count - 1`, layered independently from the symmetrical top
and bottom edge vignettes.

| Carousel State | Focused Index & Item | Start Side (`d < 0`) | End Side (`d > 0`) | Backdrop & `Details (i)` | Primary `A` Hint |
|---|---|---|---|---|---|
| **After Playing (Initial Open)** | `index 3` · `Continue` | `This month` (`-1`), `Pinned apps/tools` (`-2`), `All games` (`-3`) — start fade **on** | Other games (`+1`, `+2`, …) — end fade **on** | Game screenshot (`0.15f`) · `Details (i)` **shown** | `A RESUME` |
| **First Run (Before First Play)** | `index 2` · Starter pick 1 (`Try this one`) | `Pinned apps/tools` (`-1`), `All games` (`-2`) — start fade **on** | Remaining starter picks + `Show others` — end fade **on** | Game screenshot (`0.15f`) · `Details (i)` **shown** | `A PLAY` |
| **Start of List (`Scrolled Left / Up`)** | `index 0` · `All games` | Pure `#000000` empty space — start fade **off** | `Pinned apps/tools` (`+1`), `This month` (`+2`), `Continue` (`+3`) — end fade **on** | Pure `#000000` · `Details (i)` **hidden** | `A OPEN` |
| **Deep in Games (`index > 3`)** | `Continue` / `Recents` / `Pins` / `Tries` | Previous games (`-1`, `-2`, …) — start fade **on** | Next games (end fade **off** at last item) | Game screenshot (`0.15f`) · `Details (i)` **shown** | `A RESUME` / `A PLAY` |
| **`TV` Face (Fold & Tablet)** | Middle `[homeBalanced]` `Continue` | Balanced games left; `Tools`, `This month`, `All games` in `[HomeDock]` | Balanced games right | Subtle screenshot (`0.13–0.15f`) under `[HomeTvDetails]` · `Details (i)` **shown** | Touch-only (or `A RESUME` with controller) |

---

## Part 5. Visual Reference Boards

### Handhelds (`nx_333`, `Nova 4:3`, `16:9` Widescreen)

![Handhelds Home Carousel](home-carousel-proposal/handhelds.webp)

### Upright Portrait Phone (`411 × 890 dp`, Touch-Only `27 dp`)

![Upright Portrait Phone Home Carousel](home-carousel-proposal/portrait-phone.webp)

### Tablet & Unfolded Fold (`TV` Face: `TvDetailsBlock` + Pure 3D Box Shelf + `HomeDock`)

![Tablet and Unfolded Fold Home Carousel](home-carousel-proposal/tablets-fold.webp)

### Nova 4:3 Reference States (Horizontal After Playing / Scrolled Left / First Run & Vertical Left / Right / Scrolled Up)

![Nova 4:3 Reference States](home-carousel-proposal/nova-reference.webp)

---

## Part 6. Compose Implementation Touchpoints

When implementing this Home Carousel proposal in `shared/src/commonMain/kotlin/com/nxredux/mobile/ui/`:

- **`MenuTabs.kt` (`homeRows`, `homeInitialIndex`)**: Drop `Most played` from Carousel Home (`MenuStyle.CAROUSEL`,
  `MenuStyle.BACKDROP`), reorder non-TV Carousel rows to `allGames + homeStripRows(tools, HOME_GROUP_MAX) + month + first + rest`
  (with `All games`, `Pinned apps/tools`, `Home.picks`, and `MainRow.ShowOthers` on First Run), and keep
  `homeInitialIndex` landing on `Continue` (or first starter pick on First Run). On `TV` face, keep `[homeBalanced]`
  pure games in the shelf and `tools + month + allGames` in `[HomeDock]`.
- **`MainMenuScreen.kt`**: Set `topRow = false` on Home Carousel (matching Home Grid), lead controller hints with
  `A RESUME / PLAY / OPEN`, and disable tab-switching on `LEFT / RIGHT` in tabless Vertical Home Carousel.
- **`layouts/HomeCarouselScreen.kt` & `games/GameInfoBlock.kt` (`CarouselGrounds`, `nxEasedFade`)**: Replace the hard
  `50%` (`[BACKDROP_ROW_ALPHA]`) / `90%` (`[MENU_TOP_ROW_ALPHA]`) top and bottom bars on Home Carousel with symmetrical
  eased top and bottom edge vignettes (`[nxEasedFade]`, `~78%` at the edge easing to `0%`), and add the
  `MainRow.ShowOthers` card override alongside `HomeAllGamesCard`, `HomeMonthCard`, and `HomeToolsGroup`.
- **`games/HomeTopBlock.kt` & `layouts/HomeToolsStrip.kt`**: Share `HomeShelf.TRY` (`"Try this one"`),
  `MainRow.ShowOthers`, and the updated `HomeDock` (`This month` + `All games` chips) across Home Grid and Home
  Carousel.

---

## Part 7. As Built

Where the app differs from the proposal above, the app is right:

- **Small screens (left-anchored row):** the centre card is `184 dp` tall at most and centred across. With Wheel and
  Landscape art the text is two lines (name, then `Console · Reason`); other art keeps three.
- **Vertical on a small screen:** the console shows as its tag (`GBA`), and the `All games` / `This month` line wraps
  instead of being cut.
- **List and Minimal Home** have no tab names either, and keep the room under the icons. Their rows end with the pinned
  apps, then `Browse all games`. List draws the Carousel's vignettes over its picture, and the names fade by themselves.
- **Show badge** (List and Minimal Home, one setting, off by default) brings back the tags after the names. Continue's
  always shows.
- **Last played:** every layout has the two games played before Continue's right after it, then the pinned games.
- **New games:** up to three found in the last 30 days follow the suggestions in every layout, once a game was played and
  never one already on Home. `Game suggestions` and `New` in Layouts → Home hide them.
- **First run** in List and Minimal: three suggestions, `Show others`, the pinned apps, then `Browse all games`.
- **`Most played`** is gone from every layout; the tablet dock holds the apps, `This month` and `All games`.
