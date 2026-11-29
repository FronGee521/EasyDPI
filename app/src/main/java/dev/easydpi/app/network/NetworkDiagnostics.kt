package dev.easydpi.app.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetAddress

data class DiagnosticResult(
    val networkAvailable: Boolean,
    val validatedInternet: Boolean,
    val transport: String,
    val dnsAddress: String?,
    val dnsResolved: Boolean?,
    val detail: String
)

class NetworkDiagnostics(private val context: Context) {
    suspend fun inspect(dnsHost: String?): DiagnosticResult = withContext(Dispatchers.IO) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }
        val available = network != null && caps != null
        val validated = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        val transport = when {
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Mobile"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true -> "VPN"
            available -> "Other"
            else -> "Offline"
        }
        val target = dnsHost?.trim()?.takeIf { it.isNotEmpty() }
        val resolved = if (target == null) null else try {
            InetAddress.getAllByName(target).isNotEmpty()
        } catch (_: Exception) {
            false
        }
        DiagnosticResult(
            networkAvailable = available,
            validatedInternet = validated,
            transport = transport,
            dnsAddress = target,
            dnsResolved = resolved,
            detail = when {
                !available -> "No active network"
                !validated -> "Network exists, but Android has not validated internet access"
                resolved == false -> "DNS lookup failed for the supplied hostname"
                else -> "Network checks completed"
            }
        )
    }
}
