<img src="images/logo.png" width="150" align="left"/>

## re:extera
*[Licensed under the GNU General Public License v3.0](LICENSE)*

Plugin for exteraGram that adds ghost mode, deleted message recovery, and various other features. Loaded at runtime via DEX injection.

[![Channel](https://img.shields.io/badge/Channel-Telegram-blue.svg)](https://t.me/shikaatuProjectsLog)
[![Download](https://img.shields.io/badge/Download-latest-green.svg)](https://github.com/fossSquad/re-extera/releases/latest)

### Features
- **Ghost mode** — hide online status, typing indicator, read receipts, and story views
- **Spy** — save deleted messages, self-destructing messages, message history with custom markers
- **re:forward** — pseudo-forward messages from chats where forwarding is restricted
- **Shadowban** — hide specific user's messages or entire dialogs
- **Local Premium** — unlock premium-like features locally
- **Filters** — advanced message filtering

### Screenshots
| Main menu | Ghost mode | Spy | Other |
|---|---|---|---|
| <img src="images/1.jpg" width="140"/> | <img src="images/2.jpg" width="140"/> | <img src="images/3.jpg" width="140"/> | <img src="images/4.jpg" width="140"/> |

### Building

**Requirements**
- Android SDK (compileSdk 37)
- Android NDK
- JDK 21
- Python 3.11
- Node.js + pnpm

```bash
git clone https://github.com/fossSquad/re-extera.git
cd re-extera
git submodule update --init --recursive --depth=1

# exteraGram sources are built as a composite build.
# Create libs/exteraGram/API_KEYS (dummy values are enough for compiling the plugin);
# see libs/exteraGram/README.md for the format.

# (Optional) Install TypeScript loader dependencies (required once for Inugram before building loader)
pnpm --dir loader/typescript install

# Build both loader plugins (or use -Ptarget=python / -Ptarget=typescript to build individually)
./gradlew buildPlugin

# Build DEX
./gradlew buildDex
```

Output will be at `build/dex/classes.dex`, `build/plugin/loader.plugin`, and `build/plugin/loader.inu.js`. The CI also produces builds automatically — grab latest from [Actions](https://github.com/fossSquad/re-extera/actions) (dev) or [Releases](https://github.com/fossSquad/re-extera/releases) (stable).

### Installing
1. Install the loader ([exteraGram Python loader](https://github.com/fossSquad/re-extera/releases/latest/download/loader.plugin) or [Inugram TypeScript loader](https://github.com/fossSquad/re-extera/releases/latest/download/loader.inu.js))
2. The plugin will download and load the DEX automatically
3. Switch between dev (nightly) and release (stable) channels in plugin settings

### Dev builds
Latest dev builds are available as CI artifacts. Set the plugin channel to **Dev** to auto-update from the latest commit — no manual download needed.

### Credits
- [@bleizix](https://github.com/bleizix) — original idea and implementation
- [@shikaatux](https://github.com/logopek) — plugin engine, loader, and ongoing development
- [exteraGram](https://github.com/exteraSquad/exteraGram) — plugin runtime
