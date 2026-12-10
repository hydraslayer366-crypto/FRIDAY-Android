# FRIDAY – Android voice assistant (starter project)

A Kotlin Android starter implementing voice commands, app launching, YouTube/web search intents, Gemini API requests, notification-based WhatsApp/Instagram message reading and supported quick replies, and user-triggered microphone recording.

## Build

### Android Studio
1. Open this folder in Android Studio.
2. Install Android SDK Platform 35 and a compatible Android Gradle Plugin toolchain.
3. Sync Gradle and build `app` > `assembleDebug`.

### Termux
This script builds from Termux **when a working Android SDK is already installed and configured**. Android SDK setup on-device is not standardized and can be the difficult part; the script does not download proprietary SDK components.

```bash
pkg update
pkg install openjdk-17 gradle
export ANDROID_HOME="$HOME/android-sdk"  # change to your actual SDK path
export PATH="$ANDROID_HOME/platform-tools:$ANDROID_HOME/cmdline-tools/latest/bin:$PATH"
chmod +x build-termux.sh
./build-termux.sh
```

APK output: `FRIDAY-debug.apk`

## First-run setup
- Grant microphone permission for speech recognition and explicit audio recording.
- Open **Notification access** and enable FRIDAY to receive eligible WhatsApp/Instagram notifications.
- Add your own Gemini API key with **Set Gemini API key**.
- Use Android's normal app permissions and notification controls.

## Voice commands
- `open YouTube`
- `search YouTube for Tamil songs`
- `play YouTube cooking tutorials`
- `read messages`
- `reply I'll call you later`
- `start recording`
- `stop recording`
- `search the web for Android 15 features`
- `ask Gemini write a Kotlin function to sort a list`

## Important limitations and security
- YouTube searches open the official YouTube results page; playback and account-specific actions remain in YouTube.
- Notification access only exposes content that the other app actually posts in notifications. It cannot browse full chat history or bypass disappearing-message/privacy controls.
- Quick replies work only when a notification exposes a compatible RemoteInput action. Instagram and WhatsApp behavior varies by version, notification type, and device.
- This starter does not answer, reject, place, or record phone calls. Android call control requires supported dialer/default-role or telecom APIs and user-granted privileges. Call recording is intentionally not implemented.
- Screen capture requires MediaProjection consent and a foreground service; it is not silently enabled in this starter.
- Audio recording is user-triggered, displays an ongoing foreground notification, and saves to the app-specific external files directory. It is not a covert recorder.
- Gemini API key is stored in app-private preferences for this prototype. For production, use a backend proxy or Android Keystore-backed secret handling; never hardcode a key in source or publish it in an APK.
- The Gemini model endpoint can change; check Google's current Gemini API documentation if the request fails.
- This is a starter implementation, not a production-hardened assistant. Test on the target Android version and manufacturer device.

## Next production steps
Add a visible wake-word engine with battery-aware foreground operation, encrypted key storage, explicit website domain allowlists and page extraction, MediaProjection consent flow, accessibility only for narrowly scoped user-approved UI actions, and robust notification reply selection per conversation.
