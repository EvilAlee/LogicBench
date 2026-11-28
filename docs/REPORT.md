# LogicBench — Consolidated Code Review & Improvement Report

**Baseline audited:** `4ea47ec` (`Add Seg7 and HexDigit display components (#69)`)  
**Stack:** Java 25 toolchain · Gradle · Swing + FlatLaf · JSVG · Gson · JUnit 5 (~36.3k LOC main / ~20.5k LOC tests)

## Architectural Strengths Worth Preserving

- **Strict headless package layering:** `util ← model ← sim ← synth ← io/ai ← ui` holds with zero `java.awt`/`javax.swing` imports outside `ui`.
- **Validation-first deserialization & canonical records:** `SchematicJson`, `ComponentFileJson`, `WireSegment`, `PinPosition`, and `ViewTransform` validate into detached instances before mutating live state.
- **Strong AI safety foundations:** API keys travel via request headers (`x-goog-api-key`) rather than query strings, `redact()` threads across logs/UI/cache, only engine-verified circuits enter `AiCache`, and `ComponentLibrary` already isolates malformed `.lbcomp` files with startup notices (`#62`).
- **Bounded core histories:** `SignalRecorder.MAX_SAMPLES = 256`, `SchematicHistory.MAX_HISTORY_STEPS = 100`, `AiDebugLog` byte/entry caps, and `AiCircuitLimits`.

---

## 1. High-Severity Functional, Correctness & Data-Safety Bugs

1. **1.1 Deleting a `ComponentInstance` wipes shared nets and leaves orphaned definitions** (`model/Schematic.java:318-323, 1401-1407`; `io/SchematicJson.java:99-103`; `io/SchematicClipboard.java:272-274`)
   - **Problem:** `removeWiresAttachedToInstance(id)` collects every `Connectivity.Net` touching any pin of the removed instance and deletes **all** `net.segments()`. Deleting one `DFF` or 74xx chip on a shared `CLK`, `RESET_N`, `VCC`, `GND`, or data bus destroys the entire net across every remaining component. In addition, unreferenced `componentDefinitions` remain in memory and serialize into `.lbc` files whenever at least one other instance remains.
   - **Fix:** Prune only dangling leaf wire segments leading exclusively to the removed instance while keeping every wire segment needed to maintain connectivity among the net's remaining pins (deleting the whole net only when `< 2` pins remain). Prune unreferenced `componentDefinitions` on instance removal and filter `SchematicJson.toJson` to active definitions (preserving full undo/redo via `SchematicSnapshot`).

2. **1.2 `ComponentExpressionCompiler` bypasses `allowRawFeedback = false` and crashes on driverless/multi-output cycles** (`synth/ComponentExpressionCompiler.java:332-374, 468-485`)
   - **Problem:**
     1. `resolveAssignment` stores a non-null `reserved` signal in `assignmentSignals` before evaluating gate expressions and returns `reserved` (`line 349`) *before* checking `allowRawFeedback` (`line 352`). Consequently, `allowRawFeedback = false` fails to block raw combinational gate cycles (`X := !X; Y = X`), and `activeComponentCallDepth` is incremented even for combinational boxes (`HA`/`FA`).
     2. Driverless alias cycles (`X := X; Y = X`) and self-referential multi-output scalar calls (`U0 := HA(U0, B)`) bypass clean validation and fail later with internal `IllegalStateException`s.
   - **Fix:** Track the sequential component call depth at entry to each open assignment (`activeSequentialCallDepth > entryDepth`) before returning `reserved`, increment sequential depth only for sequential definitions (`DFF`, `DLATCH`, etc.), reject multi-output scalar cycles immediately, and reject driverless alias cycles with `IllegalArgumentException`.

3. **1.3 Root `UndefinedInputMode` does not propagate into `ComponentInstance` scopes** (`sim/SchematicCompiler.java:258-278`)
   - **Problem:** `Flattener.compileScope` checks `schematic.undefinedInputMode()` on each child `ComponentDefinition.internalCircuit()` rather than the root schematic's `UndefinedInputMode`. Changing **Simulate → Ignore unconnected inputs / Error for undefined inputs** on the open document never affects bare gate pins inside boxed components.
   - **Fix:** Capture `root.undefinedInputMode()` once on `Flattener` construction and apply it consistently across all flattened scopes (while keeping unconnected external `ComponentInstance` ports undriven at `Value.X`).

4. **1.4 Unbounded recursive-descent parsing allows `StackOverflowError` on nested expressions** (`synth/ExpressionParser.java:29-142`; `ai/SpecEvaluator.java:320-525`)
   - **Problem:** Neither `ExpressionParser` nor `SpecEvaluator.Parser` enforces a nesting-depth or token limit. Deeply nested parentheses or unary operators (`((((...))))`) from user input or a 3,000-character AI response trigger `StackOverflowError` (`VirtualMachineError`), bypassing `catch (RuntimeException)` blocks and killing `SwingWorker`/EDT threads.
   - **Fix:** Enforce explicit nesting-depth (`MAX_NESTING_DEPTH = 128`) and token (`MAX_TOKENS = 4,096`) caps in `ExpressionParser` (throwing `ParseException`) and `SpecEvaluator` (throwing `SpecException`).

5. **1.5 Non-atomic schematic saves, unbounded `.lbc`/`.lbcomp` loads, uncaught EDT exceptions, startup notice typo, and premature clock stop** (`ui/Main.java:83-145, 632-730`; `io/SchematicJson.java:130-355`; `io/ComponentFileJson.java:53-118`; `io/ComponentLibrary.java:155-158, 496-512`)
   - **Problem:**
     - `Main.saveDocument` and `Main.saveAs` write `.lbc` files via `Files.writeString(...)` directly, risking truncated/zeroed user schematics on crash or disk-full even though `ComponentLibrary` already uses temp-file + `ATOMIC_MOVE`.
     - `SchematicJson` and `ComponentFileJson` enforce no file-size or element-count caps before parsing/allocating, and `Main.openDocument` catches only `IOException | IllegalArgumentException` (allowing `IllegalStateException` to escape onto the EDT).
     - `Main.main` installs no global `UncaughtExceptionHandler`.
     - `Main.createFrame` (`line 141`) joins startup component-library notices with literal `"\\n"` instead of a line break.
     - `Main.createNew` and `Main.openDocument` stop running clock ticks *before* the user confirms unsaved changes or selects a file, halting simulation even when the user clicks **Cancel**.
   - **Fix:** Extract a shared headless `AtomicFiles.writeString` utility and use it across schematic saves, VHDL exports, component saves, and AI cache writes; enforce byte and element bounds in `SchematicJson` and `ComponentFileJson`; catch `IllegalStateException` in `Main.openDocument`; install a global uncaught-exception handler in `Main.main`; fix the startup notice newline; and stop clock ticks only after confirmation succeeds.

6. **1.6 `TidyCircuitService` erases user gate labels and blocks the EDT with up to 8,192 full recompilations** (`synth/layout/TidyCircuitService.java:108-303`; `synth/SchematicNetlistExtractor.java:25-40, 224-228`; `synth/layout/SchematicLayout.java:1612-1615`; `ui/Main.java:401-421`)
   - **Problem:**
     - Both `preserveLabelsAndInputValues` and `tidyFeedback` preserve labels for inputs, outputs, clocks, and constants, but silently discard every user-authored gate label.
     - `verifyEquivalent` calls `SchematicCompiler.compileAndSettle` on both `before` and `after` plus `PinStateHelper.analyze` inside a $2^N$ row loop (up to $2 \times 4,096 = 8,192$ full flatten + connectivity + simulator rebuilds), running synchronously on the Swing EDT.
   - **Fix:** Expose `gateComponentIds` in `SchematicNetlistExtractor.Extraction` and `SchematicLayout.layout(Netlist)` to preserve gate labels 1-to-1 across both combinational and feedback Tidy; compile `before` and `after` once outside the row loop and reuse two `Simulator` instances; and run interactive Tidy on a background `SwingWorker`.

7. **1.7 Thread-unsafe `static final` mutable maps in `VhdlExporter` and missing UI export action** (`synth/VhdlExporter.java:363-370, 433-434, 571-596`; `ui/Main.java:255-268`)
   - **Problem:** `VhdlExporter.childEntities` and `childPorts` are `private static final HashMap`s cleared and mutated inside `Exporter` constructors and read statically by `Module`. Concurrent exports corrupt each other's port/entity mappings and retain stale entries in static memory. Furthermore, `VhdlExporter` (860 lines, fully tested) has no menu entry in `Main`.
   - **Fix:** Replace static maps with per-`Exporter` instance maps passed into `Module`, and wire **File → Export VHDL…** in `Main.java` (with optional companion testbench export when supported).

---

## 2. AI Subsystem, Security & Verification Flaws

1. **2.1 Double round-trip HTTP latency on every live Gemini call, invalid default model ID, and unvalidated URI/scheme** (`ai/GeminiProvider.java:33, 78-92, 105-110, 153-166`; `ai/AiConfig.java:19, 52, 106`)
   - **Problem:**
     - `schemaMode == 0` sends OpenAI-style `generationConfig.responseFormat` instead of Gemini's `responseMimeType` + `responseJsonSchema`, causing **every** live request to fail first with HTTP 400 before retrying with `schemaMode == 1`.
     - `AiConfig.DEFAULT_MODEL` is `"gemini-3.8-flash"` (nonexistent on `generativelanguage.googleapis.com`, causing out-of-the-box HTTP 404).
     - `model` is interpolated directly into `URI.create(...)` without `[A-Za-z0-9._-]+` validation, and non-loopback `http://` `baseUrl` values are not rejected (risking cleartext API key transmission).
   - **Fix:** Make `responseMimeType` + `responseJsonSchema` the primary `schemaMode == 0` payload, cache working schema capability per model, update `DEFAULT_MODEL` to a valid Gemini Flash release, validate `model` against `[A-Za-z0-9._-]+`, and enforce `https://` on `baseUrl` except `localhost`/`127.0.0.1`/`[::1]`.

2. **2.2 Placing an AI sequential circuit leaks prior simulation state and skips overwrite confirmation on boxed circuits** (`ui/AiCircuitDialog.java:779-793`)
   - **Problem:** `place()` checks `hasContent` without `!canvas.schematic().componentInstances().isEmpty()`, silently overwriting instance-only schematics, and calls `replaceWithGeneratedCircuit` instead of `replaceWithSequentialCircuit` when `sequenceData() != null`, retaining stale `gateOutputValues`, `clockStepper` counts, and waveform history.
   - **Fix:** Include `!canvas.schematic().componentInstances().isEmpty()` in `hasContent` and call `canvas.replaceWithSequentialCircuit(...)` for sequential results.

3. **2.3 Literal `\n` escape bug in Explain preview dialog** (`ui/AiCircuitDialog.java:441-445`)
   - **Problem:** `showExplainPreview` concatenates `"SYSTEM PROMPT\\n"` and `"\\n\\nUSER MESSAGE\\n"`, displaying literal `\n` characters instead of newlines.
   - **Fix:** Replace double-escaped `"\\n"` with `"\n"`.

4. **2.4 Malformed JSON in live system prompt, contradictory sequential prompt prefix, and unreachable single-output instance references** (`ai/AiCircuitService.java:506, 1937-1945, 2906-2930`; `ai/AiSequentialCircuitService.java:112`)
   - **Problem:**
     - Example 1 in `AiCircuitService.systemPrompt()` has an unclosed string quote: `{"out":"COUT","expression":"(A + B + CIN) >> 4}]}`.
     - `AiSequentialCircuitService.systemPrompt()` prepends the entire combinational `systemPrompt()` verbatim ("choose `expressions` or `template`", "Never use feedback") and then contradicts it, wasting ~1.2k tokens per turn.
     - `AiCircuitService.parseAnswer` validates signal variables *before* parsing `instances`, rejecting scalar references to single-output instances (`C1 := U0`) and making `buildComponentSourcePlan`'s single-output instance handling dead code.
   - **Fix:** Close the JSON string quote in `systemPrompt()`, extract a concise shared expression-syntax block instead of prepending combinational rules to sequential prompts, and parse `instances` before validating signal variable references.

5. **2.5 Broad `catch (RuntimeException)` control flow and unoverridable sequential keyword heuristic** (`ai/AiCircuitService.java:667, 700, 767, 945-950, 1536, 1692`; `ai/AiSequentialCircuitService.java:350, 373, 421, 479, 552`)
   - **Problem:**
     - ~30 `catch (RuntimeException)` sites treat internal bugs (`NullPointerException`, `ClassCastException`, `IllegalStateException`) as ordinary user/model parse failures, hiding compiler regressions.
     - `requiresSequentialBehavior` regex-matches `\b(counter|memory|register)\b` before `TemplateMatcher`, routing combinational prompts such as *"4-bit ones counter (popcount)"* or *"memory address decoder"* into `AiSequentialCircuitService` with no UI override.
   - **Fix:** Catch narrow `ParseException | IllegalArgumentException` for expected validation failures, and expose an explicit **Auto / Combinational / Sequential** selector in `AiCircuitDialog`.

6. **2.6 `AiComponentCatalog` false-positive hard requirements** (`ai/AiComponentCatalog.java:40-95`)
   - **Problem:** `explicitlyRequestedComponents` lacks negation awareness (*"full adder without FA boxes"* still forces `FA`) and matches any two non-noise words from user component descriptions (`"4"`, `"bit"`, `"input"`, `"gate"` are not in `DESCRIPTION_NOISE`), rejecting valid gate-only circuits.
   - **Fix:** Require explicit component identifier/phrase intent without negation (`without`, `no`, `avoid`, `gate-only`) and expand stop-words before enforcing hard instance constraints.

7. **2.7 Missing retry/debug-log parity in `AiSequentialCircuitService`, template generator bugs, and `SpecEvaluator` shift traps** (`ai/AiSequentialCircuitService.java:289, 320-346`; `synth/generators/StandardCircuitGenerators.java:299-300, 346`; `ai/SpecEvaluator.java:440-441, 475-486`)
   - **Problem:** `AiSequentialCircuitService.complete` omits `AiDebugLog`, `KEY_REJECTED` short-circuiting, 404 model skipping, and 429/503 round backoff (and passes unredacted `description` to `cache.storeVerified`); `StandardCircuitGenerators.mux` labels $2^k$:1 muxes backwards as `"2-to-4"` / `"2-to-8"` and `arrayMultiplier` emits dead `propagate & 0` gates; `SpecEvaluator` masks `long` shift counts by `& 63` (`x >> 64 == x`) and lacks bitwise `~`.
   - **Fix:** Share `ModelFallbackExecutor` + `AiDebugLog` across AI services, fix mux summary text and stage-0 multiplier carry, clamp shifts `>= 64` to `0` with unsigned `>>>`/`>>` semantics, and support unary `~` in `SpecEvaluator`.

---

## 3. Canvas, Clipboard, Model & UI Flaws

1. **3.1 Clipboard paste overlaps `ComponentInstance` / DIP chip boxes** (`io/SchematicClipboard.java:395-426`)
   - **Problem:** `preservesSeparation` checks only center-point equality and pin coincidence, pasting `100×60`+ boxes at `(+20, +20)` with ~80% body overlap.
   - **Fix:** Check world bounding-box intersection (with 1-grid-cell clearance) across both `PlacedComponent`s and `ComponentInstance`s in `preservesSeparation`.

2. **3.2 Collinear wire segments create phantom junction dots; `isOutputTapped` ignores instances and displays** (`model/Schematic.java:1218-1225, 1360-1385`; `model/Connectivity.java:86-102`)
   - **Problem:** Drawing collinear abutting or overlapping segments leaves degree-3+ endpoint counts on straight wires (rendering false solder dots), and `Schematic.isOutputTapped` checks only gate `PlacedComponent`s while ignoring `ComponentInstance` and `Seg7`/`HexDigit` input pins.
   - **Fix:** Coalesce collinear overlapping/abutting segments on wire insertion and include `ComponentInstance` and display input pins in `isOutputTapped`.

3. **3.3 `WaveformPanel` signal names scroll off-screen horizontally** (`ui/WaveformPanel.java:75-78, 138-145, 238-243`)
   - **Problem:** Signal labels are painted at fixed `x = 8` inside the horizontally scrolling canvas instead of a `JScrollPane` `rowHeaderView`, disappearing as soon as the waveform advances past the first page.
   - **Fix:** Render signal names in a dedicated fixed `rowHeaderView` component synchronized with row heights.

4. **3.4 `CanvasPanel` label collisions, missing instance pin warnings, empty instance Inspector, and stale preview** (`ui/CanvasPanel.java`)
   - **Problem:** `paintComponentLabel` draws `clock`/`constant`/`vcc`/`gnd` labels to the right directly over their `EAST` output pin/wire and ignores rotated `facing` on `input`/`output`; `isGateInput` omits `ComponentInstance` input pins (suppressing unconnected-input warning dots); `attributePanelState()` shows `"No component selected"` when a `ComponentInstance` is selected; and Escape/tool changes clear `activeComponentDefinition` without clearing `previewComponentName`.
   - **Fix:** Place source labels opposite their active pin side based on `facing`, include unconnected `ComponentInstance` inputs in `PinDotStyle` classification, populate Inspector metadata/label editing for `ComponentInstance`s, and clear `previewComponentName` alongside `activeComponentDefinition`.

5. **3.5 `ComponentDefinitionBuilder` assigns `primaryOutput` on multi-output user components** (`model/ComponentDefinitionBuilder.java:108`)
   - **Problem:** `outputs.getFirst().name()` is unconditionally set as `primaryOutput` even when a user component has multiple outputs, allowing ambiguous scalar calls (`Y = MY_ADDER(A, B)`) unlike built-ins `HA` and `FA` (`primaryOutput = null`).
   - **Fix:** Set `primaryOutput` by default only when `outputs.size() == 1` (unless explicitly chosen by the user).

6. **3.6 Platform shortcuts, disabled placeholder menus, dead UI hints, and silent `ai.json` parse errors** (`ui/Main.java:359-363, 623-629`; `ui/ExpressionDialog.java:465`; `ai/AiConfig.java:74`)
   - **Problem:** Menu accelerators hardcode `InputEvent.CTRL_DOWN_MASK` instead of `Toolkit.getMenuShortcutKeyMaskEx()` (breaking `Cmd` shortcuts on macOS); `Project`, `Window`, and `Help` menus are permanently disabled placeholders; `ExpressionDialog.outputReuseHint` is dead code outside tests; and `AiConfig.load` silently swallows malformed `ai.json` files as `"No Gemini API key configured"`.
   - **Fix:** Use `getMenuShortcutKeyMaskEx()`, implement or hide unfinished top-level menus (starting with **Help → About** and **Window → Reset Layout**), surface `outputReuseHint` in `ExpressionDialog`, and report malformed `ai.json` syntax warnings in `AiCircuitDialog`.

---

## 4. Performance, Scalability & Memory Bottlenecks

1. **4.1 Per-row recompilation/simulation in truth-table paths** (`ui/ExpressionDialog.java:395-413`; `ai/AiExplainService.java:282-304`; `synth/TruthTableGenerator.java:98`)
   - **Problem:** `ExpressionDialog.buildEnginePreview` copies and recompiles the entire schematic up to 1,024 times per debounced keystroke, and `TruthTableGenerator` runs 4,096 full `Simulator.settle()` cycles row-by-row when `BitParallelEvaluator` already evaluates up to 16 inputs in packed 64-bit words.
   - **Fix:** Compile once via `SchematicCompiler.compileCircuit` and evaluate combinational tables through `BitParallelEvaluator` (keeping `Simulator` as a differential test oracle).

2. **4.2 $O(\text{pins} \times \text{segments})$ `Connectivity.analyze` and $O(N^2)$ `CanvasPanel.isLabelAreaClear`** (`model/Connectivity.java:89-105`; `ui/CanvasPanel.java`)
   - **Problem:** `Connectivity.analyze` scans all segments for every pin/endpoint and runs ≥4× per move gesture; `CanvasPanel.isLabelAreaClear` calls `schematic.pinPositions()` per component inside the 60 FPS paint loop while ignoring `componentInstances()` bounds.
   - **Fix:** Index horizontal wire segments by `y` and vertical segments by `x` in `Connectivity.analyze`, and hoist `pinPositions()` + instance bounds outside the component paint loop once per frame.

3. **4.3 Full schematic flatten + net rebuild on every input poke** (`model/Schematic.java:1410`; `ui/CanvasPanel.java:690, 1062`)
   - **Problem:** Toggling one input switch or clock phase triggers `SchematicCompiler.compileAndSettle`, reflattening every hierarchical instance and rebuilding the entire `Circuit` graph when only source values changed.
   - **Fix:** Cache `CompiledCircuit` + `Simulator` keyed by topology revision (excluding input/clock level toggles) and only update `InputPin` values + `settle()` on poke/tick events.

4. **4.4 Repeated synthesis and layout of built-ins on every `ComponentLibrary.load()`** (`io/ComponentLibrary.java:63-85, 535-945`; `ui/ExpressionDialog.java:276`; `ui/AiCircuitDialog.java:124`)
   - **Problem:** Every `ComponentLibrary.load()` call re-synthesizes and routes all built-in components (sequential primitives, adders, and TI 74xx DIP chips), including on every debounced keystroke in `ExpressionDialog`.
   - **Fix:** Memoize immutable built-in `ComponentDefinition`s per `GateDef` catalog and pass `canvas.componentLibrary()` into `ExpressionDialog` and `AiCircuitDialog`.

5. **4.5 Fragmented max-input verification thresholds across subsystems** (`ai/AiCircuitLimits.java`; `synth/TruthTableGenerator.java:24`; `synth/InvertingGateMapper.java:22`; `synth/layout/TidyCircuitService.java:27`; `synth/VhdlExporter.java:456`)
   - **Problem:** Max inputs is 16 in `AiCircuitLimits`, 12 in `TruthTableGenerator` / `InvertingGateMapper` / `TidyCircuitService`, and 10 in `AiCircuitService` wide switchover and `VhdlExporter` testbenches.
   - **Fix:** Centralize `VerificationPolicy` backed by `BitParallelEvaluator` so optimization, tidying, truth tables, and AI verification share uniform 16-input exhaustive support and clear status labels.

6. **4.6 Shallow 1-level gate counting in `CircuitDescriber` and `AiExplainService`** (`synth/CircuitDescriber.java:152-158`; `ai/AiExplainService.java:186-195`)
   - **Problem:** Both count gates only inside top-level `componentInstances()`, allowing nested components to exceed `MAX_GATES = 400`.
   - **Fix:** Recursively sum gate counts across nested `ComponentInstance`s (matching `SchematicCompiler`'s flattened gate count).

7. **4.7 Unbounded `AiCache` file growth, always-on `AiDebugLog` disk I/O, and full-copy undo snapshots** (`ai/AiCache.java:83-94`; `ai/AiDebugLog.java`; `model/SchematicHistory.java`)
   - **Problem:** `ai_cache.json` has no LRU entry cap and rewrites the whole file on every store; `AiDebugLog` writes every raw response to disk unconditionally; and `SchematicHistory` retains 100 full snapshots.
   - **Fix:** Bound `AiCache` (e.g., 500 LRU entries) via `AtomicFiles`, gate `AiDebugLog` behind a config flag (`"debugLog": true`) or failure-only mode, and share structural immutable lists across snapshots.

---

## 5. Architecture, Testing, Build/CI & Documentation Hygiene

1. **5.1 Decompose God classes, boolean overload towers, and cross-layer synthesis in `io`**
   - Split `ui/CanvasPanel.java` (3,294 lines) into `CanvasRenderer`, `CanvasInteractionController`, and `ViewportTransform`.
   - Split `ai/AiCircuitService.java` (3,076 lines) and `ai/AiSequentialCircuitService.java` (1,525 lines): replace the 7 boolean-heavy `generate(...)` overloads with a `GenerateRequest` record, extract shared `JsonValidation` helpers and `ModelFallbackExecutor`, and unify combinational verification pipelines.
   - Move built-in component synthesis out of `io/ComponentLibrary.java` into `synth` so `io` handles persistence only, and consolidate duplicated statement/cycle/CSE passes between `ExpressionCompiler` and `ComponentExpressionCompiler`.

2. **5.2 Test thread-safety, CI timing determinism, and identity-equality contracts**
   - Wrap off-EDT Swing constructions (`new CanvasPanel()` across ~50 tests) in a reusable JUnit 5 `@EdtTest` / `SwingUtilities.invokeAndWait` helper.
   - Remove hard wall-clock assertions (`elapsed < 10_000_000_000L` in `AiCircuitLargeSpecTest`) from `@Tag("slow")` CI runs or isolate them under `@Tag("benchmark")`, and route benchmark output to `PerfLog`/report artifacts instead of `showStandardStreams = true`.
   - Document and pin with unit tests the intentional identity-equality (`==`) contract on `model/Pin` and `model/Component`.

3. **5.3 Build, Gradle toolchain & CI supply-chain hardening**
   - Add `org.gradle.toolchains.foojay-resolver-convention` to `settings.gradle.kts` so contributors without a preinstalled JDK 25 auto-provision Temurin 25.
   - Add `distributionSha256Sum` to `gradle/wrapper/gradle-wrapper.properties`, dependency verification/locking, and `-Xlint:all` / Error Prone / Spotless checks.
   - Harden `.github/workflows/gradle.yml` with `permissions: contents: read`, `concurrency` cancel-in-progress, `timeout-minutes`, JUnit HTML/XML artifact upload on failure, `./gradlew installDist` smoke verification, and a Windows runner matrix entry.

4. **5.4 Repair broken `README.md`, drifted `docs/`, and repository hygiene**
   - Rewrite `README.md` (currently 8 lines starting mid-sentence) using `docs/PROGRAM_OVERVIEW.md` with project overview, Java 25 requirement, `./gradlew run` / `./gradlew test` commands, feature highlights, and `Apache-2.0` license link.
   - Remove branch scratchpad `PROGRESS.md` from `main`, reconcile `docs/STATUS.md`, `docs/PLAN.md` (wrong package name & JFreeSVG reference), `AGENTS.md` (document all 7 packages `model`, `sim`, `synth`, `io`, `ai`, `ui`, `util`), and `docs/AI_NOTES.md` (`expr` vs `expression` and broken JSON quote).
   - Add `docs/INDEX.md` + `.lbc`/`.lbcomp` schema docs, and either attribute or remove legacy `reference/js/` files under Apache-2.0 `NOTICE`.

5. **5.5 Recommended Execution Order**
   1. **Phase 1 (Current Branch):** Fix all Section 1 high-severity functional, correctness, parser-safety, atomic-save, load-limit, EDT-tidy, and `VhdlExporter` bugs with regression tests.
   2. **Phase 2:** Fix Section 2 AI latency (`GeminiProvider` schema mode & model validation), `AiCircuitDialog` sequential placement & preview newline, prompt typos, and typed exception handling.
   3. **Phase 3:** Fix Section 3 UI/canvas/clipboard bugs (`SchematicClipboard` box bounds, `WaveformPanel` row header, `CanvasPanel` labels/Inspector, `ComponentDefinitionBuilder` `primaryOutput`).
   4. **Phase 4:** Land Section 4 performance wins (`BitParallelEvaluator` in preview/truth-tables, `Connectivity` row/column bucketing, topology-cached simulation, memoized built-in library).
   5. **Phase 5:** Execute Section 5 modularization, CI/Gradle hardening, and `README.md` / `docs/` cleanup.
