package com.pieceofsheit.watchremote.wear

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.wear.compose.material.Text
import com.pieceofsheit.watchremote.shared.OrbitCue
import com.pieceofsheit.watchremote.shared.OrbitSoundEngine
import com.pieceofsheit.watchremote.shared.OrbitThemeStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val requestedScreen = MutableStateFlow<OrbitScreen?>(null)
    private var bleStarted = false

    // Lint's Fragment check does not apply: this is a ComponentActivity with no fragments.
    @SuppressLint("InvalidFragmentVersionForActivityResult")
    private val blePermissions = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        if (BlePermissions.granted(this) && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            startBle()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WifiTvClient.init(applicationContext)
        WifiPcClient.init(applicationContext)
        val styleStore = OrbitStyleStore(applicationContext)
        setContent {
            var uiStyle by remember { mutableStateOf(styleStore.style) }
            var accent by remember { mutableStateOf(OrbitThemeStore.load(applicationContext)) }
            val pendingControllers by WatchRepository.pendingActions.collectAsState()
            OrbitTheme(style = uiStyle, accent = accent) {
                Box(modifier = Modifier.fillMaxSize()) {
                    OrbitApp(
                        requestedScreen = requestedScreen,
                        onRequestConsumed = { requestedScreen.value = null },
                        style = uiStyle,
                        onStyleChange = { next ->
                            uiStyle = next
                            styleStore.style = next
                        },
                        accent = accent,
                        onAccentChange = { next ->
                            accent = next
                            OrbitThemeStore.save(applicationContext, next)
                            WifiTvClient.sendAccent(next)
                            BleServer.send(PcPacket.command("theme:${next.name}"))
                            WifiPcClient.sendCommand("theme:${next.name}")
                            lifecycleScope.launch(Dispatchers.IO) {
                                WatchRemoteClient.sendRelayToPhone(applicationContext, "/remote/theme", next.name)
                            }
                            OrbitTiles.requestUpdate(applicationContext)
                        },
                    )

                    val tvState by WifiTvClient.state.collectAsState()
                    var dismissedTvId by remember { mutableStateOf<String?>(null) }
                    val discoveredTv = if (!tvState.paired && tvState.pairing is PairingUi.None) {
                        tvState.availableTvs.firstOrNull { it.pairingActive && it.id != dismissedTvId }
                    } else null

                    val req = pendingControllers.firstOrNull()
                    if (req != null) {
                        Dialog(onDismissRequest = {}) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(OrbitColor.Background.copy(alpha = 0.94f))
                                    .padding(horizontal = 18.dp, vertical = 28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                OrbitCard(modifier = Modifier.fillMaxWidth(), accent = orbitAccentColor()) {
                                    Text(
                                        text = "Controller Request",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = orbitAccentColor(),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${req.controllerName ?: req.controllerId} asks for access",
                                        fontSize = 12.sp,
                                        color = OrbitColor.Text,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        OrbitActionChip(
                                            label = "Decline",
                                            accent = OrbitColor.Error,
                                            onClick = {
                                                OrbitSoundEngine.play(applicationContext, OrbitCue.TAP, 0.3f)
                                                WatchActionController.deny(applicationContext, req.id)
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        OrbitActionChip(
                                            label = "Accept",
                                            selected = true,
                                            accent = OrbitColor.Good,
                                            onClick = {
                                                OrbitSoundEngine.play(applicationContext, OrbitCue.CONNECTED, 0.4f)
                                                WatchActionController.approve(
                                                    applicationContext,
                                                    req.controllerId,
                                                    req.controllerName,
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    } else if (discoveredTv != null) {
                        Dialog(onDismissRequest = { dismissedTvId = discoveredTv.id }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(OrbitColor.Background.copy(alpha = 0.94f))
                                    .padding(horizontal = 18.dp, vertical = 28.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                OrbitCard(modifier = Modifier.fillMaxWidth(), accent = orbitAccentColor()) {
                                    Text(
                                        text = "TV Discovered",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = orbitAccentColor(),
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "${discoveredTv.name} is ready to pair",
                                        fontSize = 12.sp,
                                        color = OrbitColor.Text,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        OrbitActionChip(
                                            label = "Dismiss",
                                            onClick = {
                                                OrbitSoundEngine.play(applicationContext, OrbitCue.TAP, 0.3f)
                                                dismissedTvId = discoveredTv.id
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        OrbitActionChip(
                                            label = "Pair",
                                            selected = true,
                                            accent = orbitAccentColor(),
                                            onClick = {
                                                OrbitSoundEngine.play(applicationContext, OrbitCue.CONNECTED, 0.4f)
                                                dismissedTvId = discoveredTv.id
                                                WifiTvClient.startPairing(applicationContext, discoveredTv)
                                                requestedScreen.value = OrbitScreen.Tv
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        handleRoute(intent)
        lifecycleScope.launch(Dispatchers.IO) {
            val store = PhoneStore(this@MainActivity)
            val name = WatchRemoteClient.phoneName(this@MainActivity)
            if (name != null && !store.paired) store.save(name)
            WatchRepository.setPhone(store.paired, store.name)
            OrbitTiles.requestUpdate(this@MainActivity)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleRoute(intent)
    }

    override fun onStart() {
        super.onStart()
        if (BlePermissions.granted(this)) {
            startBle()
        } else {
            blePermissions.launch(BlePermissions.required)
        }
    }

    override fun onStop() {
        // Keep the GATT server alive while the watch screen sleeps. Stopping it
        // here tore down the PC link and forced a re-pair every time the watch
        // dimmed. The server is released in onDestroy, and the PC client keeps
        // retrying while the app process is alive.
        WifiTvClient.stopDiscovery()
        WifiPcClient.stopDiscovery()
        OrbitTiles.requestUpdate(applicationContext)
        super.onStop()
    }

    override fun onDestroy() {
        if (bleStarted) {
            bleStarted = false
            BleServer.stop()
        }
        super.onDestroy()
    }

    private fun startBle() {
        if (bleStarted) return
        bleStarted = true
        BleServer.start(this)
    }

    private fun handleRoute(intent: Intent?) {
        val route = QuickRouteParser.parse(intent?.dataString)
            ?: QuickRouteParser.parse(intent?.getStringExtra("orbit_route"))
        requestedScreen.value = route?.let { OrbitRoutes.screenFor(it) }
    }
}
