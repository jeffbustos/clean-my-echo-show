# Space Black Custom Launcher

A smart-display launcher in development for the first-generation Amazon Echo Show 5 (2019, H23K37, `checkers`). The native panel is 960 × 480. This repository contains the editable design studies, their rendered previews and the Windows tools used to characterize the device.

![Draft Home screen with the Inter type study](spaceblack/design/previews/typography/home_inter.png)

Follow the device from stock Fire OS through two verified backups, TWRP and both LineageOS installations. [Device history and upstream credits](docs/device-history.md)

## What works today

| Area | Recorded or implemented result |
| --- | --- |
| Device platform | The November 26 project record reports migration from LineageOS 18.1 v0.9 to Kiosk Satellite 2026.11.2, followed by a successful recovery round trip. Trebuchet remains the fallback Home app. |
| Design previews | Home and a timer/alarm/settings detail sheet render from HTML and CSS. Each has Inter, Roboto, Manrope and IBM Plex Sans variants. The clock, weather and alarms use sample values. |
| Assets and rendering | The static brushed texture, palette, font files with their SIL licenses, PowerShell rendering scripts and ten rendered comparison images are included. |
| Device tooling | PowerShell and Android shell scripts cover inventory, diagnostics, backup verification, performance sampling, comparison and hardware checks. Device backups and run outputs stay on the operator's PC. |

## What still needs design or implementation

| Area | Next decision or deliverable |
| --- | --- |
| Typography and Home | Choose the typeface and approve the Home layout, navigation gestures, contrast and touch targets. The current studies evaluate typography. |
| Primary pages | Produce native-size previews for the app drawer, music, smart home, quick controls, always-on display, night mode, voice overlay and settings. |
| Secondary states | Preview the power and volume menus, alarms and timers, app actions, notifications, multitasking, keyboard, dialogs and input states. |
| Android launcher | Implement the Android HOME application and live data integrations after design approval. The repository currently contains no Android launcher build or APK. |
| Validation | Compare the implemented screens against approved previews on hardware and measure interaction, idle memory and power behavior. |

Open `spaceblack/design/src/compare.html` locally to compare the Home variants. Open `detail.html` to inspect the component study. The previews use local assets and require no build. The decision register distinguishes retained requirements from proposals and open questions. [Design specification](DESIGN.md)

For device work, the Windows scripts expect Android Platform-Tools under `tools/platform-tools/`. Consult the script header before use. Several scripts change settings, reboot or restore partitions. Preview work only needs a browser.
