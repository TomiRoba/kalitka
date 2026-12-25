# Kalitka

An Android app blocker with a gatekeeper. When the time for an app is up, the gate closes, and to get through you have to say why. No servers, no accounts, no ads, no telemetry.

*Калитка: блокировщик приложений для Android. Когда время вышло, калитка закрывается, и чтобы пройти, нужно объяснить зачем. Интерфейс на русском и английском.*

![Screens](docs/screens.png)

## What it does

- **Limits**: a daily allowance for one app or shared by several, on the days you choose.
- **Closed hours**: apps stay closed during a time window, including overnight.
- **Sessions**: a focus timer, regular or Pomodoro.
- **Gatekeeper**: asks why you need the app, then gives a short pass or refuses.
- **Statistics**: today, the past week and the reasons you gave.
- **Widget**: time on the phone today, kept up to date in the background.
- **Six themes** with slowly moving backgrounds, and a candle, an eclipse or water that shows the time left today. The widget and the launcher icon follow the theme.

## The gatekeeper is not AI

It is [about 150 lines of Kotlin](app/src/main/java/io/github/tomiroba/kalitka/core/Gatekeeper.kt). It looks for familiar words in Russian and English and weighs them against how much time you ask for, how many passes you have had today, whether the reason is a repeat and how late it is. Every decision shows what it was made of.

It can be fooled. The point is the pause, and the daily cap on passes holds whatever you write.

## Install

1. Download the APK from [Releases](https://github.com/TomiRoba/kalitka/releases/latest) and open it. Android 10 or newer.
2. Allow **Usage access**, which counts time in apps.
3. Allow the **Accessibility** service, which notices when an app opens. If Android calls the setting restricted, open App info, tap the three dots and choose *Allow restricted settings*.
4. In Settings, allow installing updates. New versions then arrive from GitHub by themselves. On Android 12 and newer this normally needs no confirmation.

## Privacy

- The accessibility service is declared without access to window content. It receives the name of the open app and cannot read the screen.
- Everything is stored on the phone only.
- The one network request goes to GitHub, to check for a new version. It can be turned off.

## Build

JDK 21 and Android SDK 37.2:

```
./gradlew testDebugUnitTest assembleDebug
```

Releases are built by `tools/release.ps1`, which needs the signing key in `~/.android/kalitka.properties`. A fork needs its own key, `applicationId` and `REPO` in `app/build.gradle.kts`.

## License

[MIT](LICENSE)
