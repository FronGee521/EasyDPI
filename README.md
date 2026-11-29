# EasyDPI 0.4.0-dev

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

## Added in 0.4.0-dev
- UI rebuilt to match the reference (phone + Android TV): header, status box/block, icon menu,
  description line, key hints. Static status chip, no animation. Icons, logo and globe are SVG
  (`design/svg`) with identical VectorDrawables in `res/drawable`.
- Real VPN path: `VpnService` (TUN, foreground notification, consent flow) -> hev-socks5-tunnel -> ByeDPI.
- Status becomes `Running` only after ByeDPI accepts connections and the tunnel was started.
- Logs screen shows ByeDPI output and network checks. Profiles carry ByeDPI arguments.

## Not implemented / not verified
- Native binaries are not bundled: see `docs/NATIVE_BUILD.md`. Not built with Gradle, not run on a device.
- Platform lists, custom hosts, custom DNS and auto-start are stored but not applied to traffic.
- No automatic strategy scanner; UDP/QUIC is not forwarded.

## Build
Open in Android Studio with JDK 17, sync Gradle, then run the `app` configuration. This source package has not been built with Gradle or tested on a physical Android device in this environment.

## Licensing
Before distributing a derivative, include exact upstream license texts and notices for every incorporated component. ByeDPI is MIT; hev-socks5-tunnel is MIT; ByeByeDPI Android is GPL-3.0. Review the current upstream files and dependency versions before release.

## Diagnostic behavior
The Home diagnostic checks Android's active network state, Android's validated-internet capability, transport type, and resolves `example.com` using the device's configured resolver. This is a connectivity check, not a test of the custom DNS setting or a test of any DPI behavior.

## Strategy scan (0.4.0-dev)
Settings -> Strategy scan runs ~22 built-in ByeDPI argument sets against the hosts of enabled platform
lists (plus custom hosts), shows `ok/total` per strategy and saves the chosen one as the default profile.
Own implementation (not derived from ByeByeDPI). Candidate list: `StrategyScanner.kt`.
