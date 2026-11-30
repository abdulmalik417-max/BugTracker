/**
 * Bug Tracker App - Assignment Activity Unit 3
 *
 * File: NetworkMonitor.kt
 * Purpose: Exposes real device connectivity changes as a lifecycle-safe Flow for UI status.
 * Author: Abdulmalik Mohsen
 */
package com.Abdulmalik.bugtracker.sync

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Observes connectivity through the system default network callback. */
class NetworkMonitor(private val context: Context) {
    /** Emits the initial state and every subsequent connectivity change. */
    val isOnline = callbackFlow {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE)
            as ConnectivityManager
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                trySend(true)
            }

            override fun onLost(network: Network) {
                trySend(false)
            }
        }

        trySend(manager.activeNetwork != null)
        manager.registerDefaultNetworkCallback(callback)
        awaitClose { manager.unregisterNetworkCallback(callback) }
    }.distinctUntilChanged()
}
