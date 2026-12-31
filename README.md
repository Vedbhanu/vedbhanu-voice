# vedbhanu Voice

A voice keyboard for Android. Tap the microphone, speak English, tap again, and your words are typed into whichever app you are using. It works without internet.

- **Works next to your normal keyboard.** Switch to it when you want to speak. The ABC key takes you back.
- **Private by design.** Speech is turned into text on the phone. The app has no internet permission, and recordings are never saved.
- **Your own words.** Add the names and terms you use. If it keeps writing one wrongly, tell it what to write instead. Each person has their own list, kept on their phone.

Needs Android 8 or newer and a 64-bit ARM phone, which covers almost all recent phones.

## Install

1. Download the APK from this project's Releases page and open it on your phone. Allow your browser to install apps if Android asks.
2. Open **vedbhanu Voice** and allow the microphone.
3. Tap **Open keyboard settings**, then the switch next to **vedbhanu Voice**. Android shows a warning for every keyboard you add. Tap OK.
4. Back in the app, tap **Choose keyboard** and pick **vedbhanu Voice**.

## Permissions

Only the microphone. There is no internet or accessibility permission. Voice typing is switched off in password boxes.

## Limits

- English only for now. Mixing Hindi and English in one sentence will not work well.
- One recording can last up to five minutes.
- If the text box is gone when you finish speaking, the text is copied so you can paste it.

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

Full licence texts are in `licenses/` and inside the app file. The speech model was trained mainly on [YODAS v3](https://huggingface.co/datasets/espnet/yodas3) (CC BY 3.0).
