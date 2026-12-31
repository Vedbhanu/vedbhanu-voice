# vedbhanu Voice

A microphone bubble for Android. Tap it, speak English, tap again, and your words are typed into whichever app you are using. It works without internet.

- **Works with your own keyboard.** The bubble appears when a keyboard opens. Drag it where you like.
- **Private by design.** Speech is turned into text on the phone. The app has no internet permission, and recordings are never saved.
- **Your own words.** Add the names and terms you use. If it keeps writing one wrongly, tell it what to write instead. Each person has their own list, kept on their phone.

Needs Android 8 or newer and a 64-bit ARM phone, which covers almost all recent phones.

## Install

1. Download the APK from this project's Releases page and open it on your phone. Allow your browser to install apps if Android asks.
2. Open **vedbhanu Voice** and allow the microphone.
3. Turn on the bubble in Accessibility settings. If Android says "Restricted setting", open App info, tap the three dots, choose **Allow restricted settings**, and try again.

## Why it asks for Accessibility

Android has no smaller permission that lets one app show a button over others and type into them. This app uses it to see when a keyboard is open, find the text box you are in, and type your words there. The bubble hides in password boxes. The code that does this is in `BubbleService.java` and `TextInserter.java`.

## Limits

- English only for now. Mixing Hindi and English in one sentence will not work well.
- One recording can last up to five minutes.
- Where an app blocks typing, the text is copied so you can paste it.

## Build

Needs JDK 17, Android SDK 35 with NDK 27.0.12077973 and CMake 3.22.1, and Rust with the `aarch64-linux-android` target.

```bash
scripts/prepare.sh
./gradlew testDebugUnitTest assembleDebug
```

`prepare.sh` downloads a pinned version of the speech engine and its English model. Release builds are signed when a `keystore.properties` file is present.

## Credits

- Speech recognition: [TinyASR](https://github.com/dkaraush/tinyasr), Apache License 2.0
- Speech detection: [Silero VAD](https://github.com/snakers4/silero-vad), MIT License
