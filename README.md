# Minimalist Launcher

A lightweight, fast, open source Android launcher built with native Android only.

The home screen is mostly a large clock on a black background. There are no ads,
no analytics and no third party libraries.

## Status

The project is being built stage by stage. This section is updated as features
are completed.

- [ ] Project skeleton and build setup
- [ ] Black theme and default launcher role
- [ ] Home screen: clock, date, next alarm, screen time
- [ ] Installed, cloned and work profile app cache
- [ ] All Apps screen
- [ ] App long press menu
- [ ] Four home shortcuts
- [ ] Home search: suggestions, AI buttons, app results
- [ ] Launcher Settings
- [ ] About screen
- [ ] Release shrinking and final polish

## Building

Requirements:

- JDK 17 or newer
- Android SDK with platform 35 and build-tools 35.0.0 (or a compatible set)

Point Gradle at your SDK with a `local.properties` file:

```properties
sdk.dir=/path/to/Android/Sdk
```

Then build:

```bash
./gradlew assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Setting as the default launcher

1. Install and open Minimalist Launcher.
2. Accept the prompt to set it as the default home app.
3. If the prompt was dismissed, open **Settings > Apps > Default apps > Home app**
   and select **Minimalist Launcher**.

## License

MIT. See [LICENSE](LICENSE).

Bundled fonts are licensed under the SIL Open Font License.
