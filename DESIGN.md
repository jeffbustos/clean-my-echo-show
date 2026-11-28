# DESIGN.md — Space Black

Visual specifications, functional requirements and the design decision register. Process rules: `AGENTS.md` → "Design process".
Sources and previews: `spaceblack/design/`. Part 1 is the owner's retained handoff, kept verbatim; later parts are maintained by Claude Code.

---

## Part 1 — Space Black design handoff (retained, received 2026-11-26)

### Authority and scope
This document consolidates retained approved design decisions. It is not a pixel-perfect export of the original mockups. Exact geometry is provided where retained; earlier primary screen geometry is unavailable. Claude Code owns visual refinement and should produce polished previews for approval before implementation. Preserve functionality and design direction, but improve typography, spacing, iconography and composition where appropriate. Do not use the rejected reconstructed PNG ZIP as a reference.

### Device and visual language
Target landscape canvas 960 × 480 native pixels, with all coordinates below expressed on a 480 × 240 logical reference canvas (multiply by two for native reference pixels, not necessarily Android dp). Verify actual hardware and ROM with ADB; previous device identity reports conflict. Use native Android rendering, lightweight static textures, no continuous live blur. Space Black: brushed titanium/graphite, subtle horizontal grain, restrained depth, rounded translucent-looking graphite panels, silver text, muted blue-gray selection and muted red destructive actions. Avoid neon, saturated accents, heavy shadows, generic oversized mobile UI and missing icons. Use coherent vector line icons, consistent optical sizing and accessible touch targets.

Retained palette references: background gradient #292A2E to #101113; grain white at 2.5% opacity; panel #303136; raised surface #45464C; input #25262A; primary text #D8D8DC or #EDEDF0; secondary #BDBDC3; muted #98989D; selection #626D7B; slider fill #8C96A4; destructive #754C52. Success #A4BCAE, warning #C5B28D, error #D4A0A5. Refine contrast as needed. Use consistent sans-serif typography and tabular clock digits. Header baseline y25, x20, size11, weight700, tracking2.4; time right aligned x460. Standard screen margins14, panel radius12, dialog radius14, button radius8, standard action button 92×28. These are reference values, not a requirement to hardcode pixels.

### Navigation and motion
Full secondary pages have Back, Home, Multitask at centers (186,213), (240,213), (290,213). Back triangle, Home circle, Multitask rounded square; active control has graphite highlight. Temporary overlays do not duplicate navigation. Back dismisses overlays first. Suggested timings: press80ms, dialogs/notifications180ms, drawer/recent apps220ms, home swipe250ms, dim400ms. Avoid animation when screen is off; respect reduced motion. Preserve native Google boot animation and app splash screens. No custom lock screen or PIN UI; waking returns to Home when native security is disabled. Do not bypass native authentication.

### Primary interfaces
Earlier exact mockup geometry is not retained for this group. Recreate polished layouts using the shared visual language and present for approval. Home: clock-centered smart display, date/day, weather, next alarm; retained later illustrative reference places date upper left, weather upper right, large central clock, alarm below. App drawer: installed app icons and names, long press context menu, hidden apps excluded. Music: native media session integration, artwork and playback controls, avoid duplicating playback services. Smart Home: device controls and states, verify actual integrations; no simulated success. Quick Controls: brightness and device controls, including volume as appropriate. Always-On Display: lightweight clock display; Night Mode: dimmed low-distraction display. Screensaver reuses AOD. Voice assistant overlay: temporary listening/response UI; verify available assistant and microphone permissions. Android Settings: retain native functionality and security, theme where feasible. Launcher Settings: separate launcher preferences, including Hidden Apps. Exact layouts for these primary interfaces require fresh preview approval.

### Power menu
Centered panel x67 y41 w346 h158 radius14. POWER centered x240 baseline65, silver X upper right (no Cancel button). Sleep, Restart, Shut Down circles centered x134/240/346 y123, radius30. Glyphs enlarged 20% relative to original base, moon/restart/power line icons, labels baseline170. Back or X dismisses. Restart/shutdown require confirmation. Use actual supported power APIs; never fake privileged success.

### Volume overlay
Bottom center x115 y188 w250 h38 radius12. Speaker center136,207; slider x157 y203 w161 h8; percent right aligned x344 baseline211. Touch adjustable, auto-dismiss after 3 seconds. No separate brightness overlay; brightness is handled by Quick Controls.

### Alarm editor
Header x20 y25, time x460 y25. Left panel x14 y38 w220 h150, right x246 y38 w220 h150. Left scrolling time picker and repeat days. Right label, sound, snooze, vibration only if hardware supports it. Cancel x14 y199 w92 h28; Save x374 y199 w92 h28. Standard bottom navigation. Reuse Android alarm scheduling where possible.

### Timer
Header as above. Panel x14 y38 w452 h150. Kitchen Timer label baseline59; large 04:32 baseline128 size76; progress x85 y145 w310 h4; total baseline170. Cancel/Pause bottom at standard action positions, standard navigation. Timer continues when leaving screen.

### App context and editing
Long press app: illuminate selected app, dim others. Floating menu reference x180 y42 w173 h144, anchored to selected app and repositioned to avoid clipping. Rows: Edit Home Screen (four-square grid icon), Hide App, App Info, Uninstall (muted red). Tap outside or Back dismisses. Home editing must allow rearrangement without confusing it with uninstall. Hidden Apps: Settings → Launcher → Hidden Apps, list with Unhide button, immediate restoration, standard navigation. Hiding does not disable/uninstall apps or delete data.

### Notifications
Banner x105 y10 w270 h56 radius11; icon x117 y21 34×34 radius8, center134,38; text x163 baselines26/41/55 sizes9/12/11; X upper right. Notification center cards x14 y38 w452 h68 radius12, second offset76. Icons x28 y50 44×44 radius10 center50,72; text x86 baselines57/76/92 sizes10/15/12; timestamp right x450 baseline57. Clear All x374 y199 w92 h28, standard navigation. No individual X in center; swipe left dismisses. Respect notification permissions, privacy and non-dismissible notifications.

### Multitask
Horizontal task carousel. Center snapshot x128 y64 w224 h112 radius11. Adjacent dimmed previews x-70 and x368, w182 h112. App icon/name above snapshot. Swipe horizontally to browse, tap to resume, swipe up to dismiss. Dots x230/240/250 y187. Clear All x374 y199 w92 h28. Active Multitask background x276 y199 w28 h28. Reuse Android task snapshots, not live rendering; do not force-stop essential services. Verify privileged integration.

### Custom keyboard
Lightweight system-wide Android IME, native input connections, no permanent suggestion toolbar. Panel x6 y80 w468 h154; graphite rounded keys, silver letters. QWERTY row1: 10 keys x13+i×45.6 y89 w42 h30 radius6. Row2: 9 keys x35.8+i×45.6 y124. Row3: 7 keys x81.4+i×45.6 y159. Shift x13 w61; Backspace x406 w61. Bottom y194: ?123 x13 w58; comma x76 w34; space x115 w238 labeled English; period x358 w34; action x397 w70. Contextual Search/Enter/Done/Next/Go. Support native input types and password privacy.

Numeric layout: same panel, 4×4 keys x13+(i mod4)×114.5, y89+floor(i/4)×35, w110.5 h30 radius6. Rows: 1 2 3 Backspace; 4 5 6 minus; 7 8 9 plus; ABC 0 decimal confirm. Signed/decimal controls only where supported. Action blue-gray. Symbols: same QWERTY geometry; rows 1234567890, @#$%&-+(), !*\"':;?; 1/2 opens additional symbols page, ABC returns letters. Second symbols page content not finalized; design sensibly. Long press accented character example E: popup x84 y39 w202 h42 radius9, È É Ê Ë Ē, selected blue-gray; hold/slide/release. Text selection example: selected text blue-gray with silver handles, floating menu x25 y76 w260 h31 radius8, Cut Copy Paste Select All. Third-party apps may own their selection UI.

### Dialogs
Standard and destructive confirmation panel x87 y46 w306 h148 radius14. Icon center240,73 radius15; title baseline108; body baselines126/140; buttons x103 and245 y152 w132 h28. Standard action blue-gray; destructive action muted red. Permission panel x87 y25 w306 h190, stacked choices x103 y111/142/173 w274 h26. Preserve actual OS-supported choices and security checks. Installation and error dialogs use same visual family; exact original geometry not retained. Native system dialogs may require SystemUI/framework/permission controller/package installer integration. Never spoof permission or install success.

### System feedback
Loading: centered ring x240 y103 radius19, stroke3, silver arc on graphite track; contextual label centered baseline145 size13. Stop animation immediately on completion. Toast: bottom-center x145 y188 w190 h36 radius11; status icon center166,206 radius9; message x184 baseline210 size12. Success/information 2s, warning/error 4s; actionable messages use dialogs. Adjust width for text without clipping. Empty states: icon circle center240,93 radius27, muted graphite; centered title baseline142 size16 weight600; supporting text baseline160 size11. Notification center: bell, No notifications / You're all caught up. Recent apps: overlapping rectangles, No recent apps / Recently opened apps will appear here. Hide Clear All when empty. Same family for hidden apps, search, music and smart home.

### Input controls
Text/dropdown example: two panels x14 and246 y38 w220 h150. Text field x28 y68 w192 h34 radius8; focused silver outline, graphite fill, password visibility icon. Dropdown x260 y68 w192 h34; floating graphite options x260 y108 w192 h65 radius8; selected blue-gray and checkmark. Switch track 42×22 radius11, thumb radius8, silver on and muted off; position communicates state. Checkbox 16×16 radius4, visible check. Radio radius8, selected inner radius4.5. Sliders: track height7 radius3.5, silver thumb radius7, muted blue-gray fill, numerical value and contextual icon. Larger invisible touch target. Shared components, not new Settings pages.

### Review and implementation
Produce visual previews for all screens and states, grouped by feature. Verify icons are present, no clipping or overlaps, consistent baseline alignment, touch targets, readable typography, and actual 2:1 composition. Use coherent icon assets rather than relying on unsupported font glyphs. Review previews at native resolution and on device. Compare screenshots with approved new previews. Maintain a design decision register and do not silently remove features. Verify Android version, display density, hardware capabilities and privileges before selecting integration method. Prefer launcher APK and native services; isolate privileged changes and document rollback. No destructive changes during audit. Preserve existing ROM performance, security, recovery and hardware support. No custom lock screen, no custom boot animation, no separate brightness overlay.

---

## Part 2 — Owner direction (2026-11-26)

**Identity:** Space Black and brushed titanium; dark graphite surfaces with subtle metallic texture; silver typography, clean iconography;
restrained muted accents; subtle gradients, depth and translucent panels; rounded, consistent components; uncluttered; landscape-first at
960 × 480; smooth, consistent motion. It should feel like a professionally designed smart-display OS, not a launcher with a wallpaper.
Creative freedom over layout, spacing, colour, texture, icons, panels, motion, navigation and implementation; substantial changes are discussed first.

**Typography (keep the character of the original mockups):** clean modern sans-serif; large medium-weight clock numerals; widely spaced
uppercase section headings; medium-weight primary labels; regular-weight secondary text; silver primary, muted gray secondary;
tabular (fixed-width) digits for clocks, alarms and timers. Original family unknown: evaluate Roboto and similar faces side by side in real
screens (Home clock, Settings, alarms, timers); the owner selects the final typeface; bundle properly licensed font files.

**Quality:** visual quality over negligible storage savings; high-quality textures, icons and fonts are welcome.

## Part 3 — Functional requirements (product)

| Area | Must have |
|---|---|
| Interface | Custom clocks, wallpapers, themes · date, weather, temperature · automatic day/night modes · swipeable pages, customizable navigation · Android app drawer · music controls with album art · custom voice-assistant UI |
| Assistant | Hands-free voice · custom wake words, assistant names and voices · conversational AI · alarms, timers, reminders · smart-home control and routines · reliable mic privacy · local and cloud processing options |
| System | Install and launch Android apps · Bluetooth (speaker both ways) · Wi-Fi · local media playback · offline where practical · all supported hardware working |

Principles: measurable optimizations only; never trade functionality, visual quality or reliability for small savings; every layer replaceable
(the launcher, device services and Home Assistant integrations are separate layers). Coverage notes from the KS investigation: weather, timers, smart home and everything after the wake word need
Home Assistant; alarms, clock, local photos and wake-word detection work offline; KS ships no clock, gallery, music, browser or camera app.

## Part 4 — Decision register

Status: **A** approved/retained · **P** proposed (pending owner) · **R** rejected · **O** open question.

| ID | Decision | Status | Notes |
|---|---|---|---|
| D-01 | Space Black visual language and retained palette (Part 1) | A | Refinement allowed; contrast to be checked |
| D-02 | 960 × 480 native target; 480 × 240 logical reference grid (×2) | A | Device verified 960 × 480 @ 195 dpi |
| D-03 | Native Android rendering, static textures, no live blur | A | |
| D-04 | Preserve "native Google boot animation" | O | Device currently shows the **Kiosk Satellite** boot animation (KS replaced LineageOS's); clarify what to keep |
| D-05 | Preserve native app splash screens | A | |
| D-06 | No custom lock screen or PIN UI; native security options retained | A | KS currently has no lock screen |
| D-07 | Always-On Display and Night Mode; screensaver reuses AOD | A | KS turns Android doze/AOD off by default; Space Black provides its own |
| D-08 | Back / Home / Multitask on full secondary pages; overlays don't duplicate nav | A | |
| D-09 | No separate brightness overlay (Quick Controls instead) | A | |
| D-10 | Power menu, volume overlay, alarm editor, timer, app context menu, hidden apps, notifications, multitask, keyboard, dialogs, system feedback, input controls (Part 1 geometry as reference) | A | Fresh previews before implementation |
| D-11 | Primary interfaces (Home, drawer, music, smart home, quick controls, AOD, night, voice overlay, Settings theming, launcher settings) | P | Need fresh preview approval |
| D-12 | Final typeface | O | Candidates in preview: Inter, Roboto, Manrope, IBM Plex Sans. Claude recommends **Inter** (closest to the described original, best small-size legibility, true tabular digits); option: Manrope for the large clock only |
| P-01 | Home gestures: swipe up = app drawer, down = Quick Controls, left/right = Smart Home / Music pages; Back/Home/Multitask only on secondary pages | P | Replaces the system shade on Home; to preview |
| P-02 | Clock without seconds (minute-aligned redraw); automatic Night Mode from the light sensor (verified working) | P | Performance + calm display |
| P-03 | Static brushed grain asset (`assets/grain_brushed_960x480.png`) under slightly translucent panels; no live blur | P | Implemented in previews |
| P-04 | Minimum text 16 px native (~13 dp); minimum touch target 56 px (~46 dp) | P | Legibility at arm's length |
| R-01 | Reconstructed PNG ZIP as a reference | R | Never use |

## Part 5 — Preview inventory

| Preview | Files (`spaceblack/design/previews/`) | Status |
|---|---|---|
| Typography comparison: draft Home + type-in-context sheet (timer, alarm, settings, actions, nav) in Inter (A), Roboto (B), Manrope (C), IBM Plex Sans (D) | `typography/compare_home.png`, `typography/compare_detail.png`, single screens `home_*.png`, `detail_*.png`; sources `src/home.html`, `src/detail.html`, `src/compare.html`, `src/tokens.css` | For review (layouts are drafts for type evaluation only, not layout proposals) |

Pipeline: HTML/CSS sources → `tools/render.ps1` (headless Edge, exact 960 × 480) → PNG; textures from `tools/make_grain.ps1` (deterministic);
fonts in `fonts/` with OFL licences and hashes (`fonts/SOURCES.txt`).
