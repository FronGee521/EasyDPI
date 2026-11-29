# EasyDPI 0.4.1-dev

Android Studio project foundation for Phone and Android TV.

## Implemented in this iteration
- Kotlin / Jetpack Compose app structure.
- Responsive phone/TV navigation layout.
- Persistent settings and platform selections using Preferences DataStore.
- Persistent custom host list with basic hostname validation.
- Persistent named profiles and default-profile selection.
- Home diagnostics summary for stored configuration.
- Active-network and Android validated-internet diagnostics.
- Optional DNS hostname lookup test using the device resolver.
- Expanded Russian/English labels.
- Profile data model and repository contract.
- Explicit connection state machine.
- Engine interface separated from Android UI.
- VPN permission/service boundary declared; no false claim that a tunnel is connected.
- RU/EN string catalog for the core screens.

## UI fixes in 0.4.1-dev
- Added the supplied EasyDPI mark as the Android launcher icon (adaptive icon plus legacy densities).
- Menu selection is stored independently per screen, so the active row remains highlighted after settings/data recompositions.
- The About screen now has a visible Back action and shows version/native component status.

## Added in 0.4.0-dev
- UI rebuilt to match the reference (phone + Android TV): header, status box/block, icon menu,
  description line, key hints. Static status chip, no animation. Icons, logo and globe are SVG
  (`design/svg`) with identical VectorDrawables in `res/drawable`.
- Real VPN path: `VpnService` (TUN, foreground notification, consent flow) -> hev-socks5-tunnel -> ByeDPI.
- Status becomes `Running` only after ByeDPI accepts connections and the tunnel was started.
- Logs screen shows ByeDPI output and network checks. Profiles carry ByeDPI arguments.

## Bypass behaviour (verified against upstream sources)
- **Scope** (Settings): `All` strategy on all traffic; `Lists` only for enabled platform domains and custom hosts
  (`--hosts <file> ... --auto=none`); `Auto` only after a reset/timeout is detected (`--auto=torst -T 3 ...`).
- **QUIC / UDP**: `Block` (`-U`, apps fall back to TCP, best for YouTube), `Pass`, `Fake` (`--udp-fake 3`).
- **DNS**: hev mapped DNS -> SOCKS5 domain names -> ByeDPI resolves them on the real network.
- **Strategy scan**: 28 candidates + a no-bypass baseline, probes read up to 16 KB per host, best one is selected
  automatically (profile "Auto") only if it beats the baseline.
- Every candidate and every Scope/QUIC argument form was started against a locally built upstream `ciadpi`
  (`tools/validate_strategies.py`) and proxied a request end to end.

## Not verified
- Not built with Gradle and not run on a device by me; no real network, so no strategy has been tested against a real DPI.
- Native binaries are built by CI (`.github/workflows/build.yml`) or by hand: see `docs/NATIVE_BUILD.md`.
- Custom DNS and auto-start are stored but not applied.

## Build and verification status
Open in Android Studio with JDK 17, sync Gradle, then run the `app` configuration. The source archive does not include Gradle Wrapper files, Android SDK/NDK toolchains, or the native engine binaries. In this environment I could run source/resource consistency checks, but could not perform a Gradle build, install the APK, or verify touch/navigation behavior on a device. Do not treat this source package as a device-tested release until the build and smoke-test checklist in `docs/RELEASE_CHECKLIST.md` passes.

## Licensing
Before distributing a derivative, include exact upstream license texts and notices for every incorporated component. ByeDPI is MIT; hev-socks5-tunnel is MIT; ByeByeDPI Android is GPL-3.0. Review the current upstream files and dependency versions before release.

## Diagnostic behavior
The Home diagnostic checks Android's active network state, Android's validated-internet capability, transport type, and resolves `example.com` using the device's configured resolver. This is a connectivity check, not a test of the custom DNS setting or a test of any DPI behavior.

## Strategy scan (0.4.0-dev)
Settings -> Strategy scan runs ~22 built-in ByeDPI argument sets against the hosts of enabled platform
lists (plus custom hosts), shows `ok/total` per strategy and saves the chosen one as the default profile.
Own implementation (not derived from ByeByeDPI). Candidate list: `StrategyScanner.kt`.
