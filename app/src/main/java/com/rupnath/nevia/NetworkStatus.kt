package com.rupnath.nevia

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.PhoneStateListener
import android.telephony.SubscriptionManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyDisplayInfo
import android.telephony.TelephonyManager
import androidx.annotation.RequiresApi
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay

// level: 0 से 4 डंडियाँ, -1 मतलब ताकत पता नहीं
data class NetworkStatus(
    val label: String = "Offline",
    val level: Int = 0,
    val isWifi: Boolean = false
)

@Composable
fun rememberNetworkStatus(): NetworkStatus {
    val context = LocalContext.current.applicationContext
    var status by remember { mutableStateOf(NetworkStatus()) }
    var displayType by remember { mutableStateOf(0) }
    var overrideType by remember { mutableStateOf(0) }
    var phoneAllowed by remember { mutableStateOf(hasPhonePermission(context)) }

    DisposableEffect(phoneAllowed) {
        val phone = dataPhone(context)
        val onChange: (Int, Int) -> Unit = { type, override ->
            displayType = type
            overrideType = override
        }
        val stop: () -> Unit = try {
            when {
                Build.VERSION.SDK_INT >= 31 -> listenNew(context, phone, onChange)
                Build.VERSION.SDK_INT == 30 -> listenOld(phone, onChange)
                else -> ({})
            }
        } catch (e: Exception) {
            ({})
        }
        onDispose { stop() }
    }

    // हर 2 second में ताज़ा हालत
    LaunchedEffect(Unit) {
        while (true) {
            phoneAllowed = hasPhonePermission(context)
            status = readStatus(context, displayType, overrideType)
            delay(2000)
        }
    }
    return status
}

private fun hasPhonePermission(context: Context): Boolean =
    context.checkSelfPermission(Manifest.permission.READ_PHONE_STATE) ==
        PackageManager.PERMISSION_GRANTED

// internet वाली SIM
private fun dataPhone(context: Context): TelephonyManager {
    val phone = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
    val id = SubscriptionManager.getDefaultDataSubscriptionId()
    return if (id == SubscriptionManager.INVALID_SUBSCRIPTION_ID) phone
    else phone.createForSubscriptionId(id)
}

@SuppressLint("MissingPermission")
@RequiresApi(31)
private fun listenNew(
    context: Context, phone: TelephonyManager, onChange: (Int, Int) -> Unit
): () -> Unit {
    val callback = object : TelephonyCallback(), TelephonyCallback.DisplayInfoListener {
        override fun onDisplayInfoChanged(info: TelephonyDisplayInfo) {
            onChange(info.networkType, info.overrideNetworkType)
        }
    }
    phone.registerTelephonyCallback(context.mainExecutor, callback)
    return { phone.unregisterTelephonyCallback(callback) }
}

@Suppress("DEPRECATION")
@SuppressLint("MissingPermission")
@RequiresApi(30)
private fun listenOld(phone: TelephonyManager, onChange: (Int, Int) -> Unit): () -> Unit {
    val listener = object : PhoneStateListener() {
        override fun onDisplayInfoChanged(info: TelephonyDisplayInfo) {
            onChange(info.networkType, info.overrideNetworkType)
        }
    }
    phone.listen(listener, PhoneStateListener.LISTEN_DISPLAY_INFO_CHANGED)
    return { phone.listen(listener, PhoneStateListener.LISTEN_NONE) }
}

private fun readStatus(context: Context, displayType: Int, overrideType: Int): NetworkStatus =
    try {
        val manager =
            context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = manager.getNetworkCapabilities(manager.activeNetwork)
        when {
            caps == null ||
                !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ->
                NetworkStatus()

            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> {
                val rssi = if (Build.VERSION.SDK_INT >= 29) caps.signalStrength else Int.MIN_VALUE
                NetworkStatus("Wi-Fi", wifiLevel(rssi), true)
            }

            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> {
                val phone = dataPhone(context)
                val level =
                    if (Build.VERSION.SDK_INT >= 28) phone.signalStrength?.level ?: -1 else -1
                NetworkStatus(mobileName(phone, displayType, overrideType), level)
            }

            else -> NetworkStatus("Online", -1)
        }
    } catch (e: Exception) {
        NetworkStatus("--", -1)
    }

@SuppressLint("MissingPermission")
private fun mobileName(phone: TelephonyManager, displayType: Int, overrideType: Int): String {
    // 3, 4, 5 = 5G वाले निशान
    if (overrideType in 3..5) return "5G"
    val type = if (displayType != 0) displayType else try {
        phone.dataNetworkType
    } catch (e: SecurityException) {
        TelephonyManager.NETWORK_TYPE_UNKNOWN
    }
    return when (type) {
        20 -> "5G"
        TelephonyManager.NETWORK_TYPE_LTE -> "4G"
        TelephonyManager.NETWORK_TYPE_UMTS,
        TelephonyManager.NETWORK_TYPE_HSDPA,
        TelephonyManager.NETWORK_TYPE_HSUPA,
        TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_HSPAP -> "3G"
        TelephonyManager.NETWORK_TYPE_GPRS,
        TelephonyManager.NETWORK_TYPE_EDGE -> "2G"
        else -> "Mobile"
    }
}

private fun wifiLevel(rssi: Int): Int = when {
    rssi == Int.MIN_VALUE -> -1
    rssi >= -55 -> 4
    rssi >= -66 -> 3
    rssi >= -77 -> 2
    rssi >= -88 -> 1
    else -> 0
}
