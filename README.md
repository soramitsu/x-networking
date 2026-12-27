# x-networking
Designing a Better World Through Decentralized Technologies

## Android verification

Use JDK 17 and set `ANDROID_HOME` to an Android SDK with Build Tools
36.0.0 and platform `platforms;android-37.1`. The Compose dependencies
need API 37.1 at compile time. The minimum device API remains 26.

From the project root, run the same checks for the sample and the three
libraries.

```sh
./gradlew test assembleDebug assembleRelease lintDebug lintVitalRelease
```

The build retains the Android debug and release variants for the
multiplatform libraries. Before migrating the Android Gradle plugin to
10, migrate the Android targets and check the publication tasks used by
the shared Jenkins pipeline. The verification command above does not
publish packages.
