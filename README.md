# GoL Screensaver

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.webp" width="50" align="right" alt="icon">

[![Lint](https://github.com/hbmartin/onyx-boox-screensaver-gol/actions/workflows/lint.yml/badge.svg)](https://github.com/hbmartin/onyx-boox-screensaver-gol/actions/workflows/lint.yml)
[![Test](https://github.com/hbmartin/onyx-boox-screensaver-gol/actions/workflows/test.yml/badge.svg)](https://github.com/hbmartin/onyx-boox-screensaver-gol/actions/workflows/test.yml)
[![CodeFactor](https://www.codefactor.io/repository/github/hbmartin/onyx-boox-screensaver-gol/badge)](https://www.codefactor.io/repository/github/hbmartin/onyx-boox-screensaver-gol)
[![Maintainability Rating](https://sonarcloud.io/api/project_badges/measure?project=hbmartin_onyx-boox-screensaver-gol&metric=sqale_rating)](https://sonarcloud.io/summary/new_code?id=hbmartin_onyx-boox-screensaver-gol)

GoL Screensaver is an app that generates and updates screensavers for Onyx Boox using [Conway's Game of Life algorithm](https://en.wikipedia.org/wiki/Conway%27s_Game_of_Life). Optimized for e-ink screens!

<img src="media/screenshot.webp" width="45%" /> <img src="media/screenshot2.webp" width="45%" />

## 🎨 Features
- Auto-updating screensaver based on Conway's Game of Life
  - Note that wallpaper will not update while the screen is locked, only on the next unlock -> lock.

- Customizable foreground and background colors (chosen specifically for color e-ink)
- Pattern picker for common Game of Life starting states, or paste your own [RLE](https://golly.sourceforge.io/Help/formats.html) pattern from [LifeWiki](https://conwaylife.com/wiki/)
- Optional auto-reseeding: when the board dies out or stagnates (a still life or period-2 oscillator), it restarts with fresh random noise
- Configurable settings: cell size, update interval, and cellular automaton rule (Conway's Life, HighLife, Day & Night, Seeds, Life without Death)
- Optional generation & population counter drawn on the wallpaper
- Optional upcoming-calendar overlay using calendars already synced to the device
  - Calendar access is read-only and opt-in; users choose exactly which visible calendars contribute
  - Event titles can appear on the lock screen. Private events are shown as “Busy,” and event details are never cached by the app
  - Calendar content refreshes with the normal wallpaper schedule or while the app is open; no separate background calendar job is scheduled
- Pluggable external bitmap overlays so other apps or tools (Tasker, Termux, KOReader, companion apps) can push PNG/WebP cards onto the screensaver
  - New overlays start disabled until opted in under **External overlays**; supports full-color or theme-tinted monochrome masks, card framing, corner stacking, and optional TTL expiration
  - Push-cached in no-backup storage so background updates never wake frozen apps; see [docs/EXTERNAL_OVERLAYS.md](docs/EXTERNAL_OVERLAYS.md) for the integration contract
- Works on non-Onyx Android devices too: sets the lock screen (and/or home screen) wallpaper instead of the Onyx screensaver
- Translated into German, Spanish, French, Russian, and Simplified Chinese

## 🏄 Usage
1. **Install the app** on your Android device from [F-Droid](https://f-droid.org/packages/me.haroldmartin.golwallpaper/), the [Releases Section](https://github.com/hbmartin/onyx-boox-screensaver-gol/releases/latest), or by building from source.
2. ⚠️ **Disable freezing** in order to for the game to self-update
   - Settings > Apps & Notifications > Freeze Settings > GoL Wallpaper (OFF)
   - **Note:** Updates happen at most every 15 minutes (configurable in Settings) and **only** with sufficient battery

3. **Launch the app**:
   - (Optional) Choose foreground and background colors in the app
   - (Optional) Pick a starting pattern 
   - (Optional) Open Settings to change the rule, cell size, update interval, or to show the generation & population counter
   - (Optional) Open Calendar overlay, grant read access, choose calendars, and select the horizon, corner, and size
   - (Optional) Tap "Generate Next Step" to advance the Game of Life and update your wallpaper

## 🤝 Contributing

[Pull requests](https://github.com/hbmartin/onyx-boox-screensaver-gol/pulls) and [feature requests / bug reports](https://github.com/hbmartin/onyx-boox-screensaver-gol/issues) are welcome!

This project uses Kotlin and Jetpack Compose with **no** 3rd party dependencies and is checked by [detekt](https://detekt.dev/) with [hbmartin's rules](https://github.com/hbmartin/hbmartin-detekt-rules).

1.  Fork the repository and `git clone`
2.  Create a new branch `git checkout -b cool-feature-name`
3.  Open in Android Studio, sync Gradle, and start hacking!
4.  Ensure checks are passing by running `./gradlew detektMain`
5.  Commit your changes `git commit -am 'Description of what changed'`
6.  Push to the branch `git push origin head`
7.  Create a new [Pull Request](https://github.com/hbmartin/onyx-boox-screensaver-gol/pulls)

### Project Structure
- `app/src/main/java/me/haroldmartin/golwallpaper/` – Main source code
  - `domain/` – Game of Life logic and patterns
  - `ui/` – Jetpack Compose UI components
  - `utils/` – Utility functions (saving wallpaper, color picking, etc.)

## ✍️ Authors

* [Harold Martin](https://www.linkedin.com/in/harold-martin-98526971/) - harold.martin at gmail dot com
* Triangle disclosure icon from [Compose Icons / Lucide](https://composeicons.com/icons/lucide/triangle)
* Inspiration from [WanderWall by fmeyer](https://github.com/fmeyer/WanderWall)

## ⚖️ License
[GNU General Public License v3.0](LICENSE.txt)
