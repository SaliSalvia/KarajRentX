package ir.karajrent.x.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Traffic uses the system route: direct or through whatever system VPN the user runs. We only detect it, never configure it. */
object VpnDetector {
    fun isVpnActive(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        return cm.allNetworks.any { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true }
    }
}
