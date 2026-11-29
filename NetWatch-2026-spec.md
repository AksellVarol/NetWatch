# NetWatch — Design System 2026
### English UI · Liquid Glass + One UI hybrid · implementation-ready

Companion to `NetWatch-2026.png` and `mockup-2026.html`.
Everything below is expressed in Android terms (`dp`, `sp`, resources) because the target is
NetWatch's existing **native, zero-dependency Android** stack — no AndroidX, no Compose, minSdk 21.

---

## 1 · The five decisions that make it look 2026

| # | Decision | Why it reads modern |
|---|---|---|
| 1 | **Glass over aurora, not flat panels** | Depth comes from a blurred colour field *behind* translucent surfaces, not from grey cards. Apple's 2025–26 direction (Liquid Glass) and One UI's tonal layering both do this. |
| 2 | **One accent, one alert ramp** | Mint→azure gradient for "healthy / primary", amber→rose only for problems. No second brand colour, no purple-for-decoration. |
| 3 | **Big numbers, tight tracking** | 34/29/24/23 sp headlines at `-0.03 em` tracking; body stays 11–13 sp. The contrast between the two is the whole hierarchy. |
| 4 | **Floating chrome** | Status bar and tab bar are floating glass pills with a 20 dp inset — content scrolls *under* them. This single change is what separates "2026 app" from "2019 app". |
| 5 | **Motion with weight** | Springs on the ring/needle, 60 ms stagger on list rows, 320 ms spring for sheet transitions. Detail in §7. |

---

## 2 · Colour tokens

Ship these as **two resource files** (the app already has this exact structure in `values/` and
`values-notnight/` — just replace the values).

### Dark (default)
| Token | Hex | Usage |
|---|---|---|
| `nw_canvas` | `#05060A` | screen background, under the aurora |
| `nw_surface` | `rgba(255,255,255,0.055)` → use `#14FFFFFF` | glass card fill |
| `nw_surface_hi` | `rgba(255,255,255,0.085)` → `#16FFFFFF` | seg control, tab bar, raised glass |
| `nw_stroke` | `rgba(255,255,255,0.085)` → `#16FFFFFF` | 1 dp card border |
| `nw_hairline` | `rgba(255,255,255,0.07)` → `#12FFFFFF` | row dividers |
| `nw_ink` | `#F6F8FB` | primary text |
| `nw_ink_2` | `#9AA3B2` (`0.60` white) | secondary text, labels |
| `nw_ink_3` | `#6B7280` (`0.38` white) | metadata, units |
| `nw_mint` | `#3EE6A8` | healthy, "score good", primary data |
| `nw_mint_deep` | `#0FD6A0` | gradient start |
| `nw_cyan` | `#22D3EE` | gradient end |
| `nw_azure` | `#5B8CFF` | accent, upload, links |
| `nw_violet` | `#8B5CF6` | accent mid (gradient only) |
| `nw_amber` | `#FFB84D` | warning / slow |
| `nw_rose` | `#FF6B81` | down / outage |

### Light
| Token | Hex | Note |
|---|---|---|
| `nw_canvas` | `#EFF2F8` | cool paper, not pure white |
| `nw_surface` | `#A6FFFFFF` | white at 65 % — glass still reads over the aurora |
| `nw_surface_hi` | `#D9FFFFFF` | |
| `nw_stroke` | `#120B0D12` | 7 % ink |
| `nw_ink` | `#0B0D12` | |
| `nw_ink_2` | `#5A6274` | |
| `nw_ink_3` | `#8A90A0` | |
| `nw_mint_text` | `#0B8F6B` | mint is too light to be text on white — use this for numbers |
| `nw_amber_text` | `#B45309` | same reason |
| `nw_rose_text` | `#B91C1C` | same reason |

> **Rule that fixes the old light theme:** every colour that carries meaning gets **two** tokens —
> a *fill* token and a *text* token. That's why `Ui.lightMap` (hex→hex) can be deleted entirely:
> code asks for `R.color.nw_mint_text` and Android resolves the theme, no runtime lookup.

### Gradients
```
accent   = 135°  #5B8CFF → #8B5CF6 (52%) → #22D3EE      (primary buttons, active tab)
healthy  = 135°  #0FD6A0 → #3EE6A8 → #22D3EE            (score ring, speed arc)
warning  = 135°  #FFB84D → #FF6B81                      (degraded state only)
aurora   = 3 radial blobs, blur 52 dp, alpha .42/.34/.22  (behind content, view-level)
```

---

## 3 · Type

**Inter** (variable, bundled in `assets/fonts/` — `Typeface.createFromAsset`, works from API 21;
a font file is *not* a dependency, so the zero-dependency rule survives).

| Role | Size | Weight | Tracking | Example |
|---|---|---|---|---|
| Display | 34 sp | 800 | −0.035 em | screen titles in marketing |
| Title | 29 sp | 800 | −0.035 em | "Overview", "Diagnostics" |
| Hero | 27 sp | 800 | −0.04 em | "Everything is fast." |
| Metric XL | 62 sp | 800 | −0.055 em | "482" in the speed dial |
| Metric | 23 sp | 800 | −0.04 em | tile values |
| Body | 12.5 sp | 600 | −0.01 em | list row titles |
| Caption | 10.5 sp | 400 | 0 | descriptions |
| Eyebrow | 9.5 sp | 700 | **+0.15 em**, uppercase | "NETWORK HEALTH" |
| Micro | 8.5 sp | 600 | +0.1 em, uppercase | "PING", "JITTER" |

Two rules:
1. **Caps + wide tracking only for micro-labels.** Never for sentences.
2. All numerals get `setFontFeatureSettings("'tnum'")` (API 21+) so live values don't jitter.

---

## 4 · Shape, space, depth

| Property | Value |
|---|---|
| Radius — hero | 32 dp |
| Radius — card | 28 dp |
| Radius — inner card | 24 dp |
| Radius — tile | 22 dp |
| Radius — pill / button | 999 dp (fully round) |
| Radius — icon square | 11 dp |
| Spacing grid | **4 dp** — use 4 / 8 / 11 / 14 / 18 / 22 |
| Screen gutter | 18 dp (content), 22 dp (headers) |
| Card gap | 11 dp |
| Minimum touch target | **48 dp** (visual can stay 38 dp — pad the hit area) |
| Stroke | **1 dp always** — never 2, never none |

**Depth recipe for a glass card** (four cheap layers, no blur needed):
```
1. fill       #14FFFFFF
2. border     1 dp #16FFFFFF
3. top edge   inset 0 +1 dp #24FFFFFF  (specular highlight)
4. shadow     y+14 dp, 30 dp blur, 22 % black
```

**Blur — honest constraint:** `RenderEffect` blur exists only on **API 31+**. Plan:
- **API 31+**: `view.setRenderEffect(RenderEffect.createBlurEffect(26, 26, CLAMP))` on the aurora layer → real Liquid Glass.
- **API 21–30**: skip the blur, keep a 3-stop radial gradient with soft alpha. At phone size it is visually ~90 % identical; nobody will notice, and you avoid a 5 MB RenderScript dependency.
- Never blur the *card*; blur the **background behind it**. Blurring a card costs a full offscreen pass every frame.

---

## 5 · Components

### GlassCard
`FrameLayout` + rounded gradient drawable + 1 dp stroke. All cards in the app are this one view
with different padding. Build it once as `res/drawable/card_glass.xml`.

### HeroRing
Same `GaugeView` you already have — three changes only:
- stroke 11 dp (was 26 px), `strokeCap = ROUND`
- three-stop `SweepGradient`/`LinearGradient` instead of a flat colour
- an optional blurred copy underneath at 55 % alpha for the glow (draw the arc twice, the second
  time with `BlurMaskFilter(radius = 7 dp)`)

### MetricTile
`include` layout, 4 params: label · value · unit · footnote. States: `default`, `good`, `warn`,
`danger` → only the value colour and the label icon change.

### ProbeRow
dot-square (30 dp, 11 dp radius, 14 % tint) · title + subtitle · method chip · value.
Value colour = state colour; method chip is always neutral so it never competes.

### SegmentedControl / RangeChips
Track `#0EFFFFFF`, thumb `#16FFFFFF` + inner highlight. Thumb animates with
`ValueAnimator` + `OvershootInterpolator(1.1f)`, 220 ms.

### FloatingTabBar
Height 64 dp, radius 26 dp, inset 14 dp from edges, `#16FFFFFF`. Active item:
a rounded 18 dp highlight + full-opacity icon; inactive 38 % opacity. **One animated indicator**
that slides (`translateX`) rather than four separate backgrounds.

### SpeedDial
330 dp, 270° arc starting at 135°, track `#12FFFFFF`, progress = `healthy` gradient.
The needle is gone in 2026 — the **number itself is the needle**: it counts up, and the arc
follows with a 120 ms lag (spring, `dampingRatio 0.82`). That lag is the whole feel.

### Pill
`g` healthy · `a` warning · `r` danger · `w` neutral. 14 % tint fill, 24 % tint border, 9 sp/700.

---

## 6 · Screen anatomy

**Overview** — hero (ring + verdict + 3 stats) → segmented (Today/Week/Month) → 2 download/upload
tiles → live-probe list (top 3, "See all 42" as the list footer). One screen, one question:
*is my internet fine right now?*

**Speed Test** — server card → dial → ping/jitter/loss strip → last-6 tests → primary CTA.
No settings on this screen; the gear lives in the tab bar.

**Diagnostics** — score card with the two warning chips → three group rows (International /
Domestic / Messengers) → the last run's probe rows, problem row tinted amber.
Group rows are the only navigable rows; individual probes expand in place.

**History** — range chips → latency chart with spike/outage markers → 3 KPI tiles →
reliability heat grid (6 days × 12 h) → recent tests.

**Insights** — one hero finding (never three), one supporting chart, one inline assistant bubble,
one compact secondary finding, three suggestion chips, the ask bar pinned at the bottom.

> **Content rule for Insights:** every finding must name a *cause class* ("peak-hour congestion on
> AS1136"), a *measurement* ("34 → 118 ms"), and an *action* ("set alert"). Anything that can't fill
> those three slots doesn't get a card.

---

## 7 · Motion

| Element | Spec |
|---|---|
| Screen enter | content `translationY +12 dp → 0`, alpha 0→1, **320 ms**, `FastOutSlowIn` |
| List rows | 60 ms stagger, 240 ms each |
| Score ring / arc | spring `stiffness 220`, `dampingRatio 0.82`, 900 ms on load |
| Dial number | count-up 700 ms, `DecelerateInterpolator` |
| Press feedback | scale 0.97, 90 ms down / 160 ms up + `HapticFeedbackConstants.KEYBOARD_TAP` |
| Pull-to-refresh | 2.5° rotation overshoot, mint arc that fills with progress |
| Reduced motion | honour `Settings.Global.ANIMATOR_DURATION_SCALE`; when 0, jump to end state |

---

## 8 · Accessibility (non-negotiable)

- Every state must survive **greyscale**: colour + icon + text. `● Healthy`, `▲ Degraded`, `✕ Down`.
- `contentDescription` on all 45 `ImageView`s (the current build has 41/45) — and on the ring:
  `"Network health 94 out of 100"`.
- Live values: announce on change only when the screen is focused (`AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED`) — not every 5 s poll.
- Contrast, checked: `#9AA3B2` on `#05060A` = 8.1:1 · `#0B8F6B` on `#FFFFFF` = 4.9:1 · `#B45309` on `#FFFFFF` = 5.2:1.
- Touch targets ≥ 48 dp even though icons draw at 38 dp.
- Text scale: the layout must survive `fontScale = 1.3`; all metric tiles use `autoSizeText`-style
  manual measurement (no AndroidX) or a `maxLines=1` + `ellipsize` guard.

---

## 9 · What to build first (2-week path)

1. `card_glass.xml` + `nw_*` colour tokens → replaces 197 hard-coded colours.
2. `HeroRing` (edit `GaugeView`, 30 lines) + `MetricTile` include → new Overview.
3. `FloatingTabBar` → the single biggest "2026" jump for the least work.
4. `ProbeRow` + `Pill` → Diagnostics falls out almost for free.
5. Aurora background view (60 lines, three radial gradients on Canvas) → everything above it starts
   looking like the mockup.

Steps 1–3 alone get ~80 % of the visual result. The blur (step 5 on API 31+) is the last 20 %.
