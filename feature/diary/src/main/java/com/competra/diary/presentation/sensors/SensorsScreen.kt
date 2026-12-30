package com.competra.diary.presentation.sensors

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleStartEffect
import com.competra.core.sensors.BluetoothPermissions
import com.competra.designsystem.theme.Dimens
import com.competra.designsystem.theme.accentNumber
import com.competra.diary.data.sensors.SensorsAction
import com.competra.diary.data.sensors.SensorsState
import com.competra.diary.presentation.common.DeleteConfirmationDialog
import com.competra.diary.presentation.common.sensorStateText
import com.competra.domain.models.sensors.DiscoveredSensor
import com.competra.domain.models.sensors.PairedSensor
import com.competra.domain.models.sensors.SensorState
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel

/**
 * «Мой пульсометр»: сохранённый датчик (имя, производитель, батарея, живой пульс, «Удалить»), поиск
 * по Heart Rate Service, тестовое подключение с живым пульсом и сохранение. Один пульсометр на
 * пользователя.
 */
@Composable
fun SensorsScreen(viewModel: SensorsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    val permissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        viewModel.onAction(if (result.values.all { it }) SensorsAction.SearchClick else SensorsAction.PermissionDenied)
    }
    val enableBluetoothLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        viewModel.onAction(SensorsAction.BluetoothEnabled)
    }

    LifecycleStartEffect(Unit) {
        viewModel.onAction(SensorsAction.ScreenStarted)
        onStopOrDispose { viewModel.onAction(SensorsAction.ScreenStopped) }
    }

    val onSearch = {
        if (BluetoothPermissions.canScan(context)) {
            viewModel.onAction(SensorsAction.SearchClick)
        } else {
            permissionLauncher.launch(BluetoothPermissions.required())
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(Dimens.SIZE_BASE.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_BASE.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { viewModel.onAction(SensorsAction.BackClick) }) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                        contentDescription = null
                    )
                }
                Text(
                    text = "Мой пульсометр",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = "Подходит любой пульсометр с Bluetooth Smart: Polar H10, Garmin HRM, Wahoo TICKR, Coospo, Magene, " +
                    "а также часы в режиме трансляции пульса. При старте тренировки приложение подключится к нему само.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            state.savedSensor?.let { SavedSensorCard(
                it,
                state,
                onRemove = { viewModel.onAction(SensorsAction.RemoveClick) }
            ) }

            Button(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
                enabled = !state.isSearching,
                onClick = onSearch
            ) {
                if (state.isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
                    Text("Поиск…")
                } else {
                    Text(if (state.savedSensor != null) "Заменить пульсометр" else "Найти пульсометр")
                }
            }

            state.error?.let { error ->
                Text(text = error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                if (state.isBluetoothOff) {
                    OutlinedButton(
                        onClick = { enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)) }
                    ) {
                        Text("Включить Bluetooth")
                    }
                }
            }

            state.testingSensor?.let { TestConnectionCard(state, onAction = viewModel::onAction) }

            if (state.testingSensor == null) {
                state.discovered.forEach { sensor ->
                    DiscoveredSensorRow(sensor, onClick = { viewModel.onAction(SensorsAction.SensorClick(sensor)) })
                }
                if (state.searchFinished && state.discovered.isEmpty()) {
                    Text(
                        text = "Пульсометр не найден. Наденьте ремень и смочите электроды — без контакта с кожей " +
                            "многие ремни не включаются. Часы переведите в режим трансляции пульса.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }

    if (state.isConsentDialogVisible) {
        AlertDialog(
            onDismissRequest = { viewModel.onAction(SensorsAction.ConsentDismiss) },
            title = { Text("Данные пульса") },
            text = {
                Text(
                    "Данные пульса сохраняются в вашей тренировке и синхронизируются с аккаунтом. Их видите только вы. " +
                        "Подробнее — в политике конфиденциальности."
                )
            },
            confirmButton = { TextButton(
                onClick = { viewModel.onAction(SensorsAction.ConsentAcceptClick) }
            ) { Text("Согласен") } },
            dismissButton = { TextButton(
                onClick = { viewModel.onAction(SensorsAction.ConsentDismiss) }
            ) { Text("Отмена") } }
        )
    }

    if (state.isRemoveDialogVisible) {
        DeleteConfirmationDialog(
            title = "Удалить пульсометр?",
            onDismiss = { viewModel.onAction(SensorsAction.DismissRemoveDialog) },
            onConfirm = { viewModel.onAction(SensorsAction.ConfirmRemoveClick) }
        )
    }
}

@Composable
private fun SavedSensorCard(sensor: PairedSensor, state: SensorsState, onRemove: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(Dimens.SIZE_BASE.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_favorite_24px),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.width(Dimens.SIZE_BASE.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = sensor.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    val battery = state.liveBattery ?: sensor.batteryPercent
                    val details = listOfNotNull(sensor.manufacturer, battery?.let { "батарея $it %" })
                    if (details.isNotEmpty()) {
                        Text(
                            text = details.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                TextButton(onClick = onRemove) { Text("Удалить", color = MaterialTheme.colorScheme.error) }
            }
            LiveHeartRate(state)
        }
    }
}

/** Живой пульс сохранённого пульсометра или состояние связи; во время поиска и теста — ничего. */
@Composable
private fun LiveHeartRate(state: SensorsState) {
    val liveState = state.liveState ?: return
    val bpm = state.liveBpm
    if (liveState is SensorState.Connected && bpm != null) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "$bpm",
                style = LocalTextStyle.current.accentNumber(40.sp),
                color = MaterialTheme.colorScheme.error
            )
            Text(
                text = " уд/мин",
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
    } else {
        Text(text = sensorStateText(liveState, bpm = null), style = MaterialTheme.typography.bodyMedium)
    }
    if (state.isLiveFromWorkout) {
        Text(
            text = "Идёт тренировка — пульс с её подключения",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DiscoveredSensorRow(sensor: DiscoveredSensor, onClick: () -> Unit) {
    Card(
        modifier = Modifier
        .fillMaxWidth()
        .clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(Dimens.SIZE_BASE.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(imageVector = ImageVector.vectorResource(R.drawable.ic_bluetooth_24px), contentDescription = null)
            Spacer(modifier = Modifier.width(Dimens.SIZE_BASE.dp))
            Text(text = sensor.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(
                text = signalText(sensor.rssi),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun TestConnectionCard(state: SensorsState, onAction: (SensorsAction) -> Unit) {
    val sensor = state.testingSensor ?: return
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(Dimens.SIZE_BASE.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
        ) {
            Text(text = sensor.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (state.isTestFailed) {
                Text(
                    text = "Не удалось подключиться. Если пульсометр уже подключён к часам и приложению производителя " +
                        "(например, Polar Flow), отключите одно из них: у ремня ограничено число каналов.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            } else {
                val testState = state.testState
                if (testState is SensorState.Connected && state.testBpm != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = ImageVector.vectorResource(R.drawable.ic_favorite_24px),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(Dimens.SIZE_HALF.dp))
                        Text(text = "${state.testBpm}", style = LocalTextStyle.current.accentNumber(40.sp))
                        Text(text = " уд/мин", style = MaterialTheme.typography.bodyLarge)
                    }
                    Text(
                        text = "Первые минуты сухие электроды могут завышать пульс — смочите их перед тренировкой.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = testState?.let { sensorStateText(it, bpm = null) } ?: "Подключение…",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                listOfNotNull(
                    state.testManufacturer,
                    state.testBattery?.let { "батарея $it %" }
                ).takeIf { it.isNotEmpty() }?.let {
                    Text(
                        text = it.joinToString(" • "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
                Button(
                    modifier = Modifier.weight(1f),
                    enabled = state.canSave,
                    colors = ButtonDefaults.buttonColors(),
                    onClick = { onAction(SensorsAction.SaveClick) }
                ) { Text("Сохранить") }
                OutlinedButton(
                    modifier = Modifier.weight(1f),
                    onClick = { onAction(SensorsAction.CancelTestClick) }
                ) { Text("Отмена") }
            }
        }
    }
}

private fun signalText(rssi: Int): String = when {
    rssi >= -60 -> "сильный сигнал"
    rssi >= -80 -> "средний сигнал"
    else -> "слабый сигнал"
}
