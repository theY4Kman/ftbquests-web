# FTB Quests Web Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A client-side Forge 1.20.1 companion mod for FTB Quests that serves a live, read-only quest book web page for a second monitor.

**Architecture:** Mixins at the tail of FTB's client packet handlers (`FTBQuestsNetClient`, `ClientQuestFile.syncFromServer`) mark state dirty; at the end of each client tick the mod reads FTB's client-side quest data into plain view records, diffs progress, and pushes JSON over Server-Sent Events from a JDK `HttpServer`. Icons (any FTB Library `Icon`) are rendered offscreen on the render thread and served as PNGs. The page is plain HTML/CSS/ES-module JS bundled in the jar.

**Tech Stack:** Java 17, Minecraft 1.20.1, Forge 47.4.10, Architectury Loom (Forge-only), Mojang mappings, FTB Quests 2001.4.13, FTB Library 2001.2.9, FTB Teams 2001.3.1, Architectury API 9.2.14, Gson (bundled with Minecraft), JUnit 5, `com.sun.net.httpserver`, Node 24 built-in test runner for JS.

**Spec:** `docs/superpowers/specs/2026-11-25-ftbquests-web-design.md`

**FTB source reference:** `~/programming/third-party/FTB-Quests`, git tag `v2001.4.13` — the version in the player's instance (read with `git show v2001.4.13:<path>`; never check out or modify that repo). Paths below abbreviated as `FTBQ:<path>` = `common/src/main/java/dev/ftb/mods/ftbquests/<path>`.

## Global Constraints

- Minecraft 1.20.1, Forge 47.4.10; Java 17 bytecode (Gradle toolchain 17, auto-provisioned via foojay — the machine has JDK 21/25 but no 17).
- Mod id `ftbquestsweb`; base package `io.github.they4kman.ftbquestsweb`; client-only (does nothing on a dedicated server, never required on the server).
- HTTP binds `127.0.0.1:8765` by default; both configurable in a Forge client config (`ftbquestsweb-client.toml`, keys `bindAddress`, `port`).
- Never reimplement FTB logic: visibility, status, progress text, titles, icons come from FTB/FTB Library methods.
- Content the in-game book hides is omitted from all JSON — never sent with a "hidden" flag.
- The page never changes chapter or selection on its own.
- FTB object ids are sent as hex strings (`QuestObjectBase.getCodeString(id)` format, 16 hex digits).
- No front-end build step, no JS/CSS libraries.
- All game-object reads happen on the client thread; HTTP threads only touch immutable strings/bytes and thread-safe queues.
- Conventional Commits; every commit ends with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Work on branch `feat/initial` (create it in Task 1).

## Review Focus

1. **Joining, leaving, and rejoining worlds in one session** — the page should show "not in a world", then the new world's book, with no stale quests or icons. (Task 8: `leavingWorldPublishesEmptyBook`; Task 12 manual step.)
2. **A progress change that reveals or hides a quest** (completing a dependency of a hidden-until-deps quest) — must arrive as a full `book`, never as a `progress` delta referencing an unknown quest. (Task 3: `revealChangeForcesFullBook`.)
3. **A page opened (or reconnected) mid-session** — must receive the current book first, then deltas, never a delta before the book. (Task 4: `newSubscriberGetsCurrentBookFirst`.)
4. **Icons requested while the game isn't rendering** (minimized) — request times out with 503, isn't cached, and succeeds on retry. (Task 6: `timeoutIsNotCached`.)
5. **Port already in use** — game keeps running, error logged, chat message on world join. (Task 4: `startFailsCleanlyWhenPortTaken`.)

---

## File Structure

```
build.gradle, settings.gradle, gradle.properties, gradlew(.bat), gradle/wrapper/*
src/main/java/io/github/they4kman/ftbquestsweb/
  FtbQuestsWeb.java              mod entry; client-only wiring of all parts
  WebConfig.java                 Forge client config (bindAddress, port)
  model/                         immutable view records (no MC/FTB types)
    TextRun.java, DescLine.java, BookView.java, ThemeView.java, GroupView.java,
    ChapterView.java, QuestView.java, QuestDetails.java, TaskView.java,
    RewardView.java, LinkView.java, ImageView.java,
    ProgressView.java, QuestState.java, TaskState.java, ChapterState.java,
    ProgressDelta.java, Extraction.java
    Json.java                    Gson codec for the records
  live/
    ProgressDiff.java            diff ProgressView -> ProgressDelta
    ChangeTracker.java           dirty flags + flush decision
    BookPublisher.java           flush -> extract -> diff -> broker
  http/
    WebServer.java               HttpServer routes
    SseBroker.java               SSE subscribers, current book, fan-out
  text/
    TextRuns.java                Component -> TextRun / DescLine
  icon/
    IconRegistry.java            Icon <-> id, animation frames
    IconRenderQueue.java         cache + timed render jobs
    IconRenderer.java            interface: Icon -> PNG bytes
    GlIconRenderer.java          offscreen GL implementation
  extract/
    QuestStatus.java             pure status/badge decision (mirrors QuestButton)
    BookExtractor.java           ClientQuestFile -> Extraction
    AssetService.java            serves game textures (shapes)
  mixin/
    FTBQuestsNetClientMixin.java
    ClientQuestFileMixin.java
src/main/resources/
  META-INF/mods.toml, pack.mcmeta, ftbquestsweb.mixins.json
  web/index.html, web/style.css, web/fonts/Minecraft.otf, web/fonts/OFL.txt
  web/js/app.js, state.js, text.js, map.js, mapview.js, chapters.js, details.js, hash.js, icons.js
src/test/java/io/github/they4kman/ftbquestsweb/...   JUnit tests mirroring packages
src/test/js/*.test.mjs                                Node tests for pure JS modules
```

**Font deviation from spec (designer's call):** browsers can't use Minecraft's bitmap font PNGs as a text font, so the page bundles IdreesInc/Minecraft-Font `Minecraft.otf` (OFL-1.1, https://github.com/IdreesInc/Minecraft-Font) with its license. Shape textures still come from the game's loaded resources.

---

### Task 1: Project scaffold and build

**Files:**
- Create: `settings.gradle`, `build.gradle`, `gradle.properties`, Gradle wrapper (8.8), `.gitignore`
- Create: `src/main/java/io/github/they4kman/ftbquestsweb/FtbQuestsWeb.java`, `WebConfig.java`
- Create: `src/main/resources/META-INF/mods.toml`, `pack.mcmeta`, `ftbquestsweb.mixins.json` (empty `client` list for now)
- Create: `src/test/java/io/github/they4kman/ftbquestsweb/SmokeTest.java`, `src/test/js/smoke.test.mjs`

**Interfaces:**
- Produces: `FtbQuestsWeb.MOD_ID = "ftbquestsweb"`; `WebConfig.BIND_ADDRESS : ForgeConfigSpec.ConfigValue<String>` (default `"127.0.0.1"`), `WebConfig.PORT : ForgeConfigSpec.IntValue` (default `8765`, range 1–65535); Gradle task `jsTest` wired into `check`.

- [ ] **Step 1: Create branch** — `git checkout -b feat/initial`.
- [ ] **Step 2: Gradle setup.** `settings.gradle`: pluginManagement repos `https://maven.architectury.dev/`, `https://maven.minecraftforge.net/`, `gradlePluginPortal()`; plugin `org.gradle.toolchains.foojay-resolver-convention` 0.8.0. `gradle.properties`: `loom.platform=forge`, `org.gradle.jvmargs=-Xmx3G`. `build.gradle`: plugin `dev.architectury.loom` (1.7-SNAPSHOT; if it fails to resolve Forge 1.20.1, use the newest 1.x that does and note it in the commit), `java.toolchain.languageVersion = 17`, `loom { silentMojangMappingsLicense(); forge { mixinConfig "ftbquestsweb.mixins.json" } }`. Repos: `https://maven.ftb.dev/releases`, `https://maven.architectury.dev/`. Dependencies:
  ```
  minecraft "com.mojang:minecraft:1.20.1"
  mappings loom.officialMojangMappings()
  forge "net.minecraftforge:forge:1.20.1-47.4.10"
  modImplementation "dev.architectury:architectury-forge:9.2.14"
  modImplementation("dev.ftb.mods:ftb-library-forge:2001.2.9") { transitive false }
  modImplementation("dev.ftb.mods:ftb-teams-forge:2001.3.1") { transitive false }
  modImplementation("dev.ftb.mods:ftb-quests-forge:2001.4.13") { transitive false }
  testImplementation "org.junit.jupiter:junit-jupiter:5.10.2"
  ```
  `test { useJUnitPlatform() }`; `tasks.register('jsTest', Exec) { commandLine 'node', '--test', 'src/test/js/' }`; `check.dependsOn jsTest`.
- [ ] **Step 3: Mod entry.** `mods.toml`: modId `ftbquestsweb`, license `MIT`, dependencies `forge [47,)`, `minecraft [1.20.1]`, `ftbquests [2001.4,)` side `CLIENT`, ordering `AFTER`. `FtbQuestsWeb` constructor: registers `IExtensionPoint.DisplayTest` with `() -> IExtensionPoint.DisplayTest.IGNORESERVERONLY` and `(remote, isServer) -> true` (client-only mod), registers `WebConfig.SPEC` as `ModConfig.Type.CLIENT`, and on `Dist.CLIENT` subscribes a no-op `FMLClientSetupEvent` listener (filled in Task 8).
- [ ] **Step 4: Smoke tests.** `SmokeTest.configDefaults()` asserts `WebConfig.PORT.getDefault() == 8765` and `"127.0.0.1".equals(WebConfig.BIND_ADDRESS.getDefault())`. `smoke.test.mjs` asserts `1 + 1 === 2` with `node:test`.
- [ ] **Step 5: Verify build.** Run `./gradlew build`. Expected: BUILD SUCCESSFUL, both test suites run.
- [ ] **Step 6: Verify the game launches with FTB Quests.** Run `./gradlew runClient`; expected: main menu loads, Mods list shows FTB Quests and FTB Quests Web. Close the game.
- [ ] **Step 7: Commit** — `chore: scaffold forge 1.20.1 mod project`.

---

### Task 2: View model and JSON codec

**Files:**
- Create: `src/main/java/.../model/*.java` (records listed below), `model/Json.java`
- Test: `src/test/java/.../model/JsonTest.java`

**Interfaces (Produces)** — all records, no MC/FTB types; `icon` fields are `List<String>` of icon ids (one entry, or several frames for a cycling icon; empty list = no icon):
```java
record TextRun(String text, @Nullable String color /*"#rrggbb"*/, boolean bold, boolean italic,
               boolean underlined, boolean strikethrough, boolean obfuscated,
               @Nullable String questLink /*hex id*/, @Nullable String url,
               @Nullable List<TextRun> hover) {}
sealed interface DescLine permits DescLine.Text, DescLine.Image {
  record Text(List<TextRun> runs) implements DescLine {}
  record Image(List<String> icon, int width, int height, String align /*left|center|right*/, boolean fit) implements DescLine {}
}
record ThemeView(Map<String,String> colors, Map<String,List<String>> icons) {}
record GroupView(String id, List<TextRun> title, List<String> icon, List<ChapterView> chapters) {}
record ChapterView(String id, List<TextRun> title, List<String> icon, String defaultShape,
                   List<QuestView> quests, List<LinkView> links, List<ImageView> images,
                   Map<String,String> lineColors /*completed, uncompleted, requires, requiredFor*/) {}
record QuestView(String id, double x, double y, double width, double height, String shape,
                 List<String> icon, double iconScale, List<TextRun> title, List<TextRun> subtitle,
                 List<String> dependencies, boolean hideDependencyLines, boolean optional,
                 boolean repeatable, int minRequiredDependencies, @Nullable QuestDetails details) {}
record QuestDetails(List<List<DescLine>> pages, List<TaskView> tasks, List<RewardView> rewards) {}
record TaskView(String id, List<TextRun> title, List<String> icon, boolean hideProgressNumbers) {}
record RewardView(String id, List<TextRun> title, List<String> icon) {}
record LinkView(String id, String questId, double x, double y, double width, double height, String shape) {}
record ImageView(List<String> icon, double x, double y, double width, double height,
                 double rotation, int alpha, int order, boolean alignToCorner) {}
record QuestState(String status /*locked|not_started|started|completed*/, String outline /*"#rrggbb"*/,
                  List<String> badge, boolean dimmed, boolean lockIcon, int percent, boolean editorOnly) {}
record TaskState(long progress, String progressText, boolean complete) {}
record ChapterState(int percent, boolean completed, boolean unclaimed) {}
record ProgressView(Map<String,QuestState> quests, Map<String,TaskState> tasks,
                    Map<String,Boolean> rewardsClaimed, Map<String,ChapterState> chapters) {}
record ProgressDelta(Map<String,QuestState> quests, Map<String,TaskState> tasks,
                     Map<String,Boolean> rewardsClaimed, Map<String,ChapterState> chapters) {
  boolean isEmpty();
}
record BookView(boolean inWorld, @Nullable ThemeView theme, List<GroupView> groups,
                @Nullable ProgressView progress) {
  static BookView empty();   // inWorld=false, theme null, groups empty, progress null
}
record Extraction(BookView book, Set<String> revealKey) {}
final class Json { static String book(BookView b); static String delta(ProgressDelta d); }
```
`Json` uses a single Gson instance: field names as in the records, `null` fields omitted, `DescLine` serialized with a `"type": "text"|"image"` discriminator, maps keep insertion order (use `LinkedHashMap` everywhere in producers).

- [ ] **Step 1: Write failing tests** in `JsonTest`:
  - `emptyBook`: `Json.book(BookView.empty())` parses to an object with `inWorld == false` and `groups == []`, and has no `theme` key.
  - `descLineDiscriminator`: a `QuestDetails` with one `Text` line and one `Image(List.of("i1"),100,50,"left",true)` line serializes with `"type":"text"` and `"type":"image"`, `"width":100`.
  - `nullsOmitted`: `new TextRun("a", null, false,false,false,false,false, null, null, null)` serializes to exactly `{"text":"a","bold":false,"italic":false,"underlined":false,"strikethrough":false,"obfuscated":false}` (key order free; compare parsed `JsonObject`).
  - `deltaRoundTrip`: a `ProgressDelta` with one quest state serializes with `quests.<id>.status == "completed"`.
- [ ] **Step 2: Run** `./gradlew test --tests '*JsonTest'` — expected FAIL (classes missing).
- [ ] **Step 3: Implement** the records and `Json`.
- [ ] **Step 4: Run** the same command — expected PASS.
- [ ] **Step 5: Commit** — `feat: add view model records and json codec`.

---

### Task 3: Progress diff

**Files:**
- Create: `src/main/java/.../live/ProgressDiff.java`
- Test: `src/test/java/.../live/ProgressDiffTest.java`

**Interfaces:**
- Consumes: `ProgressView`, `ProgressDelta`, `Extraction` (Task 2).
- Produces:
  ```java
  final class ProgressDiff {
    /** Entries in `next` that are new or not equal() to `prev`'s. */
    static ProgressDelta diff(ProgressView prev, ProgressView next);
    /** True when a full book must be sent instead of a delta. */
    static boolean needsFullBook(Extraction prev, Extraction next); // revealKey sets differ
  }
  ```

- [ ] **Step 1: Write failing tests:**
  - `unchangedIsEmpty`: diff of identical views → `isEmpty()`.
  - `changedTaskOnly`: task `t1` progress 12→13, others same → delta has only `tasks.t1` with progress 13; quests/chapters/rewards empty.
  - `rewardClaimed`: `rewardsClaimed.r1` false→true → delta contains `r1=true`.
  - `revealChangeForcesFullBook`: two `Extraction`s with equal books but revealKey `{q1}` vs `{q1,q2}` → `needsFullBook == true`; identical keys → `false`.
- [ ] **Step 2: Run** `./gradlew test --tests '*ProgressDiffTest'` — FAIL.
- [ ] **Step 3: Implement** using record `equals`; preserve `next`'s key order.
- [ ] **Step 4: Run** — PASS.
- [ ] **Step 5: Commit** — `feat: add progress diffing`.

---

### Task 4: HTTP server and SSE broker

**Files:**
- Create: `src/main/java/.../http/SseBroker.java`, `http/WebServer.java`
- Create: `src/main/resources/web/index.html` (placeholder `<h1>FTB Quests Web</h1>`, replaced in Task 9)
- Test: `src/test/java/.../http/SseBrokerTest.java`, `http/WebServerTest.java`

**Interfaces:**
- Consumes: `Json`, `BookView` (Task 2).
- Produces:
  ```java
  final class SseBroker {
    SseBroker(); // current book = Json.book(BookView.empty())
    void publishBook(String bookJson);    // sets current book, sends `event: book`
    void publishProgress(String deltaJson); // sends `event: progress`
    String currentBook();
    Subscription subscribe(Consumer<String> sink); // sink receives full SSE frames;
                                                   // first frame is always the current book
    interface Subscription extends AutoCloseable { void close(); }
  }
  interface IconSource  { /** 200 PNG, 404 unknown id, 503 timeout */ HttpResult icon(String id); }
  interface AssetSource { Optional<byte[]> asset(String namespace, String path); }
  record HttpResult(int status, byte[] body) {}
  final class WebServer {
    WebServer(String bindAddress, int port, SseBroker broker, IconSource icons, AssetSource assets);
    /** @return false (and logs) if binding fails; never throws */
    boolean start();
    void stop();
    int boundPort(); // actual port (supports port 0 in tests)
  }
  ```
  Routes: `GET /` and `GET /<file>` → classpath `/web/<file>` (`index.html` for `/`; content type by extension: html, css, js `text/javascript`, otf `font/otf`, png; 404 if missing; reject `..`). `GET /api/book` → `broker.currentBook()` as `application/json`. `GET /api/events` → `text/event-stream`, `Cache-Control: no-cache`, frames from `subscribe`, a `: ping\n\n` comment every 15 s, subscription closed when the write fails. `GET /icon/<id>.png` → `IconSource`. `GET /asset/<namespace>/<path>` → `AssetSource` (404 when empty). Use a cached thread pool executor (SSE connections hold a thread each).
  SSE frame format: `event: <name>\ndata: <json>\n\n` (JSON is single-line; Gson default output).

- [ ] **Step 1: Write failing tests** (`WebServerTest` starts on port 0 with fake sources, uses `java.net.http.HttpClient`):
  - `SseBrokerTest.newSubscriberGetsCurrentBookFirst`: publishBook(`{"a":1}`), subscribe → first frame is `event: book\ndata: {"a":1}\n\n`; then publishProgress(`{"p":1}`) → second frame `event: progress\ndata: {"p":1}\n\n`.
  - `SseBrokerTest.closedSubscriberStopsReceiving`.
  - `WebServerTest.servesIndex`: `GET /` → 200, body contains `FTB Quests Web`, content type starts with `text/html`.
  - `WebServerTest.bookEndpoint`: `GET /api/book` → 200 and equals `broker.currentBook()`.
  - `WebServerTest.eventStreamStartsWithBook`: open `/api/events` with `BodyHandlers.ofLines()`, first non-empty line is `event: book`.
  - `WebServerTest.iconRouting`: fake `IconSource` returns 503 for `slow` → `GET /icon/slow.png` is 503; returns PNG bytes for `i1` → 200 `image/png`.
  - `WebServerTest.pathTraversalRejected`: `GET /..%2F..%2Fsecret` → 404.
  - `WebServerTest.startFailsCleanlyWhenPortTaken`: bind a `ServerSocket` on a port, `new WebServer("127.0.0.1", thatPort, …).start()` returns `false` without throwing.
- [ ] **Step 2: Run** `./gradlew test --tests '*http*'` — FAIL.
- [ ] **Step 3: Implement** `SseBroker` (thread-safe: `CopyOnWriteArrayList` of sinks; publish under a lock so book-first ordering holds) and `WebServer`.
- [ ] **Step 4: Run** — PASS.
- [ ] **Step 5: Commit** — `feat: add http server with sse broker`.

---

### Task 5: Text flattening

**Files:**
- Create: `src/main/java/.../text/TextRuns.java`
- Test: `src/test/java/.../text/TextRunsTest.java`

**Interfaces:**
- Consumes: `TextRun`, `DescLine` (Task 2); `IconRegistry.ref(Icon) : List<String>` (Task 6 — inject as `Function<Icon, List<String>>` so this task doesn't depend on Task 6's class).
- Produces:
  ```java
  final class TextRuns {
    static List<TextRun> of(Component c);
    /** Splits FTB description lines into pages at Quest.PAGEBREAK_CODE lines;
        lines whose contents (searched recursively through siblings) are an
        ftblibrary ImageComponent become DescLine.Image. */
    static List<List<DescLine>> description(List<Component> lines, Function<Icon,List<String>> iconRef);
  }
  ```
  `of`: walk with `Component.visit((style, text) -> …, Style.EMPTY)` and skip empty strings. Color → `"#%06x"` of `TextColor.getValue()`. `ClickEvent.Action.CHANGE_PAGE` → `questLink` = the event value (FTB uses this for quest links; see `FTBQ:client/gui/quests/ViewQuestPanel.java:887`); `OPEN_URL` with `http`/`https` scheme → `url`; others ignored. `HoverEvent.Action.SHOW_TEXT` → `hover = of(value)`; other hover actions ignored. Adjacent runs with identical style fields are merged. A pagebreak line is one whose `getString().trim()` equals `Quest.PAGEBREAK_CODE`. `ImageComponent` fields: `image`, `width`, `height`, `align` (`ImageAlign`, lowercased name), `fit`.

- [ ] **Step 1: Write failing tests** (only `Component.literal`, `Style`, `ChatFormatting`, `ClickEvent`, `HoverEvent` — no game bootstrap needed; if a test hits an uninitialized registry, call `SharedConstants.tryDetectVersion(); Bootstrap.bootStrap();` in `@BeforeAll`):
  - `plainLiteral`: `of(literal("hi"))` → one run, text `hi`, color null, all flags false.
  - `styledSiblings`: `literal("a").withStyle(RED, BOLD).append(literal("b"))` → runs `a` (color `#ff5555`, bold) and `b` (inherits `#ff5555`, bold) merged into one run `ab`.
  - `questLink`: style with `ClickEvent(CHANGE_PAGE, "0123456789ABCDEF")` → `questLink == "0123456789ABCDEF"`.
  - `urlOnlyHttp`: `OPEN_URL "https://x.y"` → url set; `OPEN_URL "file:///etc"` → url null.
  - `hoverText`: `SHOW_TEXT literal("tip")` → `hover.get(0).text() == "tip"`.
  - `pageBreaks`: lines `["a", "{@pagebreak}", "b"]` → 2 pages, each with one `Text` line.
  - `imageLine`: a line `Component.empty().append(MutableComponent.create(img))` where `img` is an `ImageComponent` with width 64, height 32, align LEFT, fit true → `Image` line with `iconRef.apply(img.image)`, `64`, `32`, `"left"`, `true`.
- [ ] **Step 2: Run** `./gradlew test --tests '*TextRunsTest'` — FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** — PASS.
- [ ] **Step 5: Commit** — `feat: flatten minecraft text components to runs`.

---

### Task 6: Icon registry, render queue, GL renderer

**Files:**
- Create: `src/main/java/.../icon/IconRegistry.java`, `IconRenderQueue.java`, `IconRenderer.java`, `GlIconRenderer.java`
- Test: `src/test/java/.../icon/IconRegistryTest.java`, `IconRenderQueueTest.java`

**Interfaces:**
- Consumes: `IconSource`, `HttpResult` (Task 4).
- Produces:
  ```java
  final class IconRegistry {
    /** IconAnimation -> one id per frame (IconAnimation.list); empty icon -> List.of();
        otherwise one id. Equal icons (Icon.equals) get the same id. Ids are "i" + counter. */
    synchronized List<String> ref(Icon icon);
    synchronized Optional<Icon> get(String id);
    synchronized void clear(); // after this, old ids are unknown
  }
  interface IconRenderer { byte[] renderPng(Icon icon, int sizePx) throws Exception; }
  final class IconRenderQueue implements IconSource {
    static final int SIZE_PX = 64;
    static final Duration TIMEOUT = Duration.ofSeconds(3);
    IconRenderQueue(IconRegistry registry, IconRenderer renderer, Duration timeout);
    HttpResult icon(String id);   // HTTP thread: cache hit -> 200; unknown id -> 404;
                                  // else enqueue + wait up to timeout -> 200 / 503; render error -> 500
    void drain(int maxJobs);      // render thread; renders and caches successes only
    void clear();                 // clears cache and pending jobs (pending callers get 503)
  }
  ```
  `GlIconRenderer`: creates (and reuses) a `TextureTarget(SIZE_PX, SIZE_PX, true, Minecraft.ON_OSX)`; per render: clear to transparent, bind for write, set an orthographic projection `0..SIZE_PX` (`Matrix4f().setOrtho(0, s, s, 0, 1000, 21000)`, `RenderSystem.setProjectionMatrix(…, VertexSorting.ORTHOGRAPHIC_Z)`, model-view translated to z −11000 like `GameRenderer`'s GUI setup), draw with a fresh `GuiGraphics(mc, mc.renderBuffers().bufferSource())` via `icon.draw(graphics, 0, 0, s, s)`, `graphics.flush()`, read back into a `NativeImage` (`downloadTexture` from the target's color texture), flip vertically if needed, `asByteArray()`; finally restore the projection/model-view and `mc.getMainRenderTarget().bindWrite(true)`.

- [ ] **Step 1: Write failing tests** (use FTB Library `Color4I.rgb(...)` instances as icons — plain objects with `equals`):
  - `IconRegistryTest.sameIconSameId`, `animationFrames` (`IconAnimation.fromList(List.of(a,b), false)` → two ids equal to `ref(a)`, `ref(b)`), `emptyIcon` (`Icon.empty()` → empty list), `clearForgets` (`get(old)` empty after `clear`).
  - `IconRenderQueueTest.rendersOnDrain`: call `icon(id)` on a thread; `drain(1)` on the test thread; result 200 with the fake renderer's bytes.
  - `cacheHit`: second request returns 200 without the renderer being called again.
  - `unknownId404`.
  - `timeoutIsNotCached`: timeout 50 ms, no drain → 503; then request again on a thread + `drain(1)` → 200.
  - `renderErrorIs500AndNotCached`.
- [ ] **Step 2: Run** `./gradlew test --tests '*icon*'` — FAIL.
- [ ] **Step 3: Implement** `IconRegistry`, `IconRenderQueue` (jobs: `ConcurrentLinkedQueue` of `(id, CompletableFuture<byte[]>)`, dedupe concurrent requests for the same id), and `GlIconRenderer`.
- [ ] **Step 4: Run** — PASS. (`GlIconRenderer` is verified in Task 8's manual step.)
- [ ] **Step 5: Commit** — `feat: add icon registry and offscreen icon rendering`.

---

### Task 7: Book extraction from FTB

**Files:**
- Create: `src/main/java/.../extract/QuestStatus.java`, `extract/BookExtractor.java`, `extract/AssetService.java`
- Test: `src/test/java/.../extract/QuestStatusTest.java`

**Interfaces:**
- Consumes: model records (Task 2), `TextRuns` (Task 5), `IconRegistry.ref` (Task 6), `AssetSource` (Task 4).
- Produces:
  ```java
  enum Badge { NONE, ALERT, CHECK, FLEX_CHECK, PIN }
  record StatusInput(boolean canStart, boolean completed, boolean started, boolean depsComplete,
                     boolean unclaimedRewards, boolean pinned, boolean flexibleAllTasksDone) {}
  record StatusResult(String status, Badge badge, boolean dimmed) {}
  final class QuestStatus { static StatusResult of(StatusInput in); }

  final class BookExtractor {
    BookExtractor(IconRegistry icons);
    /** Client thread only. Returns Extraction(BookView.empty(), Set.of()) when !ClientQuestFile.exists(). */
    Extraction extract();
  }
  final class AssetService implements AssetSource { /* client-thread read via Minecraft.submit, 2 s timeout */ }
  ```
  `QuestStatus.of` mirrors `FTBQ:client/gui/quests/QuestButton.java:355-425` exactly:
  - `status`: `!canStart` → `locked`; else `completed` → `completed`; else `started && depsComplete` → `started`; else `not_started`.
  - `badge`: if `canStart && completed`: `unclaimedRewards` → `ALERT`, else `pinned` → `PIN`, else `CHECK`; if `canStart && started && !completed && flexibleAllTasksDone` → `FLEX_CHECK`; if still `NONE` and `pinned` → `PIN`.
  - `dimmed = !canStart || !depsComplete`.

  `BookExtractor.extract()` (`file = ClientQuestFile.INSTANCE`, `team = file.selfTeamData`, `player = Minecraft.getInstance().player`, `canEdit = file.canEdit()`):
  - Visibility exactly as the book: chapter groups/chapters via `isVisible(team)` unless `canEdit`; quests via `canEdit || quest.isVisible(team)` (`QuestButton.shouldDraw`); links shown when their target quest is shown and `link.isVisible(team)`; chapters with no shown content follow `ChapterGroup.getVisibleChapters(team)` unless `canEdit`.
  - Coordinates: send FTB's raw `getX()`, `getY()`, `getWidth()`, `getHeight()`; the page applies `QuestPanel.alignWidgets` math (Task 10).
  - `QuestDetails` is `null` (omitted) when `!canEdit && quest.hideDetailsUntilStartable() && !team.canStartTasks(quest)`. Description `pages` is empty when `quest.getHideTextUntilComplete().get(false) && !team.isCompleted(quest)` (`ViewQuestPanel.java:352`); otherwise `TextRuns.description(quest.getDescription(), icons::ref)`.
  - Tasks: `title = TextRuns.of(task.getTitle())`, `icon = icons.ref(task.getIcon())`; `TaskState(team.getProgress(task), task.formatProgress(team, progress) + "/" + task.formatMaxProgress(), team.isCompleted(task))`. Rewards: title/icon likewise; claimed = `team.isRewardClaimed(player.getUUID(), reward)`.
  - `QuestState`: from `QuestStatus.of(...)` with inputs `team.canStartTasks(q)`, `team.isCompleted(q)`, `team.isStarted(q)`, `team.areDependenciesComplete(q)`, `team.hasUnclaimedRewards(player.getUUID(), q)`, `team.isQuestPinned(player, q.id)`, `q.getProgressionMode() == ProgressionMode.FLEXIBLE && q.allTasksCompleted(team)`; `outline` from `ThemeProperties.QUEST_{LOCKED|COMPLETED|STARTED|NOT_STARTED}_COLOR.get(q)` (started color only when status is `started`, matching QuestButton); `badge` = `icons.ref` of `ThemeProperties.ALERT_ICON.get(q)` / `PIN_ICON_ON.get()` / `CHECK_ICON.get(q)` / `new ThemeProperties.CheckIcon(Color4I.rgb(0x606060), Color4I.rgb(0x808080))`; `lockIcon = dimmed && file.showLockIcons() && FTBQuestsClientConfig.SHOW_LOCK_ICON.get() && !q.shouldHideLockIcon()`; `percent = team.getRelativeProgress(q)`; `editorOnly = canEdit && !q.isVisible(team)`.
  - `ChapterState(team.getRelativeProgress(ch), team.isCompleted(ch), team.hasUnclaimedRewards(player.getUUID(), ch))`.
  - `ChapterView.lineColors` from `ThemeProperties.DEPENDENCY_LINE_{COMPLETED,UNCOMPLETED,REQUIRES,REQUIRED_FOR}_COLOR.get(chapter)`; `defaultShape = chapter.getDefaultQuestShape()`.
  - `ThemeView.colors`: `text`, `background` hex from `ThemeProperties.TEXT_COLOR.get()` and `WIDGET_BACKGROUND.get()`; `icons`: `lock` → `ThemeProperties.LOCK_ICON.get()`, `background` → `ThemeProperties.BACKGROUND.get()`, `pagebreak` → `ViewQuestPanel.PAGEBREAK_ICON`.
  - `revealKey`: ids of every shown group, chapter, quest, and link, plus `"d:" + id` for each quest whose `details` is non-null, plus `"t:" + id` for each quest with non-empty description pages, plus `"e:" + canEdit`.
  - All ids via `QuestObjectBase.getCodeString(obj)`; all maps `LinkedHashMap` in book order.
  - `AssetService.asset(ns, path)`: only `path` matching `textures/[a-z0-9_/.-]+\.png`; reads `Minecraft.getInstance().getResourceManager().getResource(new ResourceLocation(ns, path))` on the client thread.

- [ ] **Step 1: Write failing tests** `QuestStatusTest` (table-driven; each row a `StatusInput` → expected `StatusResult`):
  - locked: `canStart=false, completed=true` → `locked`, `NONE`, dimmed.
  - completed with unclaimed → `completed`, `ALERT`, not dimmed.
  - completed, pinned, nothing unclaimed → `PIN`.
  - completed plain → `CHECK`.
  - started, deps complete → `started`, `NONE`.
  - started, deps incomplete → `not_started`, dimmed.
  - started, flexible all tasks done → `FLEX_CHECK`.
  - not started, pinned → `not_started`, `PIN`.
- [ ] **Step 2: Run** `./gradlew test --tests '*QuestStatusTest'` — FAIL.
- [ ] **Step 3: Implement** `QuestStatus`, then `BookExtractor` and `AssetService` (compile-checked; exercised in Task 8).
- [ ] **Step 4: Run** `./gradlew build` — PASS.
- [ ] **Step 5: Commit** — `feat: extract quest book view from ftb client data`.

---

### Task 8: Change tracking, mixins, and wiring

**Files:**
- Create: `src/main/java/.../live/ChangeTracker.java`, `live/BookPublisher.java`, `mixin/FTBQuestsNetClientMixin.java`, `mixin/ClientQuestFileMixin.java`
- Modify: `FtbQuestsWeb.java`, `src/main/resources/ftbquestsweb.mixins.json`
- Test: `src/test/java/.../live/ChangeTrackerTest.java`, `live/BookPublisherTest.java`

**Interfaces:**
- Consumes: everything above.
- Produces:
  ```java
  final class ChangeTracker {
    enum Flush { NONE, PROGRESS, STRUCTURE, LEFT_WORLD }
    static final ChangeTracker INSTANCE = new ChangeTracker();
    void markProgress(); void markStructure(); void markLeftWorld();
    /** Highest-priority pending flag (LEFT_WORLD > STRUCTURE > PROGRESS), then reset. */
    Flush takeFlush();
  }
  final class BookPublisher {
    BookPublisher(Supplier<Extraction> extractor, SseBroker broker, Runnable onStructure /*clears icon registry+cache*/);
    void apply(ChangeTracker.Flush flush); // client thread
  }
  ```
  `BookPublisher.apply`: `NONE` → nothing. `LEFT_WORLD` → `onStructure.run()`, publish `Json.book(BookView.empty())`, forget last extraction. `STRUCTURE` → `onStructure.run()`, extract, publish book, remember. `PROGRESS` → extract; if no previous extraction or `ProgressDiff.needsFullBook(prev, next)` → publish book (no `onStructure`); else delta = `diff(prev.book().progress(), next.book().progress())`, publish if non-empty; remember `next`.

  Mixins (`@Mixin(value = FTBQuestsNetClient.class, remap = false)`, each `@Inject(method = "<name>", at = @At("TAIL"))`, static handler methods with matching `CallbackInfo`):
  - progress: `updateTaskProgress`, `objectStarted`, `objectCompleted`, `claimReward`, `resetReward`, `syncTeamData`, `syncLock`, `syncRewardBlocking`, `togglePinned`.
  - structure: `editObject`, `createObject`, `deleteObject`, `moveQuest`, `moveChapter`, `changeChapterGroup`, `moveChapterGroup`, `syncEditingMode`, `setEditorPermission`, `teamDataChanged`, `updateTeamData`.
  - `ClientQuestFileMixin`: TAIL of `syncFromServer` → `markStructure()`.
  Mixin config: `"package": "io.github.they4kman.ftbquestsweb.mixin"`, `"client": [both]`, `"required": true`, `"compatibilityLevel": "JAVA_17"`, `"injectors": {"defaultRequire": 1}` (so a missing target fails loudly at launch).

  `FtbQuestsWeb` client wiring: in `FMLClientSetupEvent` build `IconRegistry`, `IconRenderQueue(registry, new GlIconRenderer(), IconRenderQueue.TIMEOUT)`, `SseBroker`, `BookExtractor`, `BookPublisher` (onStructure = `registry.clear(); queue.clear()`), `WebServer(WebConfig.BIND_ADDRESS.get(), WebConfig.PORT.get(), …)`; `start()`; if false, remember the failure and on `ClientPlayerNetworkEvent.LoggingIn` send the player a red chat message `FTB Quests Web: couldn't start on <addr>:<port> — port in use? See log.`; on success log `FTB Quests Web at http://<addr>:<port>/`. Forge events: `TickEvent.ClientTickEvent` phase END → `publisher.apply(ChangeTracker.INSTANCE.takeFlush())`; `TickEvent.RenderTickEvent` phase END → `queue.drain(4)`; `ClientPlayerNetworkEvent.LoggingOut` → `markLeftWorld()`; a `RegisterClientReloadListenersEvent` listener that calls `markStructure()` on resource reload. Stop the server on `GameShuttingDownEvent`.

- [ ] **Step 1: Write failing tests:**
  - `ChangeTrackerTest.priority`: markProgress + markStructure → `STRUCTURE`, then `NONE`; markLeftWorld + markStructure → `LEFT_WORLD`.
  - `BookPublisherTest` with a fake extractor (a mutable `Extraction` field) and a real `SseBroker` + recording subscriber:
    - `structurePublishesBookAndClears`: apply(STRUCTURE) → one `event: book` frame (after the initial one) and onStructure ran once.
    - `progressPublishesDeltaOnly`: STRUCTURE, then change one task state in the fake, apply(PROGRESS) → frame `event: progress` containing only that task id.
    - `progressWithoutChangesPublishesNothing`.
    - `revealChangeForcesFullBook` (publisher level): change revealKey → `event: book`.
    - `leavingWorldPublishesEmptyBook`: apply(LEFT_WORLD) → book frame with `"inWorld":false`.
- [ ] **Step 2: Run** `./gradlew test --tests '*live*'` — FAIL.
- [ ] **Step 3: Implement** tracker, publisher, mixins, and wiring.
- [ ] **Step 4: Run** `./gradlew build` — PASS.
- [ ] **Step 5: Manual check in dev client.** `./gradlew runClient`; create a creative singleplayer world; open the quest book, enable editing mode, create a chapter with two quests (second depends on first; first has an item task for 4 dirt). Then:
  - `curl -s localhost:8765/api/book | head -c 400` → JSON with `"inWorld":true` and the chapter.
  - `curl -sN localhost:8765/api/events` in a terminal; pick up dirt in-game → a `progress` event with the task's new progress appears within a tick.
  - `curl -s -o /tmp/i.png -w '%{http_code}' localhost:8765/icon/<an id from the book>.png` → `200`; the PNG shows the item.
  - Quit to title → events stream shows a book with `"inWorld":false`.
- [ ] **Step 6: Commit** — `feat: push live quest updates via mixin hooks`.

---

### Task 9: Page shell, state store, chapter list

**Files:**
- Create: `src/main/resources/web/index.html` (replace placeholder), `web/style.css`, `web/fonts/Minecraft.otf`, `web/fonts/OFL.txt`, `web/js/app.js`, `web/js/state.js`, `web/js/chapters.js`, `web/js/hash.js`
- Test: `src/test/js/state.test.mjs`, `src/test/js/hash.test.mjs`

**Interfaces:**
- Consumes: JSON shape from Task 2 (`book`, `progress` events; `/api/events`).
- Produces (ES modules):
  ```js
  // state.js
  export function createStore();               // { book: null, listeners }
  export function applyBook(store, book);      // replaces book, notifies {type:'book'}
  export function applyProgress(store, delta); // merges into store.book.progress maps;
                                               // notifies {type:'progress', changed:{quests:[ids], tasks:[ids], rewards:[ids], chapters:[ids]}}
  export function subscribe(store, fn);
  export function findQuest(book, id);         // -> {quest, chapter} | null
  // hash.js
  export function parseHash(hash);             // "#c=<chapterId>&q=<questId>" -> {chapter, quest} (missing -> null)
  export function formatHash({chapter, quest});
  ```
  Layout (CSS grid, full viewport, dark background from theme): left column chapter list (groups as headings, chapters with icon `<img src="/icon/<id>.png">`, title, `percent%`, completed/unclaimed markers), center map (Task 10), right details panel (Task 11). `@font-face` "Minecraft" from `/fonts/Minecraft.otf`, `image-rendering: pixelated` on all icons. When `book.inWorld` is false, show a centered "Waiting for a world…" message. `app.js` opens `new EventSource('/api/events')`, routes `book`/`progress` events into the store, and keeps the selected chapter/quest in the URL hash (initial selection from hash; if absent, first chapter). If the selected chapter/quest is no longer in a new book, clear that selection (never pick a different one except the first-chapter default when nothing is selected). Chapter rows briefly add a `flash` CSS class when their chapter state changes.

- [ ] **Step 1: Write failing tests:**
  - `state.test.mjs`: `applyProgress` merges `tasks.t1` and reports `changed.tasks == ['t1']`; leaves other entries untouched; `findQuest` finds a quest nested in groups/chapters and returns null for unknown ids; `applyBook` notifies `{type:'book'}`.
  - `hash.test.mjs`: `parseHash('#c=AA&q=BB')` → `{chapter:'AA', quest:'BB'}`; `parseHash('')` → `{chapter:null, quest:null}`; `formatHash` round-trips.
- [ ] **Step 2: Run** `node --test src/test/js/` — FAIL.
- [ ] **Step 3: Implement** modules, page, styles; download `Minecraft.otf` and `LICENSE` (as `OFL.txt`) from the IdreesInc/Minecraft-Font repo.
- [ ] **Step 4: Run** `node --test src/test/js/` — PASS.
- [ ] **Step 5: Commit** — `feat: add web page shell, state store and chapter list`.

---

### Task 10: Chapter map

**Files:**
- Create: `src/main/resources/web/js/map.js`, `web/js/mapview.js`, `web/js/icons.js`
- Modify: `web/js/app.js`, `web/style.css`
- Test: `src/test/js/map.test.mjs`, `src/test/js/icons.test.mjs`

**Interfaces:**
- Consumes: store (Task 9).
- Produces:
  ```js
  // map.js (pure)
  export const BUTTON_SIZE = 24, BUTTON_SPACING = 4; // px at zoom 1 (in-game defaults scaled)
  export function layout(chapter);   // -> { items: [{kind:'quest'|'link'|'image', id, x, y, w, h, ref}], width, height }
  export function dependencyLines(chapter, progress); // -> [{from, to, x1, y1, x2, y2, color}]
  // icons.js (pure)
  export function frameAt(icon, nowMs); // icon = array of ids; returns ids[floor(nowMs/1000) % len] or null
  // mapview.js (DOM)
  export function renderMap(container, store, {selectedQuest, onSelect});
  ```
  `layout` applies `FTBQ:client/gui/quests/QuestPanel.java:56-152` with `bs = BUTTON_SIZE`, `bp = BUTTON_SPACING`, but without FTB's 40/30-unit scroll margin (the page pans freely): `minX = min(qx - qw/2)` over all quests/links/images of the chapter (same for y, and `maxX = max(qx + qw/2)`);
  `x = (qx - minX - qw/2) * (bs+bp) + bp/2 + bp*(qw-1)/2`, same for y; `w = bs*qw`, `h = bs*qh`; `width = (maxX-minX) * (bs+bp)`, same for height.
  `dependencyLines`: for each shown quest without `hideDependencyLines`, a line from each dependency on the same chapter (centers of both rects); color = `chapter.lineColors.completed` if the dependent quest's state is `completed`, else `lineColors.uncompleted`. Dependencies not on the chapter are skipped. When a quest is selected, its lines use `requires`/`requiredFor` colors (mirroring `QuestPanel.java:215-240`): computed in `mapview`.
  Rendering: one absolutely-positioned layer inside a pan/zoom viewport (CSS transform; wheel = zoom around cursor, drag = pan; `zoom` clamped 0.25–4). Lines in an `<svg>` underneath. Each quest node: three stacked `<div>`s sized to the rect using CSS `mask-image: url(/asset/ftbquests/textures/shapes/<shape>/<layer>.png)` with background colors: `shape` layer dark gray `#555555`, `background` white at alpha 150/255, `outline` = `state.outline`; icon `<img>` centered at `w*2/3*iconScale`; badge `<img>` top-right at `w*3/8`; lock icon bottom-right when `lockIcon`; a black overlay at alpha 100/255 masked by `shape` when `dimmed`. Shape `"default"` resolves to `chapter.defaultShape`. Links render like their target quest at the link's position, using the target's state. Images render below quests sorted by `order`, with `rotation` and `alpha`. Selected node gets a pulsing white outline (CSS animation). Nodes whose state changed in a `progress` event get a `flash` class for 1.5 s. Cycling icons: a single `setInterval(1000)` updates every `<img data-icon>` using `frameAt`. Icon `<img>` `onerror` → retry after 2 s (handles 503).

- [ ] **Step 1: Write failing tests:**
  - `map.test.mjs`: a chapter with quest A at (0,0) size 1 and B at (2,1) size 1 → A at `{x: 2, y: 2, w: 24, h: 24}`, B at `{x: 58, y: 30}`, layout `width == 84`, `height == 56`; a size-2 quest at (0,0) alone → `{x: 4, y: 4, w: 48, h: 48}`; `dependencyLines` returns the completed color when the dependent is `completed` and skips dependencies on other chapters and quests with `hideDependencyLines`.
  - `icons.test.mjs`: `frameAt(['a','b'], 0) == 'a'`, `frameAt(['a','b'], 1500) == 'b'`, `frameAt([], 0) == null`.
- [ ] **Step 2: Run** `node --test src/test/js/` — FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** — PASS.
- [ ] **Step 5: Commit** — `feat: render chapter quest map`.

---

### Task 11: Quest details panel and rich text

**Files:**
- Create: `src/main/resources/web/js/text.js`, `web/js/details.js`
- Modify: `web/js/app.js`, `web/style.css`
- Test: `src/test/js/text.test.mjs`

**Interfaces:**
- Consumes: store, `findQuest` (Task 9), `frameAt` (Task 10).
- Produces:
  ```js
  // text.js
  export function runStyle(run); // pure -> { css: {color?, fontWeight?, fontStyle?, textDecoration?},
                                 //          className: 'obf'|'' , href: string|null, questLink: string|null, title: string|null }
  export function renderRuns(doc, runs, {onQuestLink}); // -> DocumentFragment of <span>/<a>
  // details.js
  export function renderDetails(container, store, questId, {onQuestLink});
  ```
  `runStyle`: `textDecoration` combines `underline` and `line-through`; `title` = concatenated hover run text; `obf` class animates random glyph swapping via a small interval in `details.js` (or a CSS-only flicker — implementer's choice). URL runs render as `<a target="_blank" rel="noopener">`; quest-link runs render as `<a href="#">` calling `onQuestLink(id)`, which selects that quest (and its chapter) — a user click, so allowed.
  Details panel, top to bottom: icon + title, subtitle, page tabs `1/N` when more than one page (page index kept in panel state, reset on quest change), description lines (text → paragraph of runs; image → `<img>` with width/height in px at 1×, alignment via `text-align`, `fit` → `max-width:100%`), then "Tasks": rows with icon, title, progress text (`state.progressText` unless `hideProgressNumbers`), and a check mark when complete (no progress bar — max progress isn't sent); "Rewards": rows with icon, title, claimed marker; "Requires": dependency titles as links, prefixed by "Requires N of:" when `minRequiredDependencies > 0` else "Requires all of:". When `details` is null (hidden until startable), show the title and "Complete the required quests first." Rows whose state changed in a progress event flash. Empty selection → "Select a quest."

- [ ] **Step 1: Write failing tests** `text.test.mjs`:
  - bold+italic+underlined+strikethrough run → `css` has `fontWeight:'bold'`, `fontStyle:'italic'`, `textDecoration:'underline line-through'`.
  - color `#ff5555` → `css.color == '#ff5555'`; no color → no `color` key.
  - `url:'https://x.y'` → `href == 'https://x.y'`; `questLink:'AB'` → `questLink == 'AB'`, `href == null`.
  - hover `[{text:'a'},{text:'b'}]` → `title == 'ab'`.
  - obfuscated → `className == 'obf'`.
- [ ] **Step 2: Run** `node --test src/test/js/` — FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** — PASS.
- [ ] **Step 5: Commit** — `feat: add quest details panel with rich text`.

---

### Task 12: End-to-end verification

**Files:**
- Create: `README.md` (what it is, install: drop jar in `mods/`, open `http://127.0.0.1:8765/`, config keys, F3+P note about pause-on-lost-focus, font credit/license)

- [ ] **Step 1: Full build.** `./gradlew clean build` — BUILD SUCCESSFUL, all Java and JS tests pass.
- [ ] **Step 2: Dev client walkthrough.** `./gradlew runClient`, world from Task 8, page open at `http://127.0.0.1:8765/`:
  - Chapter list, map shapes, item icons, dependency lines render; font is the Minecraft font.
  - Collect the task items → task progress text updates and quest flips to completed without reload; the dependent quest's state updates; the page does not switch chapter or selection.
  - Add a quest with "hidden until dependencies complete" whose dependency is incomplete → it is absent from the page and from `curl /api/book`; complete the dependency → it appears.
  - Edit a quest title in editing mode → page updates.
  - Reload the page mid-session → same view (hash keeps the selection).
  - Quit to title → "Waiting for a world…"; rejoin → book returns, icons load.
- [ ] **Step 3: Real instance.** `./gradlew build`, copy `build/libs/ftbquestsweb-*.jar` (not `-sources`/`-dev`) into the player's instance `mods/` (`/home/they4kman/.local/share/PrismLauncher/instances/GregTech Community Pack Modern/minecraft/mods/`; it has FTB Quests 2001.4.13, FTB Library 2001.2.9, FTB Teams 2001.3.1, Architectury 9.2.14), launch, confirm the page loads with the modpack's quests and that a real task completion appears live.
- [ ] **Step 4: Commit** — `docs: add readme`.
