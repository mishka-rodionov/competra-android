package com.competra.app.presentation.healthconnect

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.competra.app.ui.theme.CompetraTheme

/**
 * Зачем Competra данные Health Connect (спека `watch-sync.md`, раздел 5.2). Открывается из экрана разрешений Health
 * Connect: `androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE` (Android 13 и ниже) и алиас `ViewPermissionUsageActivity`
 * (`VIEW_PERMISSION_USAGE`, Android 14+). Текст — тот же, что в политике конфиденциальности (competra.ru/privacy).
 */
class HealthPermissionsRationaleActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompetraTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Column(
                        modifier = Modifier
                            .safeDrawingPadding()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            "Competra и Health Connect",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Competra читает из Health Connect только тренировки, которые записали ваши часы и их приложения " +
                                "(Garmin Connect, Polar Flow, Samsung Health и другие), чтобы они сами появлялись в «Дневнике " +
                                "тренировок»: время, вид спорта, длительность, дистанцию, набор высоты, круги, маршрут, пульс во " +
                                "время тренировки, каденс и мощность."
                        )
                        Text(
                            "Тренировки хранятся в вашем дневнике на телефоне и на сервере Competra в России и видны только вам. " +
                                "Данные не передаются третьим лицам и не используются для рекламы. Competra ничего не записывает " +
                                "в Health Connect."
                        )
                        Text(
                            "Отключить получение можно в «Дневник» → «Часы и сервисы» или здесь, в Health Connect. Полученные " +
                                "тренировки удаляются кнопкой «Удалить тренировки, полученные с часов» или вместе с аккаунтом."
                        )
                        Button(modifier = Modifier.fillMaxWidth(), onClick = {
                            runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PRIVACY_URL))) }
                        }) { Text("Политика конфиденциальности") }
                        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = { finish() }) { Text("Закрыть") }
                    }
                }
            }
        }
    }

    private companion object {
        const val PRIVACY_URL = "https://competra.ru/#/privacy"
    }
}
