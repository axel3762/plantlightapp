# Plant Light

A small Android app that turns your phone's light sensor into a plant light meter.

It shows how bright a spot is, estimates how much of that light plants can use, and adds it up over a day so you can see whether a spot gets enough light for a given plant.

No internet access, no permissions, no ads, no tracking.

## Download

**[Download PlantLight.apk](https://github.com/axel3762/plantlightapp/releases/download/latest/PlantLight.apk)**

Open the file on your phone and allow installing from your browser when Android asks. Android may warn that the app comes from an unknown developer. That is expected: the app is signed with a test key, not published in a store.

Requires Android 8.0 or newer and a phone with an ambient light sensor.

## Features

- **Live reading** in lux, plus an estimate of the plant-usable light (PPFD, µmol/m²/s).
- **Plain-language level**, for example "Medium: most houseplants are happy".
- **10-minute graph** of the light level.
- **Light source picker:** sunlight, LED grow light, fluorescent tube or HPS lamp. Each converts lux to PPFD differently.
- **Plant picker:** fern, houseplant, microgreens, spinach, herbs, basil, lettuce, strawberry, tomato or pepper.
- **Day log:** adds up the day's light into a DLI (Daily Light Integral, mol/m²/day). When you stop, it tells you whether that is too low, good, or plenty for the plant you picked.

## How to measure

1. Lay the phone **screen-up at leaf height**, facing the light.
2. Keep the **top of the screen uncovered**. That is where the light sensor sits.
3. For a day's total, tap **Start day log** in the morning, before sunrise or before the grow light switches on, and **Stop** after dark.
4. While logging, the app keeps the screen on but dims it as low as it goes, so the screen does not light up the sensor. Keep the phone on a charger for long logs.

## Good to know

- Phone light sensors are not calibrated. The numbers are **estimates**, most useful for **comparing spots** (this windowsill vs. that one) rather than as exact measurements.
- Lux measures brightness as human eyes see it. Plants respond to light differently, which is why the app converts to PPFD using a factor for each light source. A real PAR/quantum meter is more accurate.
- The plant targets are rough guides from horticulture extension sources. Individual varieties differ.

## Build it yourself

The APK is built automatically by GitHub Actions on every push to `main` that changes the app. The latest build is always published as the release named `latest`.

To trigger a build by hand: **Actions → Build Plant Light APK → Run workflow**.

To build locally with Android Studio, open the `plantlight-app` folder. Plain Java, no external libraries, Android Gradle Plugin 8.7, compileSdk 35, minSdk 26.

## License

MIT. See [LICENSE](LICENSE). Free to use, change and share. Provided as is, with no warranty.

## Project layout

```
.github/workflows/build-apk.yml   builds the APK and publishes the "latest" release
plantlight-app/                   the Android project
  app/src/main/java/.../MainActivity.java   sensor reading, PPFD/DLI maths, UI
  app/src/main/java/.../GraphView.java      the scrolling graph
  app/src/main/res/                         app icon
```
