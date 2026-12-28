# x-networking
Designing a Better World Through Decentralized Technologies

## Android verification

Use JDK 17 and set `ANDROID_HOME` to an Android SDK with Build Tools
36.0.0, NDK 30.0.16248370 and platform `platforms;android-37.1`.
Compose requires API 37.1 at compile time. The minimum device API remains 26.

From the project root, verify the three libraries and both sample builds.

```sh
./gradlew --warning-mode all testAndroidHostTest bundleAndroidMainAar verifySqlDelightMigration \
  :androidApp:assembleDebug :androidApp:assembleRelease :androidApp:lintDebug \
  :androidApp:lintVitalRelease :lib:basic:lintAndroidMain \
  :lib:fearlesswallet:lintAndroidMain :lib:sorawallet:lintAndroidMain
```

The [Android KMP plugin](https://developer.android.com/kotlin/multiplatform/plugin)
builds one Android library variant per module. Both sample build types use
that variant. The previous Debug and Release library unit-test tasks are
now `testAndroidHostTest`. The Android artifacts keep the coordinates
`jp.co.soramitsu.xnetworking:<module>-android`. Consumers of the separate
`-android-debug` artifacts should use `-android`. Generate and inspect
the POM files locally with `./gradlew generatePomFileForAndroidPublication`.

## History storage

Kotlin 2.5 needs newer Kotlin/Native libraries than those shipped with
SQLDelight 1.5. Recompile clients that use Basic’s driver or generated
queries against SQLDelight 2.4.1. Import `app.cash.sqldelight.db.SqlDriver`
for the return type of `DatabaseDriverFactory.createDriver()`. The existing
`historyDatabase.db` file upgrades in place. Schema 3 keeps separate
transfers, parameters and cursors for each account and network. The
migration preserves the owner recorded for each transfer and drops
orphaned parameters. Cache entries already overwritten by the old
schema must be fetched again. Code using generated `ExtrinsicParam`
objects or queries must supply the account and network. Use a new
library version for distribution because these database APIs changed.

Basic registers SQLDelight’s compiler and migration tasks directly. When
upgrading SQLDelight, keep the plugin and runtime versions aligned and
run `generateSqlDelightInterface` and `verifySqlDelightMigration` together.
The empty `lib/basic/src/commonMain/sqldelight/databases/1.db` fixture
represents the schema before the network columns were added. It contains
no wallet records. Migration verification applies `1.sqm` and `2.sqm` to a copy and
compares it with a fresh schema. The schema export task is
`generateCommonMainSoraHistoryDatabaseSchema`.

## Apple platforms

The iOS sample requires iOS 15 or later and embeds the Basic framework.
The default build targets ARM64 devices and the simulator architecture
of the current Mac. On Apple silicon, compile both targets and link the
test binaries with the following command.

```sh
./gradlew --warning-mode all compileKotlinIosArm64 compileKotlinIosSimulatorArm64 \
  :lib:basic:linkDebugTestIosSimulatorArm64 \
  :lib:fearlesswallet:linkDebugTestIosSimulatorArm64
```

Use `-PuniversalIos=true` when assembling an XCFramework or publishing
for both Intel and Apple silicon simulators. Run simulator tests on a
Mac matching the chosen architecture. The verification commands above
do not publish packages.

### Simulator debugging

With Xcode 27.2, the prebuilt Kotlin/Native 2.5.0 simulator archives
produce invalid debug map entries. The resulting dSYM can omit source
lines for the Kotlin standard library. The libraries use Kotlin’s
[version-specific cache setting](https://kotlinlang.org/docs/whatsnew2320.html#new-dsl-for-disabling-compilation-cache)
for ARM64 simulator Debug binaries. Linking these binaries takes longer.
Device builds, Release builds and Gradle’s task cache are unchanged.

When upgrading Kotlin or Xcode, compare a freshly linked test binary
with and without the workaround. Check the link log, verify the dSYM
with `xcrun dwarfdump --verify` and confirm that `--debug-line` includes
the test files and Kotlin standard library sources.

The iOS sample runs App Intents metadata extraction even when Xcode
finds no framework dependency. This adds a metadata scan and keeps
the sample free of unused frameworks.
