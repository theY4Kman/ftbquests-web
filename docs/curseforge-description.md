# FTB Quests Web

**Keep your FTB Quests book open on a second monitor or your phone while you play.**

FTB Quests Web is a client-side companion mod for [FTB Quests](https://www.curseforge.com/minecraft/mc-mods/ftb-quests-forge). It serves a live, read-only copy of your quest book as a web page. Open it in any browser and follow along without leaving the game.

## Features

- **Full quest map**: browse chapters and the quest map, with dependency lines between quests.
- **Quest details**: read descriptions, tasks and rewards.
- **Live progress**: status and progress text update in real time as you play.
- **Matches the game**: visibility, status, titles, icons and progress text all come from FTB Quests itself, so the page matches the in-game book. Quests the in-game book hides from you are never sent to the page.
- **Real item icons**: icons are rendered by the game, so modded items show their real textures.
- **Reload-friendly**: your chapter and quest selection is kept in the URL, so refreshing returns you to the same view.
- **Client-only**: nothing to install on a server.

## Supported versions

| Minecraft | Loader          | FTB Quests |
|-----------|-----------------|------------|
| 1.20.1    | Forge 47.x      | 2001.4.x   |
| 1.21.1    | NeoForge 21.1.x | 2101.1.x   |

Download the file that matches your Minecraft version and loader.

## Getting started

1. Install FTB Quests and its dependencies (FTB Library, FTB Teams, Architectury) for your Minecraft version.
2. Put the FTB Quests Web jar in your `mods/` folder.
3. Launch the game and join a single-player world.
4. Open <http://127.0.0.1:8765/> in a browser.

Before you join a world, the page shows "Waiting for a world...".

## Configuration

Edit `config/ftbquestsweb-client.toml`:

| Key           | Default       | Description                                 |
|---------------|---------------|---------------------------------------------|
| `bindAddress` | `"127.0.0.1"` | Address the web server binds to             |
| `port`        | `8765`        | Port the web server listens on (1 to 65535) |

### Opening the book on your phone

Set `bindAddress` to `"0.0.0.0"` and browse to your computer's local IP address on the configured port. The page has **no authentication**, so only do this on a network you trust.

## Good to know

- **Single-player only.** The mod is built and tested for single-player worlds. It is client-only and doesn't need to be on a server, but multiplayer servers are not supported yet.
- **Progress pauses when the game loses focus.** Single-player Minecraft pauses when its window loses focus, which stops quest progress while you look at the page on another monitor. Press `F3 + P` in game to toggle "pause on lost focus", or set `pauseOnLostFocus:false` in `options.txt`.
- **Port already in use?** The mod posts a one-time chat message and the page is unavailable until you change `port`.

## Links

- Source code and issue tracker: <https://github.com/theY4Kman/ftbquests-web>

## License and credits

- Mod code is MIT licensed.
- Page font: [Minecraft Font](https://github.com/IdreesInc/Minecraft-Font) by Idrees Hassan, under the SIL Open Font License 1.1.
