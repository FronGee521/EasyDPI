# Release checklist

## Completed source features in 0.3.0-dev
- Compose UI, Phone/TV responsive navigation
- DataStore persistence: settings, platform list, hosts and profiles
- Hostname input validation and host deletion
- Profile creation, selection and deletion
- Active-network, validated-internet and transport diagnostics
- DNS hostname lookup through the device resolver
- Russian and English labels for the main workflows

## Still required before a real network-client release
- Select and pin an upstream engine revision
- Review and package all upstream license notices
- Implement and test TUN packet forwarding
- Integrate engine lifecycle, readiness and crash recovery
- Apply DNS and profile routing to the actual data plane
- Add VPN consent flow and explicit connect/disconnect controls
- Add IPv4/IPv6, TCP/UDP, DNS leak and network-handover tests
- Verify Android TV remote focus order and real device behavior
- Run Gradle build, lint, unit tests and instrumentation tests
- Produce signed APK/AAB and verify install/upgrade/uninstall

The app must not report a connected VPN until the engine confirms readiness.
