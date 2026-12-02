# Handover: build and sign the Solitaire Suite APK

You are taking over from a previous Claude session. Your job is to **build, fix and deliver a signed Android APK**.
The previous session could not do it because its sandbox had no access to Google Maven / the Android SDK.

## Goal
Deliver `app-release.apk` (signed by LMDevs, top.lmdevs@gmail.com) to the user via SendUserFile.
The user is on a **phone**, so keep messages short and do not ask them to run commands.

## The project
* Repo: `0lmagalhaes0/Solitaire-Suite` (public, branch `main`). Native Kotlin + Jetpack Compose app, package `top.lmdevs.solitaire`.
* Four games (Klondike, FreeCell, Spider, TriPeaks), 6 themes, unlimited undo, XP and rank system. See `README.md`.
* Pure-Kotlin game engine in `app/src/main/java/top/lmdevs/solitaire/engine`, tests in `app/src/test/.../EngineTest.kt`.
* Stack: AGP 8.7.3, Kotlin 2.0.21 (compose plugin), Compose BOM 2024.12.01, Gradle 8.9, JDK 17, compileSdk/targetSdk 35, minSdk 26.
* Adaptive launcher icon is done (vector drawables in `res/drawable`, `res/mipmap-anydpi-v26`).
* Release and debug builds are configured to sign with `keystore.properties` (alias `lmdevs`) when that file exists.

## State of the code: IMPORTANT
**The code has never been compiled or run.** The previous session only wrote it. Expect compile errors or bugs.
The user asked for "pretty and no bugs", so after it compiles:
1. run `gradle testDebugUnitTest` (random-play and undo tests) and fix real failures;
2. review the UI code once for logic bugs (tap handling in each engine, layout in `BoardView.kt`).
The Gradle wrapper jar is missing, so use the `gradle` command (install Gradle 8.9 if absent), not `./gradlew`.

## Signing key (not in the repo)
`keystore/lmdevs-release.jks` and `keystore.properties` are deliberately **git-ignored and not in the repo**.
The user has them in the zip `SolitaireSuite.zip` from the previous session. Ask the user, once and briefly, to attach
those two files (or the whole zip) to this chat, then place them at `keystore/lmdevs-release.jks` and `keystore.properties`
in the project root. Never commit them, never print the password, never push them to the repo.
Verify afterwards with `keytool -list -keystore keystore/lmdevs-release.jks` (owner CN=LMDevs, EMAILADDRESS=top.lmdevs@gmail.com)
and `apksigner verify --print-certs` on the final APK.
If the user can't provide them, build a debug APK to prove compilation, say clearly it is NOT signed by LMDevs, and explain why.

## Environment prerequisites
The session's network access must allow: `dl.google.com`, `maven.google.com`, `*.gradle.org`, `plugins.gradle.org`,
`repo.maven.apache.org`, `repo1.maven.org` (the user was asked to add them as a Custom allowlist, keeping the defaults).
First thing to do: `curl -sI https://dl.google.com/dl/android/maven2/index.html | head -1`. If it is still blocked (403 from the agent proxy),
stop and tell the user the allowlist change did not take effect (they may need to start a new session in the edited environment).
GitHub Actions endpoints (secrets, workflow runs) are blocked from sessions; do not rely on them.

## Steps
1. Clone the repo (`git clone --depth 1`, long timeout, one clone only). If the repo is not attached, use add_repo with push access.
2. Install the Android SDK: command-line tools from `dl.google.com` (`commandlinetools-linux-*_latest.zip`), then
   `sdkmanager "platforms;android-35" "build-tools;35.0.0" "platform-tools"` after accepting licenses. Set `ANDROID_HOME`, write `local.properties` (`sdk.dir=`).
3. Install Gradle 8.9 if not present. Run `gradle testDebugUnitTest --stacktrace`, fix errors, repeat.
4. Restore the key files (see above), then `gradle assembleRelease`. Output: `app/build/outputs/apk/release/app-release.apk`.
5. Verify the signature with `apksigner verify --print-certs`.
6. Optional sanity check: run an emulator is not possible here; at least run `aapt2 dump badging` to confirm the package name, label "Solitaire Suite" and icon.
7. Push any code fixes to `main` (use `git -c push.negotiate=true push`). Do **not** commit keystore files or `local.properties`.
8. Send the APK with SendUserFile and tell the user in 2-3 lines: what was fixed, that it is signed by LMDevs, and how to install
   (allow "install unknown apps" for their browser or file manager).

## Known design decisions (don't undo without reason)
* Auto-rotation (portrait + landscape); `configChanges` handled in the manifest so the game survives rotation. Landscape uses a side panel. An unfinished game is lost if the app process is killed.
* Themes unlock by rank (Sunset rank 3, Ocean 4, Kraft 5, Neon 6; ranks are numbered from 1).
* Tap a card to play it to the best destination (foundation, then best tableau/cell); or drag it. Cards slide and flip (`CardAnimator` in `BoardView.kt`, keyed by `Card.uid`).
* Five random win animations in `WinAnimations.kt`. Themes can be customised per element (background, faces, backs, suit colours) using unlocked themes only.
* `removeLast()`/`removeFirst()` are avoided on purpose (they crash on Android < 15 with JDK 21 stdlib). Use `removeAt`.
