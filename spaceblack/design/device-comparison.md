# Device comparison · 2026-11-28

Space Black 0.1.1 on the Echo Show 5, compared screen by screen with the approved previews in [`previews/screens`](previews/screens). The device screenshots stay local (`logs/device-screens-2026-11-28/`) because they show live notifications and installed apps.

Twelve device screens were checked: Home, Quick Controls, Notifications, Power, Applications, Alarms, Timer, Recent Apps, Launcher Settings, Now Playing (empty), Smart Home (empty) and Home after a system Home press.

## Matches the preview

Power, Notifications, Alarms, Recent Apps, Now Playing and Smart Home empty states, the navigation row, headers, panels, the brushed background and the Inter typography all line up with the previews. Differences that come only from live data (times, weather, real apps, real notifications) aren't listed.

## Differences

| Screen | Device | Preview | Suggested action |
|---|---|---|---|
| Home | The clock digits look heavier and slightly larger | Lighter clock weight | Check the clock weight against the Inter variable font axis on the device |
| Home | The ticker sits on a visible dark band | The ticker has no band | Decide whether the band stays |
| Quick Controls | A bell (Notifications) icon sits beside Power | Power only | Keep (it is the only way to Notifications without a swipe) or remove; owner's call |
| Notifications | No Clear All button | Clear All bottom right | Expected: both live notifications are Android's permanent ones and can't be cleared |
| Applications | Real app icons (Files, Settings) at full colour beside Space Black's own tinted tiles | All tinted placeholders | Expected with the icon brightness slider at 100%; the D-15 default is 80% |
| Timer | Idle state with presets | Running state (Kitchen Timer) | Not comparable; the idle state has no preview |
| Launcher Settings | Setup section first; slider rows have no percent value | Appearance first; percent values beside the sliders | Add percent values to the sliders. Setup first is intentional (permissions) |
| Launcher Settings | The off 24-hour switch track is almost invisible against the panel | Track visible | Lighten the off track |
| Launcher Settings | New Touch → Tap sound row (0.1.1) | Not in the previews | **Proposed**: needs owner approval and a preview |

## Fixed during this check

- Quick Controls showed "100..." for volume (0.1.0). Fixed in 0.1.1.
- A system Home press didn't close an open Space Black page (0.1.0). Fixed in 0.1.1.
