# SonicSync — Bluetooth Audio Controller

SonicSync is an Android app for managing Bluetooth audio and tuning the listening experience. The project is written in Kotlin and uses Jetpack Compose.

## Current project structure

- `app/` — Android application source and resources
- `app/src/main/java/com/example/audio/` — audio and Bluetooth-related logic
- `app/src/main/java/com/example/ui/` — Compose UI, screens, and view models
- `gradle/` — Gradle wrapper configuration

## Features represented in the source

- Bluetooth audio device monitoring
- Audio controls and equalizer interface
- Audio visualisation and sound effects components
- Bengali and English UI strings
- Optional Firebase authentication, Firestore, and Analytics integration

> **Note:** Features can depend on Android version, device hardware, permissions, and manufacturer audio support. Test on a physical Android device before describing every feature as fully supported.

## Requirements

- Android Studio (a current stable version)
- JDK compatible with the Android Gradle Plugin configured by this project
- Android SDK required by the project (compile SDK 36)
- An Android device or emulator; Bluetooth/audio functionality is best tested on a physical device

## Open and run

1. Clone this repository.
2. Open the project folder in Android Studio.
3. Allow Gradle sync to finish and install any requested Android SDK components.
4. If using Firebase, create your own Firebase project and register the Android application using the application ID in `app/build.gradle.kts`.
5. Download your own `google-services.json` from Firebase and place it in `app/`.
6. Configure any required local secrets in `.env` based on `.env.example`. Never commit real API keys or credentials.
7. Run the `app` configuration on a device or emulator and grant the permissions requested by Android.

## Firebase setup

The original Firebase configuration files have intentionally not been included in this public-ready archive. Each developer should use their own Firebase project configuration.

If you do not need Firebase, review the Firebase plugins, dependencies, and Firebase initialization/authentication code before building without it.

## Permissions

Depending on Android version and features used, the app may request Bluetooth connection, audio recording, notification, foreground-service, and network permissions. Review the Android permission prompts and grant only those needed for the feature being tested.

## Security

- Do not commit `.env`, API keys, signing keys, keystores, passwords, or private service-account files.
- Keep Firebase Security Rules appropriately restricted. Do not rely on hiding the client configuration file as a security control.
- Restrict Google API keys to the required APIs and Android app identity where applicable.
- If a credential was accidentally made public, rotate or revoke it.

## Build

Use Android Studio's Gradle sync and Build menu. You can also build from a terminal with the Gradle wrapper:

```bash
# Windows PowerShell
.\gradlew.bat assembleDebug

# macOS / Linux
./gradlew assembleDebug
```

The generated debug APK is normally under `app/build/outputs/apk/debug/`.

## Contributing

Issues and pull requests are welcome. Please describe the device model, Android version, and steps to reproduce when reporting a bug.

## License

No license has been added yet. Until the project owner chooses a license, others do not automatically receive permission to reuse, modify, or distribute the code.
