# Apple TV Companion Link Protocol Specification (v2 Carbon)

Wire-level specification for controlling Apple TV HD / 4K (tvOS 15–18+ / 26+) over Wi-Fi from Android, reverse-engineered to match the iOS Control Center Apple TV Remote.

## 1. Wi-Fi Service Discovery (mDNS / Android NSD)
- Service type: `_companion-link._tcp.`
- Stable identity order: TXT `rpHA` -> `rpBA` -> `rpMac` -> normalized service name (protects against tvOS 18+ MAC address rotation and DHCP IP changes).
- Requires `CHANGE_WIFI_MULTICAST_STATE` and an active `WifiManager.MulticastLock`.

## 2. Frame Header & ChaCha20-Poly1305 Transport
- 4-byte frame header: `[1B frameType][3B big-endian wireLength]`.
- `frameType`: `0x03=PS_Start`, `0x04=PS_Next`, `0x05=PV_Start`, `0x06=PV_Next`, `0x07=U_OPACK`, `0x08=E_OPACK`, `0x09=P_OPACK`.
- Post-Pair-Verify transport: ChaCha20-Poly1305 with 12-byte little-endian counter nonces (`0, 1, 2, ...` per direction), 4-byte header passed as AAD, and 16-byte Poly1305 tag included in `wireLength`. Keys derived via HKDF-SHA512 (`salt=""`, `info="ClientEncrypt-main"` / `"ServerEncrypt-main"`).

## 3. HAP Pair-Setup (4-Digit PIN) & Pair-Verify
- **Pair-Setup (M1–M6):** SRP-6a over RFC 5054 3072-bit group (`g=5`, SHA-512, username `"Pair-Setup"`, password = exact 4-char PIN preserving leading zeros). Exchanges Ed25519 long-term public keys encrypted with HKDF-derived `Pair-Setup-Encrypt-*` key (`PS-Msg05` / `PS-Msg06`).
- **Pair-Verify (M1–M4):** Ephemeral X25519 ECDH + Ed25519 mutual signature verification encrypted under `Pair-Verify-Encrypt-*` (`PV-Msg02` / `PV-Msg03`), yielding fresh session keys without re-prompting for a PIN.

## 4. tvOS 15–18+ / 26+ Session Initialization Sequence
1. `_systemInfo` (`_t=2`)
2. `_touchStart` (`_t=2`, `1000.0 x 1000.0`)
3. `_sessionStart` (`_t=2`, `_srvT="com.apple.tvremoteservices"`)
4. `TVRCSessionStart` (`_t=2`, `ProtocolVersionKey="1.2"`, required for `FetchAttentionState` on tvOS 18.4+/26+)
5. `_tiStart` (`_t=2`, Remote Text Input session + focus subscription)
6. `_interest` (`_t=1`, `_regEvents=["_iMC"]`)

## 5. Complete iOS Remote Control Mapping
- **HID Commands (`_hidC`, `_hBtS=1` down / `2` up):**
  - `1` Up, `2` Down, `3` Left, `4` Right
  - `5` Menu / Back (tap = Back, hold = Home Screen)
  - `6` Select (tap = Select, hold = Context Menu)
  - `7` Home / TV (tap = TV/Home, double-tap = App Switcher, hold = Control Center)
  - `8` Volume Up, `9` Volume Down
  - `10` Siri (hold while streaming `_siA` Opus audio)
  - `11` Screensaver, `12` Sleep, `13` Wake
  - `14` Play / Pause
  - `15` Channel Up, `16` Channel Down, `17` Guide, `18` Page Up, `19` Page Down
- **Touch Surface (`_hidT`, `_t=1`):** `_cx`, `_cy` in `0..1000`, `_tPh` (`1=Press`, `3=Move/Hold`, `4=Release`, `5=Click`), `_tFg=1`, `_ns` relative nanoseconds.
- **Media Control (`_mcc`, `_t=2`):** `1=Play`, `2=Pause`, `3=NextTrack`, `4=PreviousTrack`, `5=GetVolume`, `6=SetVolume (_vol)`, `7=SkipBy (_skpS: -10.0 / +10.0)`, `8..11=FF/RW`, `12..13=Get/SetCaptionSettings (_capOn)`.
- **Android Keyboard (`_tiStart` / `_tiStarted` / `_tiStopped` / `_tiC`):** Apple `bplist00` (`NSKeyedArchiver` / `RTIKeyedArchiver`) carrying `sessionUUID`, `contextBeforeInput`, `TIKeyboardOutput.insertionText`, `deletionCount`, and `textToAssert`.
- **Siri Voice Audio Streaming (`_siA`, `_t=1`):** `_c = { 3: rawConcatenatedOpusBytes, 4: rmsLevelFloat, 5: [{1: sizeBytes, 2: byteOffset}, ...] }` with 16 kHz mono 20 ms Opus frames from Android `AudioRecord` + `MediaCodec` (`audio/opus`). *(Caveat: tvOS may additionally require Apple ID / iCloud Siri enablement on the Apple TV to transcribe voice packets; documented in `pyatv#2875`.)*
- **Power & Launchable Apps:** `FetchAttentionState` (`1=Asleep`, `2=Screensaver`, `3=Awake`, `4=Idle`), `FetchLaunchableApplicationsEvent`, `_launchApp` (`_bundleID`).
