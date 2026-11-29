package hev.htproxy

/**
 * JNI binding for hev-socks5-tunnel (MIT). The package and class name must match
 * the native library build: verify it against the pinned upstream revision.
 */
object TProxyService {
    @JvmStatic external fun TProxyStartService(configPath: String, fd: Int)
    @JvmStatic external fun TProxyStopService()

    val available: Boolean by lazy {
        try { System.loadLibrary("hev-socks5-tunnel"); true } catch (_: UnsatisfiedLinkError) { false }
    }
}
