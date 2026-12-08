# Drift for Huawei (fork of DriftWM for Android)

Based on [StepaandAlex69/DriftWM-for-Android](https://github.com/StepaandAlex69/DriftWM-for-Android) (V6 and later commits),
which is an Android port of [DriftWM](https://github.com/malbiruk/driftwm). GPL-3.0, see `LICENSE`.
All credit for the launcher itself goes to its authors. This fork adds the things below.

## What is added

- **Voice assistant.** Microphone button at the top right of the home screen: opens a bottom sheet with an
  animated orb (tap to talk), what was heard, the answer, tappable suggestions, a text field (works without any
  speech service) and the last exchanges. Russian and English. Commands: open an app, back, home, recent apps,
  notifications, quick settings, lock, screenshot, flashlight, volume, time, Wi-Fi, Bluetooth, settings, themes.
- **Omarchy-style themes.** 29 complete looks: Tokyo Night, Catppuccin, Catppuccin Latte, Gruvbox, Gruvbox Light, Nord,
  Rose Pine, Kanagawa, Everforest, Osaka Jade, Matte Black, Ristretto, Ethereal, Hackerman, Flexoki Light, Dracula,
  One Dark, Monokai, Ayu Mirage, GitHub Dark, Nightfox, Synthwave 84, Solarized Dark and Light, Miasma, Vantablack,
  White, Lumon, Retro 82. One choice recolours the
  canvas, dots, cards, dock, app list and the assistant. Pick in Drift settings > Omarchy themes, from the long-press
  menu on the microphone, or by voice ("next theme", "theme Nord", "light theme"). The original six themes and all
  manual colour/background settings are unchanged.
- **Workspace fine-tuning** (Drift settings > Workspace fine-tuning): corner roundness, card opacity, border
  thickness, shadow, icon size, app names on/off, dot grid (on/off, size, brightness, spacing), darkening of a
  background picture, dock opacity. Live preview, one button resets it all. Only the look changes; layout and gestures
  (the Rust core) are untouched, and the defaults equal the original look.
- **System actions** (recent apps, notifications, quick settings, lock, screenshot) through the optional
  *Drift previews* accessibility service, for firmware (e.g. EMUI) whose own gestures may not work with a third-party home app.
- **Huawei helper**: long press on the microphone > "Battery and autostart (Huawei)".
- **One-file APK build** on GitHub (`.github/workflows/build-apk.yml`), result in *Releases*.

Palettes follow the well-known colour schemes the Omarchy themes are built on; they are not copies of Omarchy files.
See `КАК_СОБРАТЬ_APK.md` (Russian) for the step-by-step build instructions.
