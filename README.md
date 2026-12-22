# JARVIS AI — Android Personal Assistant

A futuristic blue holographic personal AI assistant built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Firebase AI Logic (Gemini)**, **ElevenLabs Voice API**, **Room**, and **DataStore**.

## Architecture
- `ui/dashboard/` — Mobile-first & 3-column tablet/landscape HUD dashboard with expandable telemetry panels
- `ui/orb/` — Real-time 3D Fibonacci particle sphere renderer with concentric holographic rings, energy pulses, circular audio equalizer, and battery-saver mode
- `ui/chat/` — Streaming multilingual chat, voice input, Photo Picker multimodal vision, copy & conversation history
- `ui/memory/` — Local Room persistent memory manager with search, category filters, and optional Keystore AES-256-GCM encryption
- `ui/weather/` — Live weather via Open-Meteo HTTPS API with city autocomplete & coarse location support
- `ui/system/` — Real Android telemetry (battery, network, storage, RAM, volume, device info)
- `ui/settings/` — Gemini model selection, ElevenLabs API key vault (Android Keystore), voice sliders, wake word toggle, visual quality, and privacy controls
- `ai/` — `JarvisPersonality` & `GeminiService` (Firebase AI Logic with split-timeout failover & App Check)
- `voice/` — `ElevenLabsService`, `SpeechRecognitionManager`, and `AudioPlayerManager` (MP3 + Visualizer + Android TTS fallback)
- `wakeword/` — `WakeWordService` foreground service with persistent notification for on-device "Hey Jarvis" detection
- `actions/` — Strict allowlist `AssistantAction` and verified `ActionExecutor` with confirmation dialogs for sensitive actions
- `security/` — Android Keystore AES-256-GCM `SecureStorage`

## Requirements
- **JDK:** 17+
- **Android SDK:** API 37 (minSdk 24, targetSdk 37)
- **Android Studio:** Latest stable release supporting AGP 9.x & Kotlin 2.4

## Building the APK
Run from the project root:
```bash
./gradlew assembleDebug
```
The generated APK is located at:
```
app/build/outputs/apk/debug/app-debug.apk
```
To rename it to `Jarvis-debug.apk`:
```bash
cp app/build/outputs/apk/debug/app-debug.apk Jarvis-debug.apk
```

### Building on a Smartphone (Cloud Build)
1. Push this project to a private GitHub repository.
2. Add a GitHub Actions workflow using `ubuntu-latest`, `actions/setup-java@v4` (Java 17), and `android-actions/setup-android@v3`.
3. Run `./gradlew assembleDebug` and upload `app/build/outputs/apk/debug/app-debug.apk` as a workflow artifact named `Jarvis-debug.apk`.
4. Download and install the APK directly on your phone (e.g., Vivo X200 Pro).

## Configuration Notes
- **Gemini AI:** Uses Firebase AI Logic with App Check attestation. No client-side Gemini API key is required or bundled in the APK.
- **ElevenLabs Voice:** Open **Settings → ElevenLabs Voice Engine** to enter your own authorized API key and voice ID. Keys are encrypted locally using Android Keystore AES-256-GCM. If no key is entered, JARVIS gracefully uses Android Text-to-Speech.
- **Security Warning:** Any third-party API credential stored on a client device can potentially be inspected on compromised/rooted devices; use a backend proxy for production distribution.
