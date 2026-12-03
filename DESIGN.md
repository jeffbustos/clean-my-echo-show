# DESIGN.md — Space Black

Visual specifications, functional requirements and the design decision register. Process rules: `AGENTS.md` → "Design process".
Sources and previews: `spaceblack/design/`. Part 1 is the owner's retained handoff, kept verbatim; later parts are maintained by Claude Code.
Part 6 adds approved details recovered from the original design-discussion screenshots (2026-11-28). Where Part 6 and Part 1 differ, Part 6 records the later approval and says so.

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
| D-11 | Primary interfaces (Home, drawer, music, smart home, quick controls, AOD, night, voice overlay, Settings theming, launcher settings) | A / P | Split by D-13 to D-22 after the reference review. Approved in the originals: Home, AOD, drawer, music, Quick Controls, Smart Home, voice overlay. Still pending: Night Mode, Launcher Settings, Settings theming (P). Native-size previews are still required before implementation |
| D-13 | Home layout: date upper left, weather upper right, central clock, alarm line, translucent market ticker along the bottom (Part 6) | A | Ticker motion: see O-01. Gains and losses in bright green #34C759 and red #FF453A on the ticker and Markets (owner, 2026-11-29; the muted #9CC3A8 / #D59BA2 looked washed out) |
| D-14 | Always-On Display: dimmed clock, date and alarm only; tap restores texture, weather and ticker with a short fade | A | |
| D-15 | App drawer: paged 5 × 2 grid of full-colour app icons muted about 20% in brightness and slightly in saturation, adjustable in Launcher Settings | A | Owner decision (2026-11-29, proposal 4D in `spaceblack/design/proposals/icons/`): every icon is drawn edge to edge in Space Black's rounded square in its own (muted) colours. The graphite filter from proposal 4D (brightness mapped from near-black to light grey) was tried and the owner preferred the colours the same day, so it stays as a Graphite slider in Launcher Settings, off by default. Apps keep their own artwork, so nothing is redrawn per app and new apps match automatically; older icons have their margin trimmed and their edge colour carried to the tile. Alarms, Timer and Launcher got full app icons to match (Launcher: four coloured tiles on graphite, option C). Chosen over redrawn line icons, which looked poor for apps such as Magisk |
| D-16 | Shared section header: uppercase, bold 700, 22 px native height, 4.8 px tracking, #D8D8DC, on every screen except the Home clock and date | A | Matches Part 1 header (size 11, tracking 2.4 logical) |
| D-17 | Now Playing, Quick Controls (Wi-Fi, Bluetooth, Auto Bright, Silent Mode, brightness, volume) and Smart Home screens (Part 6) | A | Owner kept the plain sun icon for Auto Bright and declined the "A" sun variant |
| D-18 | Alarm list, alarm wake-up screen with single-line "Snooze (9 Min)", alarm reliability requirements | A | Alarms must work offline, survive restarts, ignore Silent Mode, Night Mode and Home Assistant state |
| D-19 | Financial Dashboard (tap ticker) with three columns and 1 px dividers at 16% opacity | A | Data provider not chosen |
| D-20 | Weather Dashboard (tap weather) with current conditions and five-day forecast, provider attribution in the footer | A | Provider: see O-02 |
| D-21 | Voice assistant overlay: no panel, bottom-edge light bar and fluid waveform, five states (Part 6) | A | Uses soft blue and violet light, the only saturated colour in the system. Backend, wake word and speech recognition undecided |
| D-22 | Android Settings theme: SETTINGS header, search field, silver monochrome icons, translucent list panel, thin dividers, all native settings kept | P | Depends on LineageOS resource-overlay support |
| D-23 | Navigation and gesture table, animation defaults, 26-component inventory from the consistency review (Part 6) | A | Gesture conflicts with apps need testing |
| O-01 | Home ticker motion | A | Owner chose continuous scrolling (2026-11-28). Implemented cheaply: one pre-rendered strip moved on the GPU at a slow fixed speed. It stops in Always-On, Night, overlays, other pages and whenever there is no data. Clock stays minute-aligned (P-02) |
| O-02 | Weather provider | A | Owner delegated the choice (2026-11-28): **Open-Meteo**. No key or account, forecasts from national weather models, small JSON, one call every 30 min while the screen is on, last response cached. Attribution "Weather data by Open-Meteo.com" replaces the AccuWeather line. Home Assistant stays optional for later |
| O-03 | Keyboard | A | Owner chose the custom keyboard (2026-11-28). Built as the Space Black input method. The stock keyboard (AOSP LatinIME) stays installed as the fallback; see O-04 |
| O-04 | Fallback launcher and keyboard | A | Owner decision (2026-11-28): after 0.1.0 was installed, Trebuchet and LatinIME were disabled (`pm disable-user`), not uninstalled, so Space Black is the only Home app and keyboard. If Space Black fails, the Echo drops to FallbackHome with no keyboard, and recovery is over adb. Rollback is in `spaceblack/launcher/README.md` |
| O-05 | Remove Android's system bars (navigation bar later restored for apps, O-06) | A | Owner decision (2026-11-28): Android's status and navigation bars came back for about 3 s whenever a swipe started at the top or bottom edge, over Space Black's drawer, Quick Controls and notifications, and an app can't block that. A framework overlay (`spaceblack/system-overlay/`) sets the navigation bar off and both bars to zero height. SystemUI keeps running for the adb authorization prompt, system dialogs and the wallpaper; disabling SystemUI was ruled out. Other apps lose on-screen navigation. Installed from TWRP after a verified Kiosk Satellite backup; switched on and off with `cmd overlay` |
| O-07 | Root | A | Owner decision (2026-11-28): Rooted debugging on for `adb root`, and Magisk 31.1 (official GitHub release, hash checked) patched into the boot partition for app root. Each app's root request is approved in Magisk. Rollback: write the verified 2026-11-28 boot backup back. See `docs/root-magisk.md` |
| O-06 | Navigation in other apps and on Space Black | A | Owner decisions (2026-11-28): one native navigation bar throughout the system, including Space Black's own screens. SystemUI's bar is styled like Space Black: in apps each app's own navigation bar colour shows behind it, as on stock Android, with icons switching to dark on light colours (owner, 2026-11-29; it was Space Black's brushed texture in every app), grey flat icons, Space Black's press effect and highlight for the current screen, Android's standard click plus Space Black's tick on every press, like Space Black's own buttons (owner, 2026-11-29), the bar rising and fading in with the page's 220 ms fade rather than on Android's slower animation, and on a swipe up the clock lifting with the finger and sliding up out of view as the drawer rises into place (owner, 2026-11-29), buttons centred at y 426 over Space Black and y 450 in apps (82 px bar window, apps give up 60 px); since 2026-11-29 the icons are 30 px and centred at y 444 everywhere, so the bar never jumps between Space Black and apps, the drawer panel ends at y 408 with the bar centred below it, and side buttons such as Clear All sit level with it at y 416 to 472 (owner). Every panel is solid #2E2F34 rather than #303136 at 78% over the grain, and the Alarms, Timer and Launcher pages fill the screen in that colour like regular apps, without cards (owner, 2026-11-29). The same spacing applies everywhere (owner, 2026-11-29): every Space Black page panel ends at y 408, including Timer and Alarm Edit above their side buttons, and apps give up 72 px so they end at y 408 too (system overlay version 4). The styling is a patched SystemUI (`spaceblack/systemui-patch/`, signed with the build's public AOSP platform test key) plus overlays; Space Black's own row was removed and its pages ask for the bar instead. Earlier the same day: Android's navigation bar is back in apps, restyled to match Space Black (`spaceblack/navbar-overlay/`: Space Black's Back, Home and Multitask icons at x 372 / 480 / 583, 60 px tall), so apps such as Settings and Magisk end above it. Chosen over a Space Black row drawn over apps, which covered their bottom tabs, and over an auto-hiding handle. Space Black is the recents provider (`config_recentsComponentName`, `RecentsProxyService`), so Multitask opens Space Black's Recent Apps; since 2026-11-30 (owner) a static overlay installed as a Magisk module (`spaceblack/recents-overlay/`) gives it the framework Recents role too, so Recent Apps shows live task snapshots and reopens the previewed task, falling back to app icons without it; SystemUI requires a system app for that role, so Space Black is also installed in `/system/product/app` (owner approved). Space Black shows the bar on full pages and hides it on the clock and overlays such as Quick Controls. Since 2026-11-29 (owner) it hides it through the SystemUI patch rather than through Android, so Android always counts the bar as shown over Space Black and an edge swipe there brings nothing up, and full-screen apps keep Android's swipe up from the bottom to show the bar for a few seconds. The static gesture overlay (`spaceblack/gesture-overlay/`, 2026-11-28), which zeroed the edge-swipe zones for every app, was removed from the Echo and stays in the repository as a fallback |
| O-08 | Display orientation | A | Owner decision (2026-11-30): everything stays landscape. Auto-rotate is off with the rotation locked at 0 (`wm set-user-rotation lock 0`), and the display ignores app orientation requests (`wm set-fix-to-user-rotation enabled`, saved in `/data/system/display_settings.xml`). Portrait-only phone apps open upright in a centred 240 × 480 column. The lock was briefly turned off the same day, because a music app's full-screen player was then too narrow; that app is now kept in landscape per app instead (O-09). Apps choose phone or tablet layouts from the screen size in dp, not from the `tablet` build label, and the Echo is about 394 dp tall. Undo with `wm set-fix-to-user-rotation disabled` and `wm set-user-rotation free` |
| O-09 | Per-app overrides (Xposed) | A | Owner decision (2026-11-30): Magisk's Zygisk is on, with the Vector framework (v2.2, the maintained LSPosed fork, official JingMatrix/Vector release, SHA-256 checked) as a Magisk module, and App Settings Reborn 1.7 (LSPosed's official module repository, signed CN=Blue cat) scoped only to the app that needs it, set to Always landscape. Magisk's DenyList hides root from the streaming apps. Vector's status notification is off. It costs about 30 MB of RAM (`vectord`). See `docs/root-magisk.md` for checks and rollback |
| D-12 | Final typeface | A | Owner delegated the remaining choices (2026-11-28). Working typeface **Inter** (closest to the original mockups, best small-size legibility, true tabular digits). Used in previews and the APK. Can still be swapped in one place (`Fonts.inter`, `tokens.css`) |
| P-01 | Home gestures: swipe up = app drawer, down = Quick Controls, left/right = Smart Home / Music pages; Back/Home/Multitask only on secondary pages | A | Confirmed by the approved gesture map: swipe **right** = Music, swipe **left** = Smart Home. Wallpaper stays still while pages slide. No permanent buttons or tabs on Home |
| P-02 | Clock without seconds (minute-aligned redraw); automatic Night Mode from the light sensor (verified working) | P | Performance + calm display |
| P-03 | Static brushed grain asset (`assets/grain_brushed_960x480.png`) under slightly translucent panels; no live blur | P | Implemented in previews |
| P-04 | Minimum text 16 px native (~13 dp); minimum touch target 56 px (~46 dp) | P | Legibility at arm's length |
| P-05 | Night Mode: near-black screen, dim warm-gray clock, alarm line only, screen brightness 1% (`previews/screens/night.png`) | P | Designed by Claude, not in the references |
| P-06 | Launcher Settings: section list left, detail right, with a Setup checklist for the permissions the launcher uses (`launcher-settings.png`) | P | Designed by Claude. Hidden Apps and Voice Assistant sections follow the approvals |
| P-07 | Quick Controls header gains a bell (opens Notifications) beside the power icon | P | The references give no route to the notification center. Banner taps also open it |
| P-08 | Drawer shows three internal entries: Alarms, Timer, Launcher | P | KS ships no clock app, and Launcher Settings needs an entry point |
| P-09 | Alarm editor right panel: Label, Sound, Snooze, Gradual volume (Vibration replaces Gradual volume only on hardware with a vibrator) | P | Gradual volume is an approved feature (D-18) without an approved row |
| P-10 | Timer with no running timer shows hour, minute and second wheels (the alarm editor's wheel) with Start, and the preset durations (1, 3, 5, 10, 15, 30 min) below | A | Owner approved 2026-11-29 (`previews/screens/timer-set.png`); the references show only the running state |
| P-11 | Recent apps cards show the app icon instead of a live snapshot | P | Task snapshots need system privileges. The system recents screen stays available through the accessibility service |
| P-12 | Keyboard symbols page 2 (`kb-symbols2.png`) | P | Part 1 says "design sensibly" |
| R-01 | Reconstructed PNG ZIP as a reference | R | Never use |

## Part 5 — Preview inventory

| Preview | Files (`spaceblack/design/previews/`) | Status |
|---|---|---|
| Typography comparison: draft Home + type-in-context sheet (timer, alarm, settings, actions, nav) in Inter (A), Roboto (B), Manrope (C), IBM Plex Sans (D) | `typography/compare_home.png`, `typography/compare_detail.png`, single screens `home_*.png`, `detail_*.png`; sources `src/home.html`, `src/detail.html`, `src/compare.html`, `src/tokens.css` | For review (layouts are drafts for type evaluation only, not layout proposals) |

| **Full screen set (47 screens)**, faithful to Part 6 approvals, Inter, sample data marked: Home (+ timer), five voice states, Always-On, Night (P-05), Now Playing, Smart Home, drawer, context menu, Quick Controls, alarms, editor, wake-up, timer, markets, weather, Settings theme (D-22), Launcher Settings (P-06), Hidden Apps, notification banner, center, empty, recents, empty, power, volume, five dialogs, QWERTY, symbols, symbols 2 (P-12), numeric, long press, text selection, loading, toasts, inputs, selection controls, sliders | `screens/<id>.png`; source `src/screens.html` + `src/screens.js`, `src/components.css`, `src/icons.js` | For owner review. Matches the APK (Part 7) |

Pipeline: HTML/CSS sources → `tools/render.ps1` (headless Edge, exact 960 × 480) → PNG; textures from `tools/make_grain.ps1` (deterministic);
fonts in `fonts/` with OFL licences and hashes (`fonts/SOURCES.txt`).
On Linux/macOS: `node tools/render_all.mjs` renders every screen with Playwright and flags clipped text. `node tools/export_icons.mjs <res>` turns `src/icons.js` into the APK's vector drawables, so previews and the app share one icon set.

## Part 6 · Approved details from the original references (reviewed 2026-11-28)

Source: the owner's original design-discussion screenshots (44 images), extracted mockups and reference index, kept unchanged in the local backup `backups/SpaceBlack/reference_pack_2026-11-28/` (gitignored, never published: the screenshots hold chat history, a location and embedded metadata). File names below refer to `originals/`. Later approvals supersede earlier proposals. Reference mockups were rendered by the chat app at phone size, so they set composition, hierarchy and behaviour. Exact geometry comes from Part 1 or from new native previews. Sample data in the mockups is illustrative.

### Superseded drafts
IMG_7371, IMG_7372 and IMG_7374 are early simplified drafts. Do not use them where a later version exists. They show a power menu with a Cancel link and square buttons, a combined volume and brightness overlay, an "EDITALARM" editor with large Cancel / Save Alarm buttons, a timer with Pause left and red Cancel right, and a context menu with Rearrange. All of these were replaced (see below and Part 1).

### Shared header and typography (IMG_7353, IMG_7354)
Section header: uppercase, bold 700, 22 px native height, 4.8 px letter spacing, soft silver #D8D8DC, upper left. Time upper right in bold. It is a quiet label, not a screen title. The same header component is used on every screen. Home keeps its own clock and date styling. Exception: the alarm wake-up screen shows the date in place of the time.

### Home (IMG_7347, 7349, 7350, 7364, 7376)
- Static brushed titanium wallpaper, slightly darker toward the bottom. The final asset is a high-resolution brushed titanium image with no live effects.
- Upper left: weekday (primary) over date (secondary). Upper right: weather icon, temperature, and the condition tucked under the degree sign on the temperature's baseline (owner, 2026-11-29), then H / L below.
- Centre: large clock (hours:minutes, no seconds), the digits sit 10 px above screen centre (owner, 2026-11-29). Below it a secondary line with the next alarm and a running timer, no AM/PM (owner, 2026-11-29) ("AM · Alarm 7:30 AM").
- A running timer also appears beneath the clock beside the next alarm (IMG_7372 note, kept by later approvals).
- Bottom: translucent market ticker strip that blends into the wallpaper, with no dividing line. Five symbols with signed percent change in muted green or red. Categories Indexes, Crypto and Stocks, with page dots. Ticker motion is open (O-01).
- Tap the ticker to open the Financial Dashboard. Tap the weather to open the Weather Dashboard.
- Overlays such as volume, toasts, notification banners and the voice light bar appear on top of Home without moving it.

### Always-On Display (IMG_7348)
Clock dimmed to gray, with weekday, date and the alarm line. No weather, ticker or texture. Tapping the screen restores the texture, weather and ticker with a short fade (dim timing 400 ms).

### Gesture map (IMG_7362, IMG_7363)
Swipe right from Home: Now Playing. Swipe left: Smart Home. Swipe up: App Drawer. Swipe down: Quick Controls. Music and Smart Home are pages next to Home, not separate apps. The wallpaper stays still while the interface slides (250 ms). No permanent navigation buttons or tabs on Home.

### App drawer (IMG_7351, IMG_7380)
APPLICATIONS header. One translucent panel with a 5 × 2 grid of app icons and names per page, page dots below. Real app icons keep their recognisable colours, reduced about 20% in brightness and slightly in saturation. Brightness and saturation are adjustable in Launcher Settings. Wallpaper, panel transparency, typography and spacing match Home.

### Now Playing (IMG_7353, IMG_7363)
NOW PLAYING header. One panel: square album artwork on the left. On the right: track title (large, bold), artist, album, a progress bar with elapsed and total time, previous / play-pause / next, then a speaker icon with a volume slider and percent. Connected through Android MediaSession. Empty state uses the shared empty-state pattern.

### Quick Controls (IMG_7354)
QUICK CONTROLS header, time and a power icon upper right that opens the power menu. Four toggle tiles in a row, each with icon and one-line label: Wi-Fi, Bluetooth, Auto Bright, Silent Mode. Active tiles use blue-gray fill. Inactive tiles use graphite. Below them, brightness (sun icon) and volume (speaker icon) sliders with percent on the right. A grab handle at the bottom edge closes the panel. The controls panel fills the sheet down to 14 px above the handle, which sits 12 px above the bottom edge, with the tiles and sliders spaced out to match, the sliders 24 px closer to the tiles (owner, 2026-11-29). Labels stay on one line ("Auto Bright", not "Auto Brightness"). Sliders follow the shared slider component below (blue-gray fill, silver thumb), which was approved later than this mockup.

### Smart Home (IMG_7355, IMG_7356)
SMART HOME header. 3 × 2 grid of rounded tiles inside the shared panel. Each tile: line icon upper left, state upper right (for example 75%, Off, On, 70°, Turn Off), name lower left. Active devices use a muted warm accent on icon and state. Inactive devices are gray. Tap toggles, long-press opens detailed controls. Devices are user-selectable and reorderable, and the grid adapts to the connected devices. Includes an All Lights tile. Controls come from Home Assistant later. Never show simulated success.

### Alarm list (IMG_7356)
ALARMS header. One row per alarm: large time with small AM/PM, label (primary) and repeat days (secondary), switch on the right. Disabled alarms show dimmed time. An Add Alarm row with a plus icon closes the list. Tap an alarm to open the editor.
Supports multiple alarms with individual switches, custom names and repeat days, custom sounds and volume, adjustable snooze, optional gradual volume increase.
Reliability (non-negotiable): alarms work offline, survive restarts, and fire regardless of Silent Mode, Night Mode or Home Assistant state. Use Android alarm scheduling.
The mockup shows a muted green switch. Use the later approved shared switch (blue-gray when on).

### Alarm wake-up (IMG_7358)
ALARM header, full date upper right. Alarm label centred above a very large time with small AM/PM. Two equal buttons: "Snooze (9 Min)" on one line, graphite, with the duration in a smaller, lighter weight, and "Stop Alarm" in muted red. Labels vertically centred. Keep it simple.

### Alarm editor and timer, refinements to Part 1 (IMG_7377, IMG_7378)
- Editor header EDIT ALARM. Left panel: three-column wheel (hours, minutes, AM/PM) with the selected row in a raised band and neighbours faded, plus circular day chips M T W T F S S below (selected blue-gray). Right panel rows: Label, Sound, Snooze with values and chevrons, then Vibration switch (only if the hardware supports it). Bottom: Cancel (graphite) left, nav centre, Save (blue-gray) right. No vertical scrolling.
- Timer: label above a large countdown in the Home clock typeface, thin blue-gray progress bar, "7:30 total" below. Bottom: Cancel (graphite) left, nav centre, Pause (blue-gray) right. Pause becomes Resume. Countdown continues off-screen.

### Financial Dashboard (IMG_7359)
MARKETS header. One translucent panel split into three columns, Market Indexes, Crypto and Stocks, separated by 1 px vertical dividers at 16% opacity. Each column lists five symbols matching the Home ticker, with price and signed percent change in muted green or red. Footer: market status ("Market Closed") left, "Last Updated" time right. Data provider not chosen.

### Weather Dashboard (IMG_7360)
WEATHER header. One panel with a vertical divider. Left: location, large temperature with condition icon, condition, H / L, feels like, humidity and wind. Right: "5-Day Forecast" with evenly spaced columns of day, icon, high (primary) and low (secondary). Footer: provider attribution left ("Powered by …"), "Last Updated" right, clearly separated. Consistent margins, evenly spaced columns, aligned temperatures. Provider open (O-02).

### Voice assistant overlay (IMG_7364 to IMG_7370)
- No rectangular panel or border. The current screen stays visible with less dimming than a dialog.
- A thin light bar along the bottom edge with a soft blue and violet glow that fades into the background. It is a deliberate exception to the muted palette, kept soft and low in saturation.
- A fluid waveform (no bar meter) sits on the light bar. Transcription and responses are centred above it, with a secondary line where needed.
- States share the same area: Listening uses audio-reactive waves. Processing flattens to a thin line with a pulse moving side to side, with no spinners or bouncing dots. Speaking brings the waves back, synced to speech. Success contracts to a small muted green check, then fades. Error shows a small muted red indicator and a short message ("Unable to connect. Try again."). When idle it settles to a gentle glow.
- Assistant preferences live in Launcher Settings → Voice Assistant. Backend, wake word and speech recognition stay undecided.

### Android Settings theme, proposed (IMG_7361)
SETTINGS header, search field, then the native category list in a translucent panel: silver monochrome line icons, title with subtitle, chevron, thin dividers. Native structure, vertical scrolling and submenus stay as they are. Every existing setting is kept. Applied through resource overlays where LineageOS supports them. Appearance changes only.

### Notifications, refinements to Part 1 (IMG_7381)
Banner: app icon tile, then a small uppercase meta line ("CLOCK · NOW"), bold title and body, X upper right. Center cards: icon tile, small uppercase app name, bold title, secondary body, timestamp upper right. Icon tiles are about as tall as the text block. Header NOTIFICATIONS, Clear All bottom right.

### Dialogs, refinements to Part 1 (IMG_7383 to IMG_7385)
Background dims with the underlying screen still visible. Dialogs have no navigation bar. Back dismisses without performing the action. The icon sits in a small circle above the title. Error dialogs use a muted red icon with a blue-gray recovery action ("Try Again") beside a graphite Dismiss. Permission dialogs are taller with three stacked choices, the first in blue-gray.

### Multitask, refinements to Part 1 (IMG_7386)
RECENT APPS header. Each card has its app icon and name above it. The centre card has a light outline, adjacent cards are dimmed and clipped at the screen edges. The Multitask nav button is highlighted. A carousel rather than a grid suits the 2:1 screen.

### Keyboard and text, refinements to Part 1 (IMG_7382, IMG_7389, IMG_7390)
Keyboard sits under a full-width input field with the shared header. The action key shows a search icon in search fields. Numeric keyboard: 4 × 4 large keys with Backspace, minus and plus in the right column and a blue-gray check as the confirm key. Text selection menu: Cut, Copy, Paste and Select All, separated by thin dividers. Options depend on whether the text is editable and on clipboard content. The owner left key behaviour details to Claude ("Keys do what you think is best").

### Feedback and controls, refinements to Part 1 (IMG_7391 to IMG_7395)
- Toast variants share one shape and differ only in icon and colour: success (check, muted green), information (i, silver), warning (triangle, muted amber), error (!, muted red).
- Empty states: Clear All hidden when empty. The same pattern covers hidden apps, search, music library and smart home.
- Switches: on is a blue-gray track with the silver thumb on the right. Off is graphite with a muted thumb on the left. Checkbox and radio symbols carry state without relying on colour.
- Panels can hold small uppercase muted group labels (SWITCHES, CHECKBOXES, RADIO BUTTONS).
- Slider rows: line icon left, label above the track, percent right. Blue-gray fill, silver thumb, larger invisible touch area.
- IMG_7395's interactive controls are demonstrations, not visual specifications.

### Navigation and motion, consistency review (IMG_7387, IMG_7388)
| Interaction | Behaviour |
|---|---|
| Back | Return, or dismiss the current overlay |
| Home | Return to the main clock screen |
| Multitask | Open recent apps |
| Swipe right / left from Home | Music / Smart Home |
| Swipe left on notification | Dismiss notification |
| Swipe up on recent app | Dismiss app |
| Long-press app | App context menu |
| Tap outside temporary overlay | Dismiss where appropriate |

Animation defaults: button press 80 ms, notification 180 ms, dialog open/close 180 ms, app drawer 220 ms, Home page swipe 250 ms, multitask 220 ms, screen dimming 400 ms, volume overlay timeout 3 s. Animate opacity and translation only, hardware-accelerated. No real-time blur. The review counted 26 approved interface components.

### Not defined by the references
Launcher Settings (beyond Hidden Apps, Voice Assistant and icon brightness/saturation) and Night Mode artwork are not in the references. Do not infer them. They need fresh proposals and approval.

### Reference index
| Screen | Original | Crop |
|---|---|---|
| Home (active, ticker categories) | IMG_7347, 7349, 7350 | |
| Always-On | IMG_7348 | |
| App drawer | IMG_7351 | |
| Header typography, Now Playing | IMG_7353, 7363 | |
| Quick Controls | IMG_7354 | |
| Smart Home | IMG_7355, 7363 | |
| Alarm list | IMG_7356 | |
| Alarm wake-up | IMG_7358 | |
| Financial Dashboard | IMG_7359 | |
| Weather Dashboard | IMG_7360 | |
| Android Settings theme | IMG_7361 | |
| Gesture map | IMG_7362 | |
| Voice overlay and states | IMG_7364, 7366, 7368, 7369, 7370 | |
| Power menu | IMG_7375 | power_menu |
| Volume overlay | IMG_7376 | volume_overlay |
| Alarm editor | IMG_7377 | alarm_editor |
| Timer | IMG_7378 | timer |
| App context menu, Hidden Apps | IMG_7380 | hidden_apps |
| Notifications | IMG_7381 | notification_banner, notification_center |
| QWERTY keyboard | IMG_7382 | keyboard_qwerty |
| Confirmation and destructive dialogs | IMG_7383 | confirmation_dialog, destructive_dialog |
| Permission, install, error dialogs | IMG_7384, 7385 | permission_dialog, installation_dialog, error_dialog |
| Multitask | IMG_7386 | multitask |
| Navigation and animation review | IMG_7387, 7388 | |
| Numeric, symbols keyboards | IMG_7389 | keyboard_numeric, keyboard_symbols |
| Long press, text selection | IMG_7390 | keyboard_long_press, text_selection |
| Loading, toasts, empty states | IMG_7391, 7392, 7393 | loading, toast_success, empty_notifications, empty_multitask |
| Inputs, selection controls, sliders | IMG_7394, 7395 | text_fields_dropdowns, selection_controls, sliders |
| Superseded drafts | IMG_7371, 7372, 7374 | |

## Part 7 · Implementation status (2026-11-28)

Native launcher in `spaceblack/launcher/` (Kotlin, framework views, no AndroidX at runtime, minSdk 30). Version 0.1.0 compiled cleanly, lint reports no errors, and a Robolectric test opens 18 screens at 960 × 480 and writes screenshots that match the previews. It was installed on the Echo on 2026-11-28, set as Home with every permission granted over adb, and started without crashes. Install steps, permissions and rollback are in `spaceblack/launcher/README.md`. Android's status bar is removed by the system bars overlay (O-05); its navigation bar is kept for other apps and restyled (O-06). Version 0.1.1 (same day) adds tap feedback to every control, makes Home always return to the clock and fixes the Quick Controls percent labels. On-device screens were compared with the previews on 2026-11-28; the differences are listed in [`spaceblack/design/device-comparison.md`](spaceblack/design/device-comparison.md). The tap sound is proposed and awaits owner approval.

| Area | State |
|---|---|
| Home, gestures, Always-On, Night, screensaver, drawer, context menu, Hidden Apps, Now Playing, Smart Home (Home Assistant), Quick Controls, alarms, timer, dashboards, notifications, dialogs, toasts, empty states, controls, keyboard | Built |
| Recent apps | Built with icons, no snapshots (P-11) |
| Power menu | Sleep built (accessibility service). Restart and Shut Down need root or system privileges and say so honestly |
| Volume overlay | System-wide with the accessibility service, in-app otherwise |
| Voice overlay | Visual states built. No backend selected |
| Android Settings theme, permission and installer dialogs | Not started (need resource overlays or system integration) |

Performance notes: the clock redraws once a minute; the only continuous animation is the ticker, which stops whenever it isn't visible. The wallpaper is drawn once into a cached bitmap. Network refreshes run on one low-priority thread, only while the screen is on: weather every 30 min, markets every 15. The release APK is 726 KB.
