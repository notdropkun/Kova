package com.pieceofsheit.watchremote.wear

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.foundation.lazy.items
import androidx.wear.compose.foundation.lazy.rememberScalingLazyListState
import androidx.wear.compose.material.Scaffold
import androidx.wear.compose.material.Text
import androidx.wear.compose.material.TimeText
import com.pieceofsheit.watchremote.shared.DeviceNames
import com.pieceofsheit.watchremote.shared.OrbitAccent
import com.pieceofsheit.watchremote.shared.OrbitSoundEngine
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun OrbitSettingsScreen(
    onBack: () -> Unit,
    tvPaired: Boolean = false,
    tvName: String? = null,
    onPairTv: () -> Unit = {},
    onForgetTv: () -> Unit = {},
    style: OrbitUiStyle = OrbitUiStyle.SPATIAL,
    onStyleChange: (OrbitUiStyle) -> Unit = {},
    accent: OrbitAccent = OrbitAccent.BLUE,
    onAccentChange: (OrbitAccent) -> Unit = {},
    pc: BleState = BleState(),
    phone: DeviceState = DeviceState(),
    tv: TvClientState = TvClientState(),
    fileCount: Int = 0,
    audioCount: Int = 0,
    onOpenFiles: () -> Unit = {},
    onOpenMusic: () -> Unit = {},
    onOpenActions: () -> Unit = {},
) {
    val context = LocalContext.current
    val store = remember(context) { SensitivityStore(context) }
    val quickStore = remember(context) { QuickTileStore(context) }
    val scope = rememberCoroutineScope()
    var level by remember { mutableStateOf(store.level) }
    var quickDevice by remember { mutableStateOf(quickStore.device) }
    var quickCommandId by remember { mutableStateOf(quickStore.command.id) }
    var soundEnabled by remember { mutableStateOf(OrbitSoundEngine.isEnabled(context)) }
    var allowInternet by remember { mutableStateOf(CommandSettings.allowInternet(context)) }
    var confirmForget by remember { mutableStateOf(false) }
    var watchName by remember(context) { mutableStateOf(WatchIdentity.name(context)) }
    var dndAccess by remember { mutableStateOf(WatchMuteController.canChangeDnd(context)) }
    var renameOpen by remember { mutableStateOf(false) }
    var nameSaved by remember { mutableStateOf(false) }
    val pendingActions by WatchRepository.pendingActions.collectAsState()
    val grants by WatchRepository.grants.collectAsState()
    val battery = remember(context) { WatchBatteryReader.read(context) }
    val version = remember(context) {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "1.0"
    }

    fun choose(value: Int) {
        level = value
        store.level = value
        BleServer.sendHeartbeatNow()
    }

    fun forgetAll() {
        if (!confirmForget) {
            confirmForget = true
            scope.launch {
                delay(3_000)
                confirmForget = false
            }
            return
        }
        BleServer.forgetPc()
        WifiPcClient.forgetPc()
        PhoneStore(context).clear()
        WatchActionController.clearAll(context)
        WatchRepository.setPhone(false, null)
        WifiTvClient.forgetTv()
        OrbitTiles.requestUpdate(context)
        onBack()
    }

    Scaffold(timeText = { TimeText() }) {
        ScalingLazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = rememberScalingLazyListState(),
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 36.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                OrbitHeaderBar(
                    title = "Settings",
                    accent = orbitAccentColor(),
                    onBack = onBack,
                )
            }

            item { SectionLabel("Live links") }
            item {
                OrbitCard(modifier = Modifier.fillMaxWidth()) {
                    LinkStatusRow(label = "PC", link = pc.link, name = pc.pcName ?: "Not paired")
                    LinkStatusRow(label = "Phone", link = phone.link, name = phone.name ?: "Not paired")
                    LinkStatusRow(label = "TV", link = tv.link, name = tv.tvName ?: "Not paired")
                }
            }

            item { SectionLabel("Device") }
            item {
                OrbitCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (nameSaved) "Watch name saved" else "Watch name",
                        fontSize = 11.sp,
                        color = if (nameSaved) OrbitColor.Good else OrbitColor.Muted,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = watchName,
                        fontSize = 13.sp,
                        color = OrbitColor.Text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(6.dp))
                    OrbitActionChip(
                        label = "Rename watch",
                        glyph = OrbitGlyph.Keyboard,
                        onClick = {
                            nameSaved = false
                            renameOpen = true
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            item { SectionLabel("Phone commands") }
            item {
                OrbitCard(modifier = Modifier.fillMaxWidth(), accent = orbitAccentColor()) {
                    Text(
                        text = if (allowInternet) "Internet commands on" else "Local only",
                        fontSize = 12.sp,
                        color = OrbitColor.Text,
                    )
                    Text(
                        text = if (allowInternet) {
                            "Works when the phone is away over the Wear OS relay."
                        } else {
                            "Only nearby Bluetooth / Wi-Fi commands are sent."
                        },
                        fontSize = 10.sp,
                        color = OrbitColor.Muted,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OrbitActionChip(
                            label = "Internet on",
                            selected = allowInternet,
                            accent = orbitAccentColor(),
                            onClick = {
                                allowInternet = true
                                CommandSettings.setAllowInternet(context, true)
                            },
                            modifier = Modifier.weight(1f),
                        )
                        OrbitActionChip(
                            label = "Local only",
                            selected = !allowInternet,
                            accent = OrbitColor.Warn,
                            onClick = {
                                allowInternet = false
                                CommandSettings.setAllowInternet(context, false)
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item { SectionLabel("Controller access") }
            item {
                OrbitCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = when {
                            pendingActions.isNotEmpty() ->
                                "${pendingActions.size} approval request${if (pendingActions.size == 1) "" else "s"}"
                            grants.isNotEmpty() ->
                                "${grants.size} approved controller${if (grants.size == 1) "" else "s"}"
                            else -> "No controllers approved"
                        },
                        fontSize = 12.sp,
                        color = if (pendingActions.isNotEmpty()) OrbitColor.Warn else OrbitColor.Text,
                    )
                    Text(
                        text = "Phone or PC can only use the safe watch actions you approve here.",
                        fontSize = 10.sp,
                        color = OrbitColor.Muted,
                    )
                    Spacer(Modifier.height(6.dp))
                    OrbitActionChip(
                        label = if (pendingActions.isNotEmpty()) "Review approvals" else "Actions & approvals",
                        glyph = OrbitGlyph.Record,
                        accent = orbitAccentColor(),
                        onClick = onOpenActions,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (!dndAccess) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Full mute needs Do Not Disturb access.",
                            fontSize = 10.sp,
                            color = OrbitColor.Muted,
                        )
                        OrbitActionChip(
                            label = "Allow full mute (DND + silent)",
                            glyph = OrbitGlyph.Mute,
                            accent = OrbitColor.Warn,
                            onClick = {
                                WatchMuteController.openDndAccessSettings(context)
                                dndAccess = WatchMuteController.canChangeDnd(context)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            item { SectionLabel("Theme (syncs to Phone & PC)") }
            item {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OrbitActionChip(
                            label = "Indigo",
                            selected = accent == OrbitAccent.BLUE,
                            accent = Color(OrbitAccent.BLUE.primaryArgb),
                            onClick = { onAccentChange(OrbitAccent.BLUE) },
                            modifier = Modifier.weight(1f),
                        )
                        OrbitActionChip(
                            label = "Cobalt",
                            selected = accent == OrbitAccent.AMBER,
                            accent = Color(OrbitAccent.AMBER.primaryArgb),
                            onClick = { onAccentChange(OrbitAccent.AMBER) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        OrbitActionChip(
                            label = "Emerald",
                            selected = accent == OrbitAccent.TEAL,
                            accent = Color(OrbitAccent.TEAL.primaryArgb),
                            onClick = { onAccentChange(OrbitAccent.TEAL) },
                            modifier = Modifier.weight(1f),
                        )
                        OrbitActionChip(
                            label = "Rose",
                            selected = accent == OrbitAccent.PINK,
                            accent = Color(OrbitAccent.PINK.primaryArgb),
                            onClick = { onAccentChange(OrbitAccent.PINK) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            item {
                OrbitCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Watch battery",
                        fontSize = 11.sp,
                        color = OrbitColor.Muted,
                    )
                    Text(
                        text = when {
                            battery == null -> "Unknown"
                            battery.charging -> "${battery.percent}% · charging"
                            else -> "${battery.percent}%"
                        },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        color = OrbitColor.Text,
                    )
                    if (battery != null) {
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(OrbitColor.SurfaceVariant),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(battery.percent.coerceIn(0, 100) / 100f)
                                    .fillMaxHeight()
                                    .background(batteryTint(battery.percent)),
                            )
                        }
                    }
                }
            }

            item {
                OrbitCard(modifier = Modifier.fillMaxWidth(), accent = orbitAccentColor()) {
                    Text(
                        text = "Kova",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = OrbitColor.Text,
                    )
                    Text(
                        text = "by notdropkun · v$version",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp,
                        color = OrbitColor.Muted,
                    )
                }
            }

            item {
                OrbitActionChip(
                    label = if (confirmForget) "Tap again to forget" else "Forget all",
                    glyph = OrbitGlyph.Trash,
                    danger = true,
                    onClick = { forgetAll() },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (renameOpen) {
        WatchNameDialog(
            current = watchName,
            onDismiss = { renameOpen = false },
            onSave = { input ->
                if (WatchIdentity.rename(context, input)) {
                    watchName = WatchIdentity.name(context)
                    nameSaved = true
                    renameOpen = false
                    BleServer.sendHeartbeatNow()
                    scope.launch { WatchEcosystemPublisher.publish(context) }
                }
            },
        )
    }
}

@Composable
private fun WatchNameDialog(
    current: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember(current) { mutableStateOf(current) }
    var error by remember { mutableStateOf<String?>(null) }
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(OrbitColor.Surface)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Watch name",
                color = OrbitColor.Text,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
            )
            BasicTextField(
                value = draft,
                onValueChange = {
                    if (it.length <= 60) {
                        draft = it
                        error = null
                    }
                },
                singleLine = true,
                textStyle = TextStyle(color = OrbitColor.Text, fontSize = 14.sp),
                cursorBrush = SolidColor(OrbitColor.Windows),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(OrbitColor.CardMuted, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 9.dp),
            )
            Text(
                text = error ?: "Up to 24 characters. Shown on PC, TV and phone.",
                color = if (error != null) OrbitColor.Error else OrbitColor.Muted,
                fontSize = 9.sp,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OrbitActionChip(
                    label = "Cancel",
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                )
                OrbitActionChip(
                    label = "Save",
                    onClick = {
                        if (DeviceNames.normalize(draft) == null) {
                            error = "Enter a name"
                        } else {
                            onSave(draft)
                        }
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun LinkStatusRow(label: String, link: LinkState, name: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = "$label ${link.statusLabel()}, $name"
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StatusDot(link = link, diameter = 6.dp)
        Text(
            text = label,
            color = OrbitColor.Text,
            fontSize = 11.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(34.dp),
        )
        Text(
            text = name,
            color = OrbitColor.Muted,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = when (link) {
                LinkState.Connected -> "OK"
                LinkState.Connecting -> ".."
                LinkState.Disconnected -> "OFF"
                LinkState.NotPaired -> "NEW"
            },
            color = link.statusColor(),
            fontSize = 9.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun batteryTint(percent: Int): Color = when {
    percent <= 20 -> OrbitColor.Error
    percent <= 40 -> OrbitColor.Warn
    else -> OrbitColor.Good
}
