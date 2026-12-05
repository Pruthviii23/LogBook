# Logbook design: `field-plate`

The app's one style module, decoded from `reference.png` (a mid-century architectural poster plate).
Code lives in `app/src/main/java/app/logbook/design/` (`Tokens.kt`, `Components.kt`, `Plate.kt`).
Any new screen follows this file.

## field-plate: a drafting plate on warm paper

**Source:** reference.png  ·  **Best for:** every screen of the app

**Essence:** Each screen reads like a numbered plate from a printed architecture survey. Warm cream
paper with a faint grain, dark-olive ink, thin construction lines that cross at `+` marks, huge
condensed index numerals and tiny monospace caps metadata. Colour is scarce: one red sun-disc, and
olive greens that mean "good".

### Signature moves (the non-negotiables)
1. **Plate index numerals.** Every main page opens with its index as huge condensed numerals on two
   lines, `01/` over `05`, top-left. A stack of monospace caps meta lines sits top-right with a
   short rule under it (the reference's `DIST. 1 / SAIGON / VIETNAM`).
2. **Tiny monospace caps for every label**, tracked out (+12%): section names, units, dates, nav.
   Nothing between "huge numerals" and "tiny caps" except plain body text.
3. **Construction linework.** Hairlines (1 dp ink at 30 %) frame content, extend 6 dp past
   corners and cross at `+` registration marks. A dotted circle arc sits behind each page header.
   No shadows, no rounded cards.
4. **One red disc.** The `#D04030` sun appears once per screen at most (the Report header, the
   selected-tab marker, over-target values). Never as a big fill elsewhere.
5. **Swatch & index details.** Section plates carry `A01…A04` indices; the streak legend is a row of
   flat swatch squares; the Report ends in a barcode and a four-line caps colophon.
6. **Paper grain + halftone.** A 3 % ink noise over everything; target bands are halftone dots,
   not tinted rectangles.

### Palette
| Token | Hex | Role | Share |
|---|---|---|---|
| `paper` | #EFDECB | page background | ~65 % |
| `paperHi` | #F5E9DA | plate fill (very slightly lifted) | ~15 % |
| `paperLo` | #E3CFB6 | fields, tracks, empty streak cells | ~6 % |
| `sand` | #D6BB95 | secondary fill, streak level 1 | ~3 % |
| `ink` | #2D2A1E | text, numerals, primary buttons | ~6 % |
| `ink2` | #5E5443 | secondary text | |
| `ink3` | #766A56 | captions, disabled | |
| `line` | ink @ 30 % | hairlines | |
| `olive` | #8A8F58 | chart fills, streak level 2 | ~2 % |
| `good` | #5E6934 | in range, target reached, "beat last" | ~1 % |
| `oliveDeep` | #3C3F24 | streak level 4, best-ever tag | |
| `red` | #D04030 | sun disc, selected marker, over target, delete | ≤1 % |

Rules: warm only, no greys or blues. Red is rationed (the one loud element per screen). Status colour
follows meaning: below target stays ink (no alarm for "not yet"), inside is `good`, above is `red`.

### Typography
- **Display / numbers:** Barlow Condensed Medium/SemiBold (bundled; alt: Oswald). Index numerals
  46 sp, line height 42 sp. Big values 30 sp. Tabular figures always.
- **Labels / meta:** IBM Plex Mono Medium 11 sp, UPPERCASE, letter-spacing 0.12 em (alt: JetBrains Mono).
- **Body:** Barlow Regular 16 sp (alt: Archivo). Headings Barlow SemiBold 16 sp.
- **Hierarchy:** huge numerals → tiny caps → plain body. Exercise and screen titles are condensed caps 28 sp.

### Layout & composition
- 20 dp page margins, 12 dp between plates. Left-aligned on one axis; meta text right-aligned.
- Content in plates; plates stack vertically with no gaps hidden by shadows.
- The page header is a poster band (~150 dp): numerals left, meta right, title + data line below.

### Shape, line & depth
- Radius 0 for plates, 2 dp for buttons and fields. Strokes 1 dp. Dotted arcs: 1 dp, 2/5 dp dash.
- Completely flat: no elevation, no shadows, no gradients.

### Texture & surface
- Grain: 128 px tile of random ink pixels, alpha 0–7 %, tiled over the whole window.
- Halftone: 5 dp grid of 1.1 dp olive dots, for target bands and "range" zones.

### Components
- **Primary button:** ink fill, paper text in mono caps, 2 dp radius, 52 dp tall.
- **Quiet button:** 1 dp hairline outline, ink mono caps text.
- **Plate (card):** paperHi fill, hairline border with corner ticks, optional `A01` index top-right.
- **Bottom nav:** hairline on top; five mono caps labels with `01…05` above; the selected one is ink
  with a red square; a dot pager row above (echoing the reference's pagination dots). Swiping moves pages.
- **Segmented control:** hairline box, selected segment ink-filled with paper text.
- **Tags:** 1 dp outlined caps (`= LAST`), filled oliveDeep for `BEST EVER`, outlined good for `BEAT LAST`.
- **Charts:** ink/olive bars, halftone target band, dashed ink target line, mono caps axis labels.
- **Streak grid:** GitHub-style 7-row grid of square cells (paperLo → sand → olive → good → oliveDeep),
  today outlined in red; swatch legend + current / longest streak.

### Motion
- Page swipe uses the pager's default fling; nothing else animates beyond Material ripples.

### NEVER
- Dark mode, pure white or pure black, cool greys, blue anything.
- Rounded `rounded-xl` cards, drop shadows, elevation tints.
- Material icons in the bottom bar (labels only), filled pill chips, gradients.
- Red as a large fill, or more than one red element competing on a screen.
- Mixed-case labels: labels are always mono caps.

### Check (compare a screenshot against these)
- Does every main page start with `0N/` `05` numerals and right-aligned caps meta?
- Is the background warm paper with visible-on-close-look grain, and no shadows anywhere?
- Are all labels monospace caps, and all numbers condensed?
- Is red used at most once or twice per screen?
- Do plates have hairline borders with ticks past the corners?

## Mixing
Single-module app: `field-plate` is the base for every screen. If a second style is ever added (for
example a photo-heavy onboarding), bridge it with the same paper colour, grain and mono caps labels,
and keep red as the only saturated accent.
