# Ord

Ord feeds you Swedish vocabulary to your home screen at your desired frequency. Every time you open your phone to doomscroll you get one fresh word to learn. Most importantly, it looks *perfekt*.  

## Features

- Over 10,000 entries with verb groups, inflections, meanings and example sentences.
- Sorted into Beginner, Intermediate and Advanced, plus topics from food to formal language.
- Refresh at your own pace.
- Like a word with heart button or mark it learned with cross button. Swipe it off either list to undo.
- A minimalist widget design with some appearance settings.

## Download

Open **Releases** and download the latest file for your device.

- **Android 8+** — Install the APK, open Ord and add the Ord widget.
- **iPhone or iPad** — Install [Scriptable](https://apps.apple.com/app/id1405459188), open the `.scriptable` file with it and run **Ord** once. Add a medium Scriptable widget, then edit it to select **Ord**. iOS controls refresh timing.

## Project

```text
android/                      Android Studio project
  app/src/main/assets/        Shared vocabulary, attributions and Android fonts
ios/                          Scriptable widget, reader and packaging script
```

Open `android/` in Android Studio with JDK 17 and SDK 34. To build the iOS import, run `python ios/build.py` with Python 3.10+ and JDK 17.

## Sources and licenses

[Swedish Kelly](https://sprakbanken.se/en/resources/kelly) and [SALDO](https://sprakbanken.se/en/resources/saldom) provide vocabulary and inflections. Definitions and examples draw on Wiktionary, Folkets lexikon, Tatoeba and Europarl.

The adapted dictionary uses [CC BY-SA 4.0](https://creativecommons.org/licenses/by-sa/4.0/). The [SVALex](https://sprakbanken.se/en/resources/svalex)-based grading uses [CC BY-NC-SA 4.0](https://creativecommons.org/licenses/by-nc-sa/4.0/), so the combined deck is for noncommercial use. [Bundled fonts](android/app/src/main/assets/fonts/) use the SIL Open Font License. These licenses do not cover the app code.

[Full credits](android/app/src/main/assets/CREDITS.txt) · [Example attributions](android/app/src/main/assets/sources.tsv)
