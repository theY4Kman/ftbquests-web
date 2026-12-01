# FTB Quests Web

A client-side companion mod for [FTB Quests](https://github.com/FTBTeam/FTB-Quests) that serves a live, read-only copy of your quest book as a web page. Keep the book open on a second monitor or a
phone while you play: chapters, the quest map with dependency lines, quest descriptions, tasks, rewards and your
progress all update in real time as you play.

The mod runs only on the client and is never required on a server. Everything shown (visibility, status, progress
text, titles, icons) comes from FTB Quests itself, so the page matches the in-game book. Quests the in-game book
hides from you are never sent to the page.

## Supported versions

| Minecraft | Loader          | FTB Quests | Jar                                         |
|-----------|-----------------|------------|---------------------------------------------|
| 1.20.1    | Forge 47.x      | 2001.4.x   | `ftbquestsweb-<version>-forge-1.20.1.jar`    |
| 1.21.1    | NeoForge 21.1.x | 2101.1.x   | `ftbquestsweb-<version>-neoforge-1.21.1.jar` |

## Install

1. Install FTB Quests (and its dependencies: FTB Library, FTB Teams, Architectury) for your Minecraft version.
2. Drop the jar that matches your version (see above) into your instance's `mods/` folder.
3. Start the game and join a single-player world.
4. Open <http://127.0.0.1:8765/> in a browser. Before you join a world the page shows "Waiting for a world...".

The page keeps your chapter and quest selection in the URL hash, so reloading the page returns to the same view.

## Configuration

Client config (both loaders), `config/ftbquestsweb-client.toml`:

| Key           | Default       | Description                                  |
|---------------|---------------|----------------------------------------------|
| `bindAddress` | `"127.0.0.1"` | Address the web server binds to              |
| `port`        | `8765`        | Port the web server listens on (1 to 65535)  |

The page is unauthenticated. The default binds to localhost only; set `bindAddress` to `"0.0.0.0"` to open the book
from another device on your network, and only do so on a network you trust.

## Notes

- **Single-player only:** the mod is built and tested for single-player worlds. It is client-only and does not
  need to be on a server, but multiplayer servers are not supported yet.
- **Pause on lost focus:** in single-player, Minecraft pauses the game when its window loses focus, which stops
  quest progress from advancing while you look at the page on another monitor. Press `F3 + P` in game to toggle
  "pause on lost focus" (or set `pauseOnLostFocus:false` in `options.txt`).
- If the port is already in use, the mod posts a one-time chat message and the page is unavailable until you change
  `port`.
- Item icons are rendered by the game and served as PNGs, so modded items show their real icons.

## Building

The build is a Gradle multi-project:

- `common/`: Minecraft-free code (web server, live updates, JSON model, web UI) and its Java and front-end tests.
- `forge-1.20.1/`: the Forge 1.20.1 mod (architectury-loom).
- `neoforge-1.21.1/`: the NeoForge 1.21.1 mod (ModDevGradle). Each platform jar bundles `common`.

```
./gradlew build                      # both jars, all tests
./gradlew :forge-1.20.1:build        # build/libs/ftbquestsweb-<version>-forge-1.20.1.jar
./gradlew :neoforge-1.21.1:build     # build/libs/ftbquestsweb-<version>-neoforge-1.21.1.jar
```

Run Gradle under JDK 21 for the full build (the NeoForge 1.21.1 target needs JDK 21; set `JAVA_HOME` if your
default `java` is older). The Forge 1.20.1 target alone only needs JDK 17 or newer (it compiles to Java 17
bytecode), so `./gradlew :forge-1.20.1:build` is meant to work on JDK 17 (not tested here; JDK 21 is). The build also runs the front-end tests
(`node --test`, Node 22 or newer). Jars are written to each platform project's `build/libs/`.

## Credits and licenses

- Mod code: MIT (see `LICENSE`).
- Page font: [Minecraft Font](https://github.com/IdreesInc/Minecraft-Font) by Idrees Hassan, licensed under the SIL
  Open Font License 1.1 (see `common/src/main/resources/web/fonts/OFL.txt`).

## Releasing

Push a tag such as `v0.2.0`. The `Release` workflow builds both jars, creates a GitHub Release, and publishes to
Modrinth and CurseForge. Set the repository secrets `MODRINTH_TOKEN` and `CURSEFORGE_TOKEN` and the repository
variables `MODRINTH_ID` and `CURSEFORGE_ID`; a platform with no id or token is skipped. A tag with a suffix
(`v0.2.0-beta.1`) is published as a beta.
