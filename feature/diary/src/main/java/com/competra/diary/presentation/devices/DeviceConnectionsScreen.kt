package com.competra.diary.presentation.devices

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.devices.DeviceConnectionsAction
import com.competra.diary.data.devices.DeviceConnectionsState
import com.competra.diary.data.devices.DeviceDialog
import com.competra.diary.data.devices.PermissionRequest
import com.competra.domain.models.diary.DeviceSyncError
import com.competra.domain.models.diary.HealthConnectAccess
import com.competra.domain.models.diary.HealthConnectAvailability
import com.competra.healthconnect.HealthConnectPermissions
import com.competra.healthconnect.HealthConnectSourceImpl
import com.competra.resources.R
import org.koin.androidx.compose.koinViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * «Часы и сервисы» (спека `watch-sync.md`, раздел 4): Health Connect (подключение, состояние, синхронизация,
 * разрешения, история, отключение), облака производителей — «Скоро», согласие и удаление полученных с часов тренировок.
 */
@Composable
fun DeviceConnectionsScreen(viewModel: DeviceConnectionsViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val lastRequest = remember { mutableStateOf(PermissionRequest.CONNECT) }
    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) {
        viewModel.onAction(DeviceConnectionsAction.PermissionsResult(lastRequest.value))
    }

    LaunchedEffect(state.permissionRequest) {
        val request = state.permissionRequest ?: return@LaunchedEffect
        lastRequest.value = request
        permissionLauncher.launch(
            when (request) {
                PermissionRequest.CONNECT -> HealthConnectPermissions.CONNECT +
                    if (state.isBackgroundSupported) setOf(HealthConnectPermissions.BACKGROUND) else emptySet()
                PermissionRequest.ROUTES -> setOf(HealthConnectPermissions.ROUTES)
                PermissionRequest.BACKGROUND -> setOf(HealthConnectPermissions.BACKGROUND)
                PermissionRequest.HISTORY -> setOf(HealthConnectPermissions.HISTORY)
            }
        )
    }

    LaunchedEffect(state.openSettings) {
        if (!state.openSettings) return@LaunchedEffect
        openHealthConnectPermissions(context)
        viewModel.onAction(DeviceConnectionsAction.SettingsOpened)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.onAction(DeviceConnectionsAction.Resumed)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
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
                IconButton(onClick = { viewModel.onAction(DeviceConnectionsAction.BackClick) }) {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
                        contentDescription = null
                    )
                }
                Text(
                    text = "Часы и сервисы",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Text(
                text = "Подключите часы один раз — тренировки будут сами появляться в дневнике, без файлов и «Поделиться».",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            when {
                state.isFlavorWithoutHealthConnect -> SoonCard(
                    title = "Huawei Health",
                    text = "Скоро. Пока — «Импорт из файла» в «Дневнике»"
                )
                state.availability == HealthConnectAvailability.NEEDS_INSTALL -> InstallCard(onInstall = {
                    val uri = Uri.parse(
                        "market://details?id=${HealthConnectSourceImpl.PROVIDER_PACKAGE}&url=healthconnect%3A%2F%2Fonboarding"
                    )
                    runCatching { context.startActivity(
                        Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ) }
                })
                state.availability == HealthConnectAvailability.AVAILABLE -> HealthConnectCard(
                    state,
                    viewModel::onAction
                )
                else -> Unit
            }

            SoonCard(
                title = "Polar Flow",
                text = "Тренировки с часов Polar напрямую — видны и на сайте. Скоро; пока — через Health Connect"
            )
            SoonCard(
                title = "Suunto · Garmin · Coros",
                text = "Скоро. Пока — через Health Connect или «Импорт из файла»"
            )

            state.message?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }

            if (state.consentAt != null) ConsentBlock(state, viewModel::onAction)
        }
    }

    state.dialog?.let { dialog ->
        val (title, text, confirm) = when (dialog) {
            DeviceDialog.DISCONNECT -> Triple(
                "Отключить Health Connect?",
                "Новые тренировки с часов перестанут приходить. Полученные останутся в дневнике.",
                "Отключить"
            )
            DeviceDialog.REVOKE_CONSENT -> Triple(
                "Отозвать согласие?",
                "Все подключения часов и сервисов отключатся. Полученные тренировки останутся — удалить их можно отдельной кнопкой.",
                "Отозвать"
            )
            DeviceDialog.DELETE_WORKOUTS -> Triple(
                "Удалить тренировки с часов?",
                "Будет удалено тренировок: ${state.deviceWorkoutsCount} — на телефоне и на сайте. Из Health Connect они снова не придут.",
                "Удалить"
            )
        }
        AlertDialog(
            onDismissRequest = { viewModel.onAction(DeviceConnectionsAction.ShowDialog(null)) },
            title = { Text(title) },
            text = { Text(text) },
            confirmButton = { TextButton(
                onClick = { viewModel.onAction(DeviceConnectionsAction.ConfirmDialog) }
            ) { Text(confirm) } },
            dismissButton = { TextButton(
                onClick = { viewModel.onAction(DeviceConnectionsAction.ShowDialog(null)) }
            ) { Text("Отмена") } }
        )
    }
}

@Composable
private fun HealthConnectCard(state: DeviceConnectionsState, onAction: (DeviceConnectionsAction) -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(Dimens.SIZE_BASE.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Health Connect",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                AssistChip(onClick = {}, label = { Text(if (state.isConnected) "Подключено" else "Не подключено") })
            }
            Text("Garmin, Polar, Samsung и другие через телефон", style = MaterialTheme.typography.bodyMedium)

            if (!state.isConnected) {
                Button(onClick = { onAction(DeviceConnectionsAction.ConnectClick) }, enabled = !state.isSyncing) {
                    if (state.isSyncing) Progress() else Text("Подключить")
                }
                Text(
                    "В приложении часов (Garmin Connect, Polar Flow, Samsung Health) включите передачу тренировок в Health Connect.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                return@Column
            }

            Text(
                listOfNotNull(
                    state.lastSyncAt?.let { "Последняя синхронизация ${syncTime(it)}" } ?: "Ещё не синхронизировалось",
                    "за неделю ${state.weekWorkoutsCount} ${workoutsWord(state.weekWorkoutsCount)}"
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium
            )
            if (state.skippedCount > 0) {
                Text(
                    "Пропущено ${state.skippedCount}: записи без длительности",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            when {
                state.lastError == DeviceSyncError.NO_PERMISSION || HealthConnectAccess.EXERCISE !in state.access ->
                    ErrorLine(
                        "Нет разрешения на тренировки",
                        "Разрешить"
                    ) { onAction(DeviceConnectionsAction.PermissionsClick) }
                HealthConnectAccess.HEART_RATE !in state.access ->
                    ErrorLine(
                        "Нет разрешения на пульс",
                        "Разрешить"
                    ) { onAction(DeviceConnectionsAction.PermissionsClick) }
                state.lastError != null -> Text(
                    "Последняя синхронизация не удалась — попробуйте ещё раз",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            if (HealthConnectAccess.EXERCISE in state.access && HealthConnectAccess.ROUTES !in state.access) {
                ErrorLine(
                    "Маршрут — по согласию на каждую тренировку. Разрешите все сразу",
                    "Разрешить",
                    isError = false
                ) {
                    onAction(DeviceConnectionsAction.RoutesClick)
                }
            }
            if (state.isBackgroundSupported && HealthConnectAccess.BACKGROUND !in state.access) {
                ErrorLine(
                    "Фоновая синхронизация выключена — тренировки придут при открытии «Дневника»",
                    "Разрешить",
                    isError = false
                ) {
                    onAction(DeviceConnectionsAction.BackgroundClick)
                }
            }

            Button(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onAction(DeviceConnectionsAction.SyncNowClick) },
                enabled = !state.isSyncing && !state.isLoadingHistory
            ) {
                if (state.isSyncing) Progress() else Text("Синхронизировать сейчас")
            }
            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onAction(DeviceConnectionsAction.ManagePermissionsClick) }
            ) {
                Text("Разрешения в Health Connect")
            }
            if (state.isHistorySupported && state.historyLoadedAt == null) {
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onAction(DeviceConnectionsAction.LoadHistoryClick) },
                    enabled = !state.isSyncing && !state.isLoadingHistory
                ) {
                    if (state.isLoadingHistory) {
                        Progress()
                        Spacer(Modifier.width(Dimens.SIZE_HALF.dp))
                        Text("Загрузка истории…")
                    } else {
                        Text("Загрузить историю за год")
                    }
                }
            }
            TextButton(onClick = { onAction(DeviceConnectionsAction.ShowDialog(DeviceDialog.DISCONNECT)) }) {
                Text("Отключить", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun ConsentBlock(state: DeviceConnectionsState, onAction: (DeviceConnectionsAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
        Text("Данные с часов", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(
            "Согласие на получение тренировок, пульса и маршрутов дано ${syncTime(
                state.consentAt ?: 0L
            )}. Их видите только вы.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(
            onClick = { onAction(DeviceConnectionsAction.ShowDialog(DeviceDialog.REVOKE_CONSENT)) }
        ) { Text("Отозвать согласие") }
        if (state.deviceWorkoutsCount > 0) {
            TextButton(onClick = { onAction(DeviceConnectionsAction.ShowDialog(DeviceDialog.DELETE_WORKOUTS)) }) {
                Text(
                    "Удалить тренировки, полученные с часов (${state.deviceWorkoutsCount})",
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun ErrorLine(text: String, action: String, isError: Boolean = true, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onClick) { Text(action) }
    }
}

@Composable
private fun InstallCard(onInstall: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier.padding(Dimens.SIZE_BASE.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)
        ) {
            Text("Health Connect", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "Garmin, Polar, Samsung и другие через телефон. Установите или обновите Health Connect из Google Play."
            )
            Button(onClick = onInstall) { Text("Установить Health Connect") }
        }
    }
}

@Composable
private fun SoonCard(title: String, text: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(Dimens.SIZE_BASE.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Text(
                    "Скоро",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Progress() = CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)

private val TIME = DateTimeFormatter.ofPattern("HH:mm", Locale.forLanguageTag("ru"))
private val DATE_TIME = DateTimeFormatter.ofPattern("d MMM, HH:mm", Locale.forLanguageTag("ru"))

/** «12:40» сегодня, иначе «28 нояб., 12:40». */
internal fun syncTime(epochMs: Long): String {
    val zone = ZoneId.systemDefault()
    val time = Instant.ofEpochMilli(epochMs).atZone(zone)
    return if (time.toLocalDate() == LocalDate.now(zone)) time.format(TIME) else time.format(DATE_TIME)
}

/** «тренировка / тренировки / тренировок». */
internal fun workoutsWord(count: Int): String {
    val mod100 = count % 100
    val mod10 = count % 10
    return when {
        mod100 in 11..14 -> "тренировок"
        mod10 == 1 -> "тренировка"
        mod10 in 2..4 -> "тренировки"
        else -> "тренировок"
    }
}

/**
 * Разрешения Competra в Health Connect: на Android 14+ — экран приложения (`MANAGE_HEALTH_PERMISSIONS`), раньше —
 * настройки Health Connect. Нужен, когда системный запрос не показывается: после отказа или для «дополнительных»
 * разрешений (маршруты, фон, история), которые Health Connect в общем запросе может не показать.
 */
internal fun openHealthConnectPermissions(context: android.content.Context) {
    val intents = buildList {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            add(Intent(MANAGE_HEALTH_PERMISSIONS).putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName))
        }
        add(Intent(androidx.health.connect.client.HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS))
    }
    intents.firstOrNull { intent ->
        runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }
}

/** `HealthConnectManager.ACTION_MANAGE_HEALTH_PERMISSIONS` (API 34). */
private const val MANAGE_HEALTH_PERMISSIONS = "android.health.connect.action.MANAGE_HEALTH_PERMISSIONS"
