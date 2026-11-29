# Native components

The app needs two prebuilt native pieces per ABI. They are NOT included in this source package
(nothing could be downloaded or compiled here). Without them the app starts, shows `Failed`
and writes the missing file names to Logs; it never reports `Running` without a working engine.

```
app/src/main/jniLibs/<abi>/libbyedpi.so               # ByeDPI proxy, built as an EXECUTABLE and renamed
app/src/main/jniLibs/<abi>/libhev-socks5-tunnel.so    # hev-socks5-tunnel JNI library
```
`<abi>`: `arm64-v8a`, `armeabi-v7a`, `x86_64` (add `x86` only if needed).

## ByeDPI (MIT) - https://github.com/hufrea/byedpi
Build the stock `ciadpi` binary with the NDK toolchain for each ABI, e.g.
`make CC=aarch64-linux-android26-clang` (from `$NDK/toolchains/llvm/prebuilt/*/bin`), then copy it
to `jniLibs/<abi>/libbyedpi.so`. It is launched as a child process from `nativeLibraryDir`
(`extractNativeLibs=true` / `useLegacyPackaging = true` are already set).

## hev-socks5-tunnel (MIT) - https://github.com/heiher/hev-socks5-tunnel
Clone with `--recursive`, build with `ndk-build` for each ABI, copy `libhev-socks5-tunnel.so`.
`app/src/main/java/hev/htproxy/TProxyService.kt` declares `TProxyStartService(String, int)` and
`TProxyStopService()`. The package/class name and signatures must match the pinned upstream revision
(check its JNI source before release).

## Checks before trusting it
- Pin upstream commits; package their LICENSE files.
- `EasyDpiVpnService` passes `tun.fd` and closes the ParcelFileDescriptor after `TProxyStopService()`;
  confirm against upstream whether hev closes the fd itself.
- UDP is not forwarded (ByeDPI is TCP-only). DNS goes through hev `mapdns` -> SOCKS5 domain names -> ByeDPI.
- The default strategy (`--disorder 1 --tlsrec 1+s`) is only a starting point: strategies are provider-specific.

## Without a PC
`.github/workflows/build.yml` builds both native libraries and the debug APK on GitHub.
Upload the project to a GitHub repo, open Actions -> "Build APK" -> Run workflow, then download
the `EasyDPI-debug-apk` artifact. The hev step may need small path fixes on first run.
