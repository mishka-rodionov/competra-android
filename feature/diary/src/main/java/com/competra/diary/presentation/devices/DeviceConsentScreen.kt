package com.competra.diary.presentation.devices

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.theme.Dimens
import com.competra.diary.data.devices.DeviceConsentAction
import org.koin.androidx.compose.koinViewModel

/** Политика конфиденциальности (веб — хеш-роутинг), раздел «Данные с часов и фитнес-сервисов». */
internal const val PRIVACY_DEVICES_URL = "https://competra.ru/#/privacy"

/**
 * Согласие на получение данных с часов (спека `watch-sync.md`, раздел 8; 152-ФЗ — сведения о состоянии здоровья): что
 * читаем, где храним, кто видит, как отключить и удалить.
 */
@Composable
fun DeviceConsentScreen(viewModel: DeviceConsentViewModel = koinViewModel()) {
    val context = LocalContext.current
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column {
            DSTopBar(title = "Данные с часов")
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(Dimens.SIZE_BASE.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_BASE.dp)
            ) {
                Section(
                    "Что получаем",
                    "Тренировки, записанные часами и приложениями (Garmin Connect, Polar Flow, Samsung Health и другие), через " +
                        "Health Connect: время, вид спорта, длительность, дистанцию, набор высоты, круги, маршрут, пульс во " +
                        "время тренировки, каденс и мощность. Сон, вес, шаги за день и другие данные не читаем."
                )
                Section(
                    "Где храним",
                    "В вашем дневнике на телефоне и на сервере Competra в России — чтобы тренировки были видны на сайте и не " +
                        "терялись при смене телефона."
                )
                Section(
                    "Кто видит",
                    "Только вы. Пульс и маршрут — сведения о состоянии здоровья: в публичные результаты и профиль они не попадают " +
                        "и третьим лицам не передаются."
                )
                Section(
                    "Как отключить и удалить",
                    "«Часы и сервисы» → «Отключить» или «Отозвать согласие»: новые тренировки перестанут приходить. Полученные " +
                        "удаляются кнопкой «Удалить тренировки, полученные с часов» или вместе с аккаунтом. Доступ также можно " +
                        "забрать в настройках Health Connect."
                )
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_DEVICES_URL))) }
                }) { Text("Политика конфиденциальности") }
                Button(
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    onClick = { viewModel.onAction(DeviceConsentAction.AcceptClick) }
                ) { Text("Согласен") }
                OutlinedButton(
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    onClick = { viewModel.onAction(DeviceConsentAction.DeclineClick) }
                ) { Text("Не сейчас") }
            }
        }
    }
}

@Composable
private fun Section(title: String, text: String) {
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}
