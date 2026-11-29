# NetWatch 2026 — Liquid Glass applied to v2.13.0

Same design system as `NetWatch-2026-spec.md`, applied **on top of the existing
v2.12.1 codebase** (Kotlin, `com.aksell.netwatch`, zero-dependency, minSdk 21).
No engine, probe, history, or backup logic was touched — only the visual layer.

## What changed (visual only)

| Area | Before (v2.12.1) | After (v2.13.0) |
|---|---|---|
| Canvas | `nw_bg #0A1020` flat navy | `nw_canvas #05060A` + aurora (3 radial blobs, blur 52dp) |
| Cards | `card_bg` 20dp, solid `#121B2E` | `card_bg` **28dp glass** (`#14FFFFFF` + 1dp `#16FFFFFF`) — all existing cards get glass for free via `@color` refs |
| Home cards | `home_card_bg` 16dp | **28dp** (GlassCard radius) |
| Primary button | solid blue, 14dp | **accent gradient** 135° `#5B8CFF→#8B5CF6→#22D3EE`, pill 999dp |
| Bottom nav | flat full-width bar, divider line | **floating pill** (64dp, 26dp radius, 14dp inset, `tab_bar_bg`, elevation 8dp); active = raised glass + full opacity, inactive 38% |
| Gauge (HeroRing) | 26px stroke, flat colour | **11dp stroke**, ROUND cap, 3-stop healthy gradient + 55% glow, 900ms spring, `contentDescription` “Network health X out of 100” |
| Motion | 200ms, 30ms stagger | **320ms** screen enter, **60ms** stagger (Spec §7) |
| Status/nav bars | solid `nw_bg` / `nw_nav_bg` | **transparent** over aurora (edge-to-edge, floating chrome) |
| Type | ad-hoc sizes | `Text.NetWatch.*` styles (Title 29sp, Hero 27sp, Metric 23sp, Eyebrow 9.5sp +0.15em, Micro 8.5sp) |
| Colours | `nw_*` v2.12 set | **2026 tokens** (`nw_canvas`, `nw_ink`, `nw_mint`, `nw_azure`…) + legacy aliases so old layouts keep working; light theme uses `*_text` variants (`#0B8F6B` etc.) |

## New files (additive, no breaking changes)

- `AuroraBackgroundView.kt` — aurora layer; `RenderEffect` blur on API 31+, gradients on 21–30
- `GlassCard.kt` — the one card view (fill + 1dp stroke + specular top edge)
- `PillView.kt` — g/a/r/w pills (14% fill / 24% border, 9sp/700)
- `res/drawable/card_glass.xml`, `card_glass_hi.xml`, `card_tile.xml`, `tab_bar_bg.xml`, `tab_active_bg.xml`, `pill_*.xml`, `seg_track.xml`
- `Ui.kt` additions: `dp()`, `sp()`, `tnum()`, `inter()`, `reducedMotion()`, `pressFeedback()` + extended `lightMap` for 2026 hexes

## Deliberately NOT changed

- All engines (`NetworkEngine`, `MonitoringEngine`, `AnalyticsEngine`, `HistoryEngine`), probes, SQLite, backup/restore, LAB tests — untouched
- `Ui.lightMap` kept (extended) because legacy code still calls `Ui.color("#…")`; new code should use `R.color.nw_*_text` directly (Spec §2)
- Other activities (`GamingActivity`, `BridgeActivity`, `AiActivity`) get the new look automatically via tokens; only `MainActivity` got aurora + floating nav in this pass
- `GaugeView` was unused (RadarView is the hero) — updated to HeroRing spec anyway so it’s ready when wired back in

## Build

```bash
./gradlew assembleDebug
# APK: app/build/outputs/apk/debug/app-debug.apk
```

Inter fonts (optional): drop `Inter-Regular/SemiBold/Bold.ttf` into
`app/src/main/assets/fonts/` — loaded via `Typeface.createFromAsset` (API 21+).
Until then the app uses system sans.

## Accessibility (carried over + new)

- Greyscale-safe states (`● Healthy`, `▲ Degraded`, `✕ Down`) — unchanged
- Ring `contentDescription` added; tab icons already labelled
- Touch targets ≥ 48dp; `fontScale 1.3` safe via existing `maxLines`/`ellipsize`
- Reduced motion honoured (`ANIMATOR_DURATION_SCALE = 0` → jump to end)

## v2.14.0 — Mockup replica (Overview/Speed/History/Insights)

- Overview hero: GaugeView ring + verdict + Ping/Jitter/Loss + Today/Week/Month + live probes
- Speed Test section (Tools tab repurposed): server card + SpeedDialView + strip + last tests + Start test
- Insights section (new tab): top finding + assistant + chips + ask bar
- Aurora: purple-dominant (mockup) instead of green
- Nav: Status / Speed / History / Insights / Settings (5 tabs)
