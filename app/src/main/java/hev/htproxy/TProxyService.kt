package hev.htproxy

/**
 * JNI binding for hev-socks5-tunnel (MIT). hev's JNI_OnLoad registers ALL four methods with these
 * exact names and signatures (src/hev-jni.c), so all four must be declared even if unused.
 */
object TProxyService {
    @JvmStatic external fun TProxyStartService(configPath: String, fd: Int): Boolean
    @JvmStatic external fun TProxyStopService(): Boolean
    @JvmStatic external fun TProxyIsRunning(): Boolean
    @JvmStatic external fun TProxyGetStats(): LongArray?

    val available: Boolean by lazy {
        try { System.loadLibrary("hev-socks5-tunnel"); true } catch (_: UnsatisfiedLinkError) { false }
    }
}
