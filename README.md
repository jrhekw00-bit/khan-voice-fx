# KHAN VOICE FX

A native Android real-time voice changer application built with **Kotlin**, **Jetpack Compose**, and a low-latency **C++ / Google Oboe (`1.11.0`)** full-duplex DSP audio engine.

---

## Features

- **Clean Black & White Studio UI**: High-contrast monochrome Jetpack Compose interface with a large central `MIC ON / MIC OFF` button, live input/output meters, clip-guard indicator, and latency telemetry.
- **8 Real-Time Voice Effects** (selectable buttons, zero fake stubs):
  1. **Normal Voice** — Clean DC-filtered studio pass-through with limiter protection.
  2. **Loud Voice** — Broadcast presence EQ + soft-saturation loudness boost.
  3. **Echo Voice** — Tunable circular delay line with feedback loop damping.
  4. **Robot Voice** — Metallic carrier ring modulation + short comb resonator.
  5. **Deep Voice** — Low-latency dual-tap Hann-windowed pitch shift down + warm low-shelf EQ.
  6. **Monster Voice** — Deep sub-pitch shift + growl modulation + cavern slapback.
  7. **Baby Voice** — Upward pitch shift + bright vocal presence EQ.
  8. **Bass Boost** — Low-shelf EQ + sub-harmonic warmth + protective limiter.
- **Audio Controls**:
  - **Effect Intensity** (`0% – 100%`)
  - **Microphone Gain** (`0.2x – 3.0x`) with automatic soft-knee peak limiting (`CLIP GUARD`)
  - **Echo Delay** (`50 ms – 750 ms`), **Echo Feedback** (`0% – 85%`), and **Layer Echo** toggle
  - **Headphone Monitoring** toggle with live audio route detection (`Wired Headset`, `USB Audio`, `Bluetooth`, `Speaker`)
  - **Safe Unplug & Call Interruption Handling**: Automatically mutes monitoring on `ACTION_AUDIO_BECOMING_NOISY` (headphone unplug) and pauses cleanly on `AudioFocus` loss (incoming calls).
  - **Processed WAV Clip Recorder & Share**: Records real-time processed audio directly to a 16-bit PCM `.wav` file with built-in preview playback and Android share sheet integration.

---

## Project Architecture

```text
khan-voice-fx/
├── app/                          # Android UI, permissions, foreground mic service, audio routing
│   └── src/main/java/com/khanvoicefx/app/
│       ├── MainActivity.kt
│       ├── audio/
│       │   ├── AudioDeviceMonitor.kt
│       │   ├── AudioFocusHandler.kt
│       │   ├── ClipPlayer.kt
│       │   └── VoiceFxForegroundService.kt
│       └── ui/
│           ├── VoiceFxScreen.kt
│           ├── VoiceFxUiState.kt
│           ├── VoiceFxViewModel.kt
│           ├── components/
│           │   ├── AudioMeters.kt
│           │   ├── CallingCompatibilitySheet.kt
│           │   ├── ControlsPanel.kt
│           │   └── EffectGrid.kt
│           └── theme/Theme.kt
└── audio-engine/                 # Native Oboe C++ DSP library + Kotlin JNI facade
    └── src/main/
        ├── cpp/
        │   ├── CMakeLists.txt
        │   ├── OboeAudioEngine.h / .cpp
        │   ├── voice_fx_jni.cpp
        │   └── dsp/
        │       ├── BiquadFilter.h
        │       ├── DelayLinePitchShifter.h
        │       ├── DspTypes.h
        │       ├── EchoProcessor.h
        │       ├── Limiter.h
        │       └── VoiceDspPipeline.h / .cpp
        └── java/com/khanvoicefx/audio/
            ├── AudioConfig.kt
            ├── AudioTelemetry.kt
            ├── KhanAudioEngine.kt
            ├── NativeAudioBridge.kt
            ├── VoiceEffect.kt
            └── WavClipRecorder.kt
```

---

## WhatsApp & Facebook Messenger Calling Compatibility

### Technical Reality on Android
On standard (unrooted) Android devices, **third-party apps cannot directly replace or inject processed audio into the live microphone stream of WhatsApp or Facebook Messenger calls**:
1. **Per-App Audio Capture Isolation (Android 10+)**: VoIP apps capture via protected `VOICE_COMMUNICATION` streams routed directly from the Android Audio HAL. Other user-space apps cannot push PCM buffers into another app's `AudioRecord` input.
2. **Exclusive Call Focus**: Active VoIP calls hold priority microphone focus; attempting concurrent capture causes initialization failures or call mic drops.
3. **End-to-End Encrypted Pipelines**: WhatsApp and Messenger encode and encrypt audio inside their native WebRTC/Signal pipelines immediately after `AudioRecord` capture.
4. **No Policy Workarounds**: KHAN VOICE FX intentionally avoids accessibility tricks, root hooking, or unauthorized call interception.

### Legitimate Alternatives Implemented in KHAN VOICE FX
1. **Record & Share Processed Voice Clips**: Record your real-time processed voice as a clean `.wav` clip directly on the dashboard and share it straight into WhatsApp or Messenger chats via `FileProvider`.
2. **External Hardware Routing**: Enable **Headphone Monitoring** and route the 3.5mm jack or USB-C DAC output into an external TRRS audio splitter/interface or mixer connected to a second calling/streaming device.
3. **Clean Call Interruption Handling**: If a WhatsApp, Messenger, or cellular call arrives while KHAN VOICE FX is running, `AudioFocusHandler` automatically pauses the engine so your call microphone works without conflicts.

---

## Setup & Building the Debug APK

### Prerequisites
- **Android Studio** (Ladybug / Meerkat or newer)
- **JDK 17**
- **Android SDK Platform 35** (`compileSdk = 35`, `minSdk = 24`)
- **Android NDK** (e.g., `27.x` or `26.x` via Android Studio SDK Manager)
- **CMake 3.22.1+** (via Android Studio SDK Manager)

### Steps in Android Studio
1. Open the project folder (`khan-voice-fx`) in **Android Studio**.
2. Wait for **Gradle Sync** to download dependencies (including `com.google.oboe:oboe:1.11.0` via Prefab).
3. Verify SDK Manager has **Android SDK 35**, **NDK (Side by side)**, and **CMake 3.22.1** installed.
4. Select **Build -> Build Bundle(s) / APK(s) -> Build APK(s)** to generate `app/build/outputs/apk/debug/app-debug.apk`.

### Building via Command Line (once Gradle wrapper / SDK is configured)
```powershell
# Generate wrapper if opening from CLI without Android Studio first:
gradle wrapper

# Run JVM unit tests:
.\gradlew test

# Build Debug APK:
.\gradlew :app:assembleDebug
```
The Debug APK will be generated at:
`app\build\outputs\apk\debug\app-debug.apk`

---

## Testing Checklist (Redmi 12 & Android Devices)

1. **Permissions**: Launch app -> grant `RECORD_AUDIO` (and optional notification permission on Android 13+).
2. **Headphone Monitoring**: Plug in wired 3.5mm headphones on Redmi 12 -> verify top badge changes to `HEADSET`. Turn `MIC ON`, speak, and verify low-latency monitoring in headphones.
3. **All 8 Effects**: Switch across `Normal Voice`, `Loud Voice`, `Echo Voice`, `Robot Voice`, `Deep Voice`, `Monster Voice`, `Baby Voice`, and `Bass Boost` while speaking; verify Intensity, Mic Gain, Echo Delay, and Echo Feedback sliders respond smoothly without clicks or clipping.
4. **Telemetry & Latency**: Check the Signal Monitor card for `AAudio` backend, native sample rate (`48000 Hz`), estimated latency, and `XRuns` staying near `0`.
5. **Unplug Protection**: Unplug wired headphones while `MIC ON` -> verify monitoring mutes automatically with status banner instead of causing speaker feedback.
6. **Interruption Recovery**: Receive a call or play another audio app -> verify KHAN VOICE FX pauses cleanly via `AudioFocus`.
7. **Clip Record & Share**: Tap `RECORD CLIP`, speak with an effect, tap `STOP REC`, preview with Play, and tap `SHARE` to send to WhatsApp/Messenger.
