# Onyx Moon Apple TV Remote v2 (Carbon)

Native Android (Kotlin 2.0 + Jetpack Compose) Wi-Fi Apple TV remote control for Apple TV HD & Apple TV 4K (tvOS 15–18+ / 26+).

- **Application ID:** `com.onyxmoon.appletvremote.v2` (installs side-by-side alongside v1 `com.onyxmoon.appletvremote`)
- **Repository:** `denialpxenu/apple-tv-remote-v2-carbon` (private)

## Capabilities
- **Wi-Fi Discovery & Dropdown Switcher:** Android `NsdManager` + `WifiManager.MulticastLock` scanning `_companion-link._tcp.`, deduplicated by stable `rpHA` device identity across tvOS 18+ MAC rotations and DHCP IP changes, plus manual IP entry and Wake-on-LAN (`rpMac`) magic packet support.
- **4-Digit PIN Keypad & Hardware-Backed Keystore Persistence:** Full RFC 5054 3072-bit SRP-6a Pair-Setup + X25519/Ed25519 Pair-Verify + ChaCha20-Poly1305 encrypted OPACK framing. Credentials are encrypted with Android Keystore AES-256-GCM; last paired Apple TV auto-reconnects when the app resumes.
- **Full iOS Remote Control Set:**
  - Switchable Touch Surface (`_hidT` swipe/tap/hold) and Clickpad D-Pad Ring (`_hidC` Up/Down/Left/Right/Select) with tactile haptics.
  - Back (`<`, tap = Back, hold = Home Screen) and TV / Home (tap = TV/Home, double-tap = App Switcher, hold = Control Center).
  - Play / Pause, Skip `-10s` / `+10s`, Previous / Next Track, Mute, Volume `−`/`+`, and Android physical volume-rocker forwarding.
  - Power toggle (Wake / Sleep + `TVRCSessionStart` v1.2 `FetchAttentionState`).
  - Captions (`CC`) toggle, Launchable Apps sheet, and expandable Live TV bar (`Guide`, `Ch +`, `Ch −`, `Pg Up`, `Pg Dn`).
  - **Android Keyboard (RTI):** Apple `RTIKeyedArchiver` binary plists (`_tiStart` / `_tiC`) supporting text insertion, backspace deletion (`deletionCount`), and full field clear.
  - **Siri Push-to-Talk Audio Streaming (`_siA`):** Captures 16 kHz mono mic audio via `AudioRecord`, encodes 20 ms Opus frames via Android `MediaCodec` (`audio/opus`), and streams `_siA` OPACK packets with a live RMS waveform bar. *(Note: tvOS Siri voice transcription may also enforce Apple ID/iCloud Siri authorization on the Apple TV; see `docs/PROTOCOL_SPEC.md`.)*

## Build & Test
```bash
JAVA_HOME=~/.local/jdk-17 ANDROID_HOME=~/.local/android-sdk \
  ./gradlew :protocol:test :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease --no-daemon
```
