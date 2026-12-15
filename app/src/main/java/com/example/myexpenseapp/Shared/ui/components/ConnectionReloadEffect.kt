package com.example.myexpenseapp.ui.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Retry once immediately, and again when connectivity returns. Never spin on persistent server errors. */
@Composable
internal fun ConnectionReloadEffect(states:List<RemoteContentState>) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val latest by rememberUpdatedState(states)
    var retried by remember {mutableStateOf(false)}
    val failed=states.any {it.phase==RemoteContentPhase.ERROR}
    val ready=states.all {it.phase==RemoteContentPhase.READY}
    LaunchedEffect(ready) {if(ready)retried=false}
    LaunchedEffect(failed) {
        if(failed && !retried) {
            retried=true
            delay(700)
            states.filter {it.phase==RemoteContentPhase.ERROR}.forEach {it.retry()}
        }
    }
    DisposableEffect(context) {
        val manager=context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val callback=object:ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network:Network,capabilities:NetworkCapabilities) {
                if(capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED))scope.launch {
                    latest.filter {it.phase==RemoteContentPhase.ERROR}.forEach {it.retry()}
                }
            }
        }
        val registered=runCatching {manager.registerDefaultNetworkCallback(callback)}.isSuccess
        onDispose {if(registered)runCatching {manager.unregisterNetworkCallback(callback)}}
    }
}
