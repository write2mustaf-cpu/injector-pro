# AGENTS.md

Instructions for AI agents and new contributors working in this repository. Keep it short, factual and up to date.

## What this is

On-device Android APK injection studio. Kotlin + Compose UI, a dependency-free Java payload compiled to its own dex, and a pipeline that unpacks, analyzes, injects, rebuilds, aligns, signs, verifies and installs an APK the user owns. No network, no telemetry, no WebView.

## Layout

| Path | Contents |
|---|---|
| `core/` | Models, classified errors, IO helpers, password hashing |
| `payload/` | `Hook`, dialog/button/lock runtime — **plain Java only** |
| `engine/` | `unpack/ analyze/ inject/ build/ align/ sign/ verify/ install/` |
| `app/` | Compose UI, navigation, ViewModels, Room, DataStore, WorkManager |
| `docs/` | Architecture, build guide, FAQ, brand assets, screenshots |
| `tools/` | `check_policy.py` (source gate), `brand_assets.py` (branding) |

## Commands

```bash
export JAVA_HOME=/path/to/jdk17
export ANDROID_SDK_ROOT=/path/to/android-sdk     # platform 35 + build-tools 35.0.0

./gradlew assembleDebug          # payload is compiled to dex and embedded first
./gradlew testDebugUnitTest      # JVM + Robolectric; this is what CI runs
./gradlew lintDebug              # warnings are errors
./gradlew qualityCheck           # policy gate, fails on TODO/WebView/swallowed exceptions
```

Gradle runs here take 2–5 minutes: background them (`... > /tmp/build.log 2>&1 &`) and poll the log instead of blocking on the tool timeout.

## Hard rules

- **No `TODO`/`FIXME`/`XXX`, no empty `catch` blocks, no `WebView`, no `printStackTrace`, no `System.out`** — `qualityCheck` fails the build. Swallow through `payload/.../Logs.java` or the engine logger so the reason is recorded.
- `:payload` must never gain Kotlin, AndroidX, or third-party dependencies. It is merged into third-party APKs and any extra class can collide with the host app.
- `:payload` package names are rewritten per project (`x.<hash>.inj`). Never hardcode a package name in engine code that writes smali.
- Injection failures must never crash the host app: the payload catches `Throwable`, checks `isFinishing`/`isDestroyed`, and posts to the UI thread.
- Only modify apps the user owns or is authorised to modify. Do not add anything that bypasses licensing or protection, hides behaviour from the user, or collects data.

## Gotchas that have already cost time

1. **`.gitignore`**: Gradle rules must be anchored (`/build/`, `/*/build/`). A bare `build/` also matches `app/src/main/java/com/haqinpro/app/build/` and silently drops source files. Verify with `git check-ignore -v <path>`.
2. **Robolectric UI tests only run on the debug variant** — `ComponentActivity` is declared by `ui-test-manifest`, which is a `debugImplementation` dependency. `testReleaseUnitTest` cannot launch it, so the release variant's unit tests are disabled in `app/build.gradle.kts` and a plain `./gradlew test` stays green.
3. **`apksigner verify` reports v1 as `false` for `minSdk 24`** because it skips JAR-signature verification there. Use `--min-sdk-version 21` to prove v1 is present.
4. **`lint.xml` classifies three checks as `informational`** (`GradleDependency`, `AndroidGradlePluginVersion`, `OldTargetApi`). They are version suggestions tied to the pending AGP 9 / compileSdk 36 migration. Do not silence anything else.
5. **Dependabot is limited to patch updates** for AndroidX/Kotlin/KSP/AGP; minor and major bumps break Room + KSP on the current toolchain.
6. **Screenshot tests freeze the clock** (`mainClock.autoAdvance = false`) because the UI has infinite animations that make `captureToImage` hang.
7. **Every button must be `HaqinButton`** (`ui/components/Buttons.kt`). Raw `Button`/`OutlinedButton`/`TextButton`/`IconButton`/`FilterChip` differ in height and padding, which is exactly the inconsistency users reported. Chips use `HaqinChip`, tab rows use `HaqinTabStrip`.
8. **Shizuku's shell factory is private** (`rikka.shizuku.Shizuku#newProcess` is not public in 13.x), so `SilentInstaller` reaches it reflectively and `proguard-rules.pro` keeps `rikka.shizuku.**`. If a future Shizuku release renames it, only the Shizuku mode degrades — root and the system installer still work, so never make it a hard dependency.
9. **A silent install cannot read app-private storage.** Both shell paths push the APK through stdin (`cat > /data/local/tmp/...`) and never hand the private path to `pm`.
10. **Menu injection must never split `invoke-super` from its `move-result`.** `insertMenuHook` inserts *after* the host's `move-result` and writes our boolean into a brand-new local register (registerCount + 1). Inserting before it yields two `move-result`s in a row — a dex the verifier rejects, which only `DexInjectionUnitTest`'s opcode-order test catches. dexlib2's `Opcode.name` is the lowercase smali mnemonic (`invoke-super`, `move-result`), never uppercase.
11. **`ErrorInfo` carries `code`** (`HAP-xxxx`) filled by `ErrorCatalog.of`. When you add an `ErrorCode`, the panel picks the code up automatically — do not hardcode codes in screens.
12. **Problem reports never leave the device.** `ProblemReport.sanitize` (in `:core`) strips absolute paths (keeping only the file name), `content://`/`file://` URIs, emails, IPs and long hex fingerprints. The UI only writes the report through SAF (`ProblemReportButton`); never add a share/upload path that bypasses `sanitize`.
13. **Repack has two strategies.** The default copies raw compressed bytes (preserves the original methods). On `BUILD_FAILED`/`ZIP_*` the pipeline retries once with `normalize = true`, which re-encodes every entry and keeps `resources.arsc` + `.so` STORED and aligned. Never retry other codes — a storage or signing failure must surface as-is.
14. **Container detection reads the archive layout, never the extension.** `Pipeline` copies the input as `input.<original-ext>` (it used to force `input.apk`, which silently broke `.apks`); `resolveContainer` returns "APK" only when the archive has a root `AndroidManifest.xml`, otherwise it extracts `base.apk`.
15. **Split packages are refused at `UNPACKED` with `SPLIT_APK`.** Building only the base produces an APK that cannot install over the original; the message names the parts and the `bundletool --mode=universal` command. Universal `.apks` (single APK) still pass.
16. **Fixtures are generated, never hand-edited.** Four of them exist: plain Java + real ARM libs, an aapt2 split pair, an R8-minified app, and a Kotlin app (`:fixtures-kotlin` compiles `fixtures/kotlin/` with kotlinc and shrinks it with R8, then `make_fixtures.sh` packs and signs it). `fixture.apk` (Java + real ARM libs), `fixture-splits.apks` (aapt2 split pair), `fixture-obfuscated.apk` (R8 `--release`, `BaseActivity` → `La;`, helper stripped, `ObfActivity` inherits `onCreate`) and `fixture-kotlin.apk` (kotlinc + R8, keeps `copy$default` as a Kotlin marker). The script exports `PATH` because the `apksigner` wrapper needs `java`.
17. **`fixture.apk` carries two real ARM ELF libs** (`arm64-v8a`, `armeabi-v7a`, `extractNativeLibs=false`) and `fixture-splits.apks` holds a genuine aapt2 split pair. Both come from `tools/make_fixtures.sh` — never edit them by hand.
18. **Signing key is committed on purpose** (`keystore/haqin-build.p12`, alias `haqin`, password `haqinbuild`). Changing it makes every installed copy impossible to upgrade. Override with `keystore.properties` for a private key; never commit that file.

19. **Build-screen step states come from the state machine, never from `finished`.** `stepRows` in `BuildScreen.kt` marks a step DONE only when the pipeline moved past it, FAILED at the failing stage, and SKIPPED after it; success is inferred solely from `finished && SUCCEEDED && VERIFIED`. `Stage.FAILED` has `order = -1` and matches no row — if a failure path ever stores it in `BuildState.stage`, the screen reports every step as "بانتظار" on purpose. The cancelled path in `EngineFacade` keeps the stage it reached for exactly this reason. Four `BuildStepStateTest` cases guard the rule; do not "simplify" them away.
20. **`lint` can crash ("a bug in lint", FIR resolution) when it runs in the same invocation as `test`/`assemble`** with `org.gradle.parallel=true`. Run `./gradlew testDebugUnitTest lintDebug qualityCheck` as separate invocations (as CI does) when a combined run fails that way — do not chase it in the source.
21. **Studio edits must never start or claim work they cannot do.** Anything the user can disable shows a `DisabledNote` saying why (lock without a password, MENU chip without a toolbar, INLINE placement without coordinates), and `SpecValidator` runs on every keystroke so "ابنِ الآن" refuses to start a doomed build and opens the offending section instead.

## Adding a new injection type

1. Add the model in `core/` (serializable, versioned) and a default in the template catalog.
2. Extend the payload: new behaviour inside `payload/.../Hook.java` or a sibling class, reading its settings from the embedded JSON config.
3. Teach the injector (`engine/inject/`) to emit the smali call and, if needed, the manifest entry.
4. Add the editor screen section in `app/ui/studio/` and a preview that renders from the same components.
5. Cover it: a unit test in `engine` that parses the produced dex (`PipelineEndToEndTest` is the reference), and a screenshot test if the UI changed.
6. Run `./gradlew testDebugUnitTest lintDebug qualityCheck` before opening a PR.

## Pull requests

Branch protection on `main` requires a review, linear history, and the four checks (`assemble`, `unit-tests`, `lint`, `quality`). Keep commits scoped and the description factual: what changed, why, and how it was verified.
