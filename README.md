# ColdShell

ColdShell (`com.droidjunkie.multitool`) is an open-source, local-first Android power-user and kernel telemetry tool I’ve been building for people who actually want control over their phones without bloated UI or background tracking.

Everything runs offline and independently right on your device—no Shizuku required, no accounts, no analytics, and no shady cloud sync.

- **Android:** 10.0+
- **Theme:** OLED black (`#000000`) Material 3 with flat pill-and-circle rows
- **License:** GPL-3.0
- **Support:** [Buy Me a Coffee](https://buymeacoffee.com/droidjunkij)

## Build Variants

I split ColdShell into two flavors so it stays easy to sideload while keeping Play Store packaging clean:

- **FOSS (`foss` flavor):** Free, open-source APK posted here on GitHub Releases. Built for direct sideloading with zero tracking.
- **Google Play (`play` flavor):** Signed release build formatted for Google Play distribution.

## Changelog

### v1.0.1 — December 2026
- Reworked the layout into a flatter, OLED-black Material 3 pill-and-circle design with cleaner section headers and zero internal numbering.
- Tightened up Wireless ADB pairing/reconnect handling and crash-log diagnostics.
- Cleaned up the repo structure, `.gitignore`, and release pipeline.

### v1.0.0 — Initial Release
- First public release of ColdShell (`com.droidjunkie.multitool`).
- Shipped core local-first tools backed by Room persistence under GPL-3.0, running independently without Shizuku, with optional support via [Buy Me a Coffee](https://buymeacoffee.com/droidjunkij).

## Support & Feedback

If ColdShell saves you some headaches or helps you dial in your setup, you can grab me a coffee here: https://buymeacoffee.com/droidjunkij. Bug reports and feature ideas are welcome through GitHub Issues or XDA.
