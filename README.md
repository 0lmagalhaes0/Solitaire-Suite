# Solitaire Suite (by LMDevs)

Klondike, FreeCell, Spider (1/2/4 suits) and TriPeaks for Android. Six themes, unlimited undo,
and a rank that grows with every win (XP, 10 ranks, themes unlock as you rank up).

* Kotlin + Jetpack Compose, no assets: cards and suits are drawn as vectors. minSdk 26, targetSdk 35.
* Game rules live in `app/src/main/java/.../engine` (pure Kotlin, unit-tested in `app/src/test`).
* Tap a card to play it to the best spot, or drag it. Cards slide and flip. Five random win animations. Rotate freely.

## Build the signed APK

Android Studio: open this folder, then **Build > Build Bundle(s) / APK(s) > Build APK(s)**, or run

    gradle assembleRelease        # -> app/build/outputs/apk/release/app-release.apk

Release and debug builds are signed with the LMDevs key (`keystore/lmdevs-release.jks`, settings in
`keystore.properties`; alias `lmdevs`, CN=LMDevs, top.lmdevs@gmail.com, valid 100 years).

**Keep `keystore/` and `keystore.properties` private and back them up.** Updates of the app must be
signed with the same key; both are git-ignored. To build in GitHub Actions instead, add the secrets
`KEYSTORE_B64` (`base64 -w0 keystore/lmdevs-release.jks`) and `KEYSTORE_PASSWORD` (the `storePassword`
value) and run the "Build signed APK" workflow.

## XP and ranks

XP per win: Klondike 100 (Draw 3: 160), FreeCell 120, Spider 100 / 200 / 350 (1 / 2 / 4 suits), TriPeaks 90.
Up to +50 % for a fast win, -4 XP per undo (never below half the base).
Ranks: Rookie, Apprentice, Player, Challenger, Strategist, Expert, Master, Grandmaster, Legend, Solitaire Sage.
