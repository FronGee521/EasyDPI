# Engine integration acceptance checklist

A production adapter is not complete until all items pass:

- Native binaries are built from pinned source revisions for `arm64-v8a`, `armeabi-v7a`, `x86_64` (and `x86` only if required).
- All upstream license and copyright notices are packaged.
- Android VPN permission is requested through `VpnService.prepare`.
- TUN MTU, routes, DNS servers and allowed/disallowed applications are explicit.
- The packet-forwarding engine receives the established TUN file descriptor.
- The local proxy/engine is ready before traffic routes are installed.
- Stop closes the engine first, then the TUN descriptor and service.
- Process death, Android revocation, network changes and boot behavior are handled.
- No connection state becomes RUNNING until the engine reports readiness.
- Device tests cover IPv4, IPv6, DNS, TCP, UDP, Wi-Fi/cellular handover and Android TV Ethernet.
