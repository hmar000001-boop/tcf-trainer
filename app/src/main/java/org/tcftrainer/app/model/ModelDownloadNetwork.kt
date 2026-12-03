package org.tcftrainer.app.model

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

/** Current connection classification, used to ask before consuming metered data. */
enum class ModelDownloadNetwork {
    OFFLINE,
    UNMETERED,
    METERED,
}

object ModelDownloadNetworkStatus {
    fun current(context: Context): ModelDownloadNetwork {
        val manager = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return ModelDownloadNetwork.OFFLINE
        val network = manager.activeNetwork ?: return ModelDownloadNetwork.OFFLINE
        val capabilities = manager.getNetworkCapabilities(network) ?: return ModelDownloadNetwork.OFFLINE
        if (!capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return ModelDownloadNetwork.OFFLINE
        }
        return if (manager.isActiveNetworkMetered) ModelDownloadNetwork.METERED else ModelDownloadNetwork.UNMETERED
    }
}
