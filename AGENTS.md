# Shared project instructions

The main project documents cleaning up the Echo Show, replacing the stock Fire OS experience and testing which bundled services the device needs. Space Black Custom Launcher is a follow-on project. Claude Code and ChatGPT use this checkout for source and design changes. Read README.md for implementation status and DESIGN.md for the design decision register. Record a decision in the register when the owner approves it. Keep personal device records in the private workspace.

## Design process

Maintain editable sources beside native-size 960 × 480 previews. Inspect icons, clipping, typography, touch targets and contrast before requesting approval. Mark proposed layouts and sample data clearly. After implementation, compare the device screenshot with the approved preview. The owner approves appearance, major architecture decisions and system changes.

## Device and publication

Keep Trebuchet installed and restorable over adb as the fallback launcher. It may be disabled while Space Black is Home (DESIGN.md O-04). Verify the target and backup coverage before any device write. Keep partition images, firmware, device identifiers, diagnostics, credentials and signing material off GitHub. Review staged paths, text, binary provenance and Git history before publishing. Keep font license files with the redistributed fonts.

Publish device milestones in docs/device-history.md using aggregate results. Keep individual hardware investigations, test recordings and backup manifests local. Review launcher reference images for account information, notifications and embedded metadata before uploading.
