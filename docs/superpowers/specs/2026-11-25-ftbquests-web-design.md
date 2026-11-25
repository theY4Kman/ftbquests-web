# FTB Quests Web — Design

Date: 2026-11-25

## Intent

A companion mod for FTB Quests that serves a live, read-only quest book as a web page,
meant to sit open on a second monitor while playing.

**Why:** the in-game quest book can only be opened when no other screen is open — checking
what a quest needs means leaving a crafting table, machine, or inventory. The web page lets
the player see the whole progression and inspect any quest without interrupting gameplay.

## Goals

- See the whole progression: every chapter (grouped as in-game) with completion progress,
  and each chapter's quest map.
- Inspect any quest's details — title, subtitle, description, tasks with live progress,
  rewards, dependencies — without hiding the map.
- Real-time: task progress, quest/chapter completion, and quest edits appear on the page
  without a reload, pushed from the game (no polling).
- Look and feel close to the in-game book: Minecraft font, FTB quest shapes, theme colors,
  real item icons.

## Non-goals (for now)

- Any actions from the page: claiming rewards, submitting items, ticking checkmark tasks,
  pinning quests.
- Dedicated servers / multiplayer / showing other players' or teams' progress.
- Authentication, privacy, remote access hardening.
- Editing quests from the page.
- Other Minecraft versions or loaders.

## Anti-goals

- **Reimplementing FTB Quests logic.** Visibility, locked/hidden rules, completion state, and
  text parsing must come from FTB Quests itself. If the page can disagree with the in-game book,
  that's a failure even if it works.
- **The page moving on its own.** Navigation is the player's; in-game events never switch the
  chapter or selected quest. Changes are signaled visually instead.
- Noticeable impact on game performance.

## Constraints

- Minecraft 1.20.1, Forge 47.4.10 (the player's instance). FTB Quests 2001.4.x
  (source: `1.20.1/main` branch of FTB-Quests), FTB Library 2001.2.x, Architectury 9.x.
- Singleplayer only: the mod runs in the game client, which hosts the integrated server.
  The mod is client-side only.
- Lives in its own repo: `~/programming/personal/ftbquests-web`.

## Approaches considered

**A. Read the client copy of the quest data, poll for changes (~4×/sec).** Exactly what the
in-game book shows; no hooks into FTB methods. Rejected: the player prefers push over poll.

**B. Read the server copy, react to FTB's server-side events (`ObjectCompletedEvent` etc.).**
Push-based via public events, but the server copy doesn't carry the player's view, so
visibility/lock rules would have to be reimplemented. Rejected: reimplementing logic is an
anti-goal.

**C. Read the client copy, push on mixin hooks into `FTBQuestsNetClient` (chosen).**
On the client, every quest update from the server funnels through static methods on
`dev.ftb.mods.ftbquests.client.FTBQuestsNetClient` (`updateTaskProgress`, `objectStarted`,
`objectCompleted`, `syncTeamData`, `claimReward`, `resetReward`, `editObject`,
`createObject`, `deleteObject`, `moveQuest`, `moveChapter`, `changeChapterGroup`,
`moveChapterGroup`, …). Injecting at the tail of these gives push notifications after FTB has
applied the change to its own data, which we then read. Chosen because it's push-based, reuses
all FTB logic, and the hook surface is small and stable (the class has changed 5 times since
2023; the 1.20.1 branch is in maintenance). A missing hook target fails loudly at launch,
naming the method.

## Design

### Overview

```
 FTB packet ──▶ FTBQuestsNetClient.xxx()  (FTB updates ClientQuestFile / TeamData)
                       │ @Inject TAIL (mixin)
                       ▼
               ChangeTracker.markDirty(kind)        [client thread]
                       │ end of client tick
                       ▼
       Snapshot builder: read ClientQuestFile + self TeamData
       → diff against last sent view → JSON messages
                       │
                       ▼
           HTTP server (JDK com.sun.net.httpserver)
           ├─ GET /            static page (from mod jar)
           ├─ GET /api/book    full snapshot JSON
           ├─ GET /api/events  Server-Sent Events stream
           ├─ GET /icon/...    rendered item/texture icon PNGs (cached)
           └─ GET /asset/...   game resources (font, FTB shape textures)
                       │
                       ▼
           Browser: plain HTML/CSS/JS (no build step, no libraries)
```

### Data source

Everything is read from `ClientQuestFile.INSTANCE` and its self `TeamData` — the same
objects the in-game quest book draws from. Visibility uses FTB's own checks
(e.g. `Quest.isVisible(TeamData)`, chapter visibility, hidden-until-deps), and statuses use
FTB's own progress/completion queries. All reads happen on the client thread.

**The page shows exactly what the book would show right now** (designer's call, following
from the anti-goal):
- Content the book hides is **omitted** from all JSON — never sent with a "hidden" flag —
  so nothing can be spoiled through the page or browser dev tools. Quests the book shows
  as locked (visible, dependencies unmet) are sent, with a locked status.
- Because a progress change can reveal or hide content, the progress step compares the set
  of visible quest/chapter ids too; if it changed, a full `book` snapshot is sent instead of
  a `progress` diff. If the selected quest disappears, the details panel clears.
- Editing mode is mirrored: when the player turns on FTB editing mode, the book shows
  editor-only content, so the page does too.

**Scope is full parity with the in-game book, achieved generically.** Tasks, rewards, and
quest objects are rendered through FTB's generic getters (title, icon, progress text,
claimed state, tooltip lines) rather than per-type code, so every task/reward type —
including other mods' — works without special cases. Included: chapter groups, quest links
(`QuestLink`, a quest appearing on another chapter's map), chapter decoration images,
optional/repeatable markers, dependency lines (respecting `hideDependencyLines`) and the
dependency requirement mode ("all of" / "any of" / "N of", from `DependencyRequirement`)
in the details panel. Not included: the pinned-quests panel and anything action-related.

### Change detection (hooks)

- A mixin injects at `TAIL` of the relevant `FTBQuestsNetClient` static methods and calls
  `ChangeTracker.markDirty(...)` with one of two kinds:
  - **progress**: `updateTaskProgress`, `objectStarted`, `objectCompleted`, `claimReward`,
    `resetReward`, `syncTeamData`, `syncLock`, `syncRewardBlocking`.
  - **structure**: `editObject`, `createObject`, `deleteObject`, `moveQuest`, `moveChapter`,
    `changeChapterGroup`, `moveChapterGroup`, `syncEditingMode`, `setEditorPermission`,
    `teamDataChanged`, `updateTeamData`; plus whenever a new `ClientQuestFile` is loaded
    (joining a world, `/reload`). On a new quest file or a resource reload, icon and asset
    caches are cleared too.
  - Leaving the world sends an empty "not in a world" `book`.
- At the end of the client tick, if dirty: rebuild the view.
  - **structure dirty** → build a full snapshot, send `book` event.
  - **progress dirty** → build the progress view (per-quest status, per-task progress,
    per-chapter counts, visibility), diff against the last sent one, send only changed
    entries as a `progress` event. Recomputing everything rather than just the touched object
    matters: completing one quest can unlock or reveal others.
- Coalescing per tick keeps bursts (e.g. a full resync) to one message.
- The client keeps ticking (and handling packets) while paused or with a screen open, so
  flushes still happen. Note for the player: with Minecraft's default "pause on lost focus",
  clicking into the browser pauses the singleplayer world — harmless for a reference page,
  and it can be toggled with F3+P.

### HTTP server

- JDK built-in `com.sun.net.httpserver.HttpServer`, started at client init, bound to
  `127.0.0.1` on port `8765` by default (both configurable in a Forge client config).
  If the port is taken, the mod logs an error and shows a chat message on world join
  instead of crashing; the game is unaffected.
- Runs on its own threads; it never touches game objects. It serves pre-built JSON strings
  published by the client thread (an atomic reference to the latest snapshot), and SSE
  messages queued per connected client.
- When no world is loaded, `/api/book` returns an empty "not in a world" state; the page shows
  a waiting message and fills in when the player joins.
- SSE: on connect, the server sends the current `book` snapshot first, so a reconnecting page
  is always consistent. Periodic comment pings keep connections alive. The browser's
  `EventSource` handles reconnects.

### JSON shape (sketch)

`book` snapshot:
- `theme`: colors used by the page (from FTB's quest theme).
- `groups[]`: chapter groups in order → `chapters[]` with id, title (text runs), icon ref,
  progress counts, visible flag.
- per chapter: `quests[]` with id, x, y, size, shape, icon ref, title, subtitle,
  dependencies (ids, with whether lines are hidden), status; `images[]` (chapter decoration
  images) with position, size, texture ref; quest links.
- per quest detail: description (lines of text runs, plus image lines and page breaks),
  `tasks[]` (type, title, icon ref, progress, max progress), `rewards[]` (title, icon ref,
  claimed).
- `progress` block (same structure as the progress event).

`progress` event: changed quest statuses, task progress values, chapter counts, and
visibility changes, keyed by object id.

IDs are FTB's long ids, sent as hex strings (JS numbers can't hold 64-bit longs).

### Text

FTB's parsed components are used as-is (`Quest.getDescription()`, titles/subtitles via the
cached parsed text — these go through FTB's `TextUtils.parseRawText`). Each `Component` is
flattened with `Component.visit((style, text) -> …)` into **text runs**:
`{text, color, bold, italic, underlined, strikethrough, obfuscated, click?, hover?}`.
Translations resolve in the game's current language because this runs on the client.
The browser renders each run as a `<span>`. FTB-specific description lines (`{image:…}`,
page breaks) are emitted as their own line types rather than text runs. Click events that
open another quest become in-page links; URL click events become normal links.

### Icons

- Icons are referenced by a stable key (item id + relevant NBT hash, or texture resource
  location). The browser requests `/icon/<key>.png`.
- Item icons are rendered on the render thread into an offscreen framebuffer using the
  game's item renderer, read back, and encoded to PNG; texture icons are read from the
  resource manager. Results are cached in memory (and optionally on disk) per key.
- HTTP threads enqueue render jobs; the client thread drains a small number per frame to
  avoid frame drops; the HTTP response completes when the job finishes.
- If a render doesn't finish within a few seconds (e.g. the window is minimized and not
  rendering), the request fails with an error status and the page shows a placeholder and
  retries later; failures aren't cached.
- Icons that cycle in-game (e.g. tag-based item tasks showing each matching item in turn)
  are sent as a list of icon refs, and the page cycles through them about once a second,
  like the book. Each frame is its own cache entry.
- Theme colors come from FTB's loaded theme (`QuestTheme.instance`, which FTB loads from
  resources), read at runtime, not copied constants. Shape and other FTB textures are served
  from the game's loaded resources, so resource packs apply.

### Page

Plain HTML/CSS/JS served from the mod jar. No build step, no libraries.

Layout for a second monitor — chapter list, map, and details visible at once:

```
┌──────────┬──────────────────────────────┬─────────────────┐
│ Chapters │   [chapter map: quest nodes, │ ▣ Iron Age       │
│ ▸ Basics │    dependency lines, status] │ Tasks            │
│   (8/12) │      ◆──◆──◇                 │  Iron ingot 12/64│
│ ▸ Tech   │          └──◇                │ Rewards          │
│   (2/30) │                              │  …description…   │
└──────────┴──────────────────────────────┴─────────────────┘
```

- **Chapter list**: grouped as in-game, with icons and completion counts. Live-updating.
- **Map**: SVG/DOM canvas placing quests at their FTB coordinates and sizes, with their
  shapes (FTB's shape textures), status coloring, and dependency lines; pan and zoom. Chapter
  decoration images drawn behind quests.
- **Details panel**: selected quest's title, subtitle, description, tasks with live
  progress bars, rewards (claimed or not), and its dependencies as clickable links.
- **Style**: Minecraft font and FTB textures served from the game's loaded resources
  (`/asset/...`), colors from FTB's theme.
- **Live changes**: when a quest completes or task progress changes, the affected node and
  rows get a brief highlight; the page never switches chapter or selection on its own.
- Selected chapter and quest are kept in the URL hash, so a refresh keeps your place.

### Build

- Gradle project producing a Forge 1.20.1 mod jar, depending on FTB Quests, FTB Library,
  and Architectury from `maven.ftb.dev` and `maven.architectury.dev`, Mojang mappings,
  Java 17. Mixins via the standard mixin config.
- Mod id `ftbquestsweb`; marked client-only.

## Builder's calls

- Build plugin choice (Architectury Loom in Forge-only mode, as FTB itself uses, or
  ForgeGradle), package layout, class names.
- Exact JSON field names and the diff algorithm.
- The offscreen rendering technique for icons and the icon cache policy.
- Pan/zoom implementation and visual details within the "close to in-game" goal.
- How chapter progress counts are computed (should match the in-game chapter list).
