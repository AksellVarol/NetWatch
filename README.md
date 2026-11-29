# NetWatch 2026

**Liquid Glass + One UI hybrid · Native Android · Zero-dependency**

English UI implementation of the NetWatch 2026 design system (`NetWatch-2026-spec.md`).
Target: existing native stack — **no AndroidX, no Compose, minSdk 21**.

## What this is

A complete, buildable Android project implementing the 2026 design:

- **Glass over aurora** — blurred colour field behind translucent surfaces, not flat grey cards
- **One accent, one alert ramp** — mint→azure for healthy/primary, amber→rose only for problems
- **Big numbers, tight tracking** — 34/29/27/23sp headlines at −0.03em; body 11–13sp
- **Floating chrome** — status bar + tab bar are floating glass pills (20dp inset), content scrolls under them
- **Motion with weight** — springs on ring/needle, 60ms stagger, 320ms sheet transitions

## Screens

| Screen | Contents |
|---|---|
| **Overview** | Hero ring (94) + verdict + 3 stats → Today/Week/Month → download/upload tiles → live probes (top 3, “See all 42”) |
| **Speed Test** | Server card → 330dp dial (270° arc, number is the needle) → ping/jitter/loss → last-6 → CTA |
| **Diagnostics** | Score card + warning chips → International / Domestic / Messengers groups → last run probes |
| **History** | Range chips → latency chart → 3 KPI tiles → reliability heat grid (6×12) → recent tests |
| **Insights** | One hero finding (cause + measurement + action) → chart → assistant bubble → chips → ask bar |

## Design tokens

Dark (default) in `app/src/main/res/values/colors.xml`, light in `values-notnight/colors.xml`:

- `nw_canvas #05060A` · `nw_surface #14FFFFFF` · `nw_surface_hi #16FFFFFF` · `nw_stroke #16FFFFFF`
- `nw_ink #F6F8FB` · `nw_ink_2 #9AA3B2` · `nw_ink_3 #6B7280`
- `nw_mint #3EE6A8` · `nw_mint_deep #0FD6A0` · `nw_cyan #22D3EE` · `nw_azure #5B8CFF` · `nw_violet #8B5CF6`
- `nw_amber #FFB84D` · `nw_rose #FF6B81`
- Light text variants: `nw_mint_text #0B8F6B` · `nw_amber_text #B45309` · `nw_rose_text #B91C1C`

Gradients: `accent 135° #5B8CFF→#8B5CF6→#22D3EE` · `healthy 135° #0FD6A0→#3EE6A8→#22D3EE` · `warning 135° #FFB84D→#FF6B81` · aurora = 3 radial blobs, blur 52dp.

Type: **Inter** (bundled in `assets/fonts/`, loaded via `Typeface.createFromAsset` — a font file is not a dependency). Numerals use `tnum` so live values don’t jitter.

## Structure

```
app/src/main/java/com/netwatch/app/
  MainActivity.java          — Activity, FragmentManager, floating chrome, screen-enter motion
  AuroraBackgroundView.java  — 3 radial blobs; RenderEffect blur on API 31+, gradients on 21–30
  GlassCard.java             — the one card view (fill + 1dp stroke + specular top edge)
  GaugeView.java             — HeroRing (11dp stroke, ROUND cap, 3-stop gradient, glow)
  SpeedDialView.java         — 270° dial, number counts up, arc lags (spring 0.82)
  FloatingTabBar.java        — 64dp pill, one sliding indicator
  SegmentedControl.java      — Today/Week/Month, OvershootInterpolator(1.1f) 220ms
  MetricTileView.java        — label · value · unit · footnote (good/warn/danger)
  ProbeRowView.java          — dot-square · title+subtitle · chip · value
  PillView.java              — g/a/r/w pills, 14% fill / 24% border, 9sp/700
  Ui.java                    — dp/sp, tnum, Inter loader, reduced-motion, press feedback
  OverviewFragment.java / SpeedTestFragment.java / DiagnosticsFragment.java
  HistoryFragment.java / InsightsFragment.java
app/src/main/res/
  values/colors.xml          — dark tokens
  values-notnight/colors.xml — light tokens
  values/themes.xml          — Theme.NetWatch + type styles
  drawable/card_glass.xml    — GlassCard background
  layout/                    — 5 screens + item_metric_tile + item_probe_row
mockup-2026.html             — interactive web preview (open in any browser)
NetWatch-2026-spec.md        — full design system spec
```

## Build

Open in **Android Studio** (Ladybug+), let Gradle sync, run on API 21+ device/emulator.
No dependencies to download beyond the Android Gradle Plugin — framework only.

```bash
./gradlew assembleDebug   # APK at app/build/outputs/apk/debug/
```

> Inter fonts: drop `Inter-Regular.ttf`, `Inter-SemiBold.ttf`, `Inter-Bold.ttf` into
> `app/src/main/assets/fonts/`. Until then the app falls back to system sans.

## Accessibility (built in)

- Every state survives greyscale: colour + icon + text (`● Healthy`, `▲ Degraded`, `✕ Down`)
- `contentDescription` on ring (“Network health 94 out of 100”) and all tab icons
- Touch targets ≥ 48dp (visual 38dp, padded hit area)
- Honours `ANIMATOR_DURATION_SCALE = 0` (reduced motion → jump to end state)
- Layout survives `fontScale = 1.3` (`maxLines=1` + `ellipsize` on metric tiles)

## Web preview

Open `mockup-2026.html` in a browser — same tokens, same 5 screens, floating tab bar works.

## License

MIT — NetWatch.
