package com.competra.profile.presentation.about_app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.theme.Dimens
import com.competra.profile.data.LegalLinks
import com.competra.resources.R

private const val SUPPORT_EMAIL = "rodionov.mikhail.a@yandex.ru"

@Composable
fun AboutAppScreen() {
    val uriHandler = LocalUriHandler.current

    Column(modifier = Modifier.fillMaxSize()) {
        DSTopBar(title = stringResource(R.string.screen_about_app))
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Competra — сервис для организации и участия в соревнованиях по спортивному ориентированию.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Политика конфиденциальности",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable { uriHandler.openUri(LegalLinks.PRIVACY_POLICY_URL) }
                    .padding(vertical = Dimens.SIZE_HALFER.dp)
            )
            Text(
                text = "Поддержка: $SUPPORT_EMAIL",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
