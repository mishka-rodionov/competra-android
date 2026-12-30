package com.competra.center.presentation.kind_of_sport

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.components.clickRipple
import com.competra.designsystem.theme.Dimens
import com.competra.center.data.CenterEffects
import com.competra.center.presentation.main.CenterViewModel
import com.competra.domain.models.KindOfSport
import com.competra.resources.R
import com.competra.ui.labels.labelRes
import org.koin.androidx.compose.koinViewModel

/**
 * Экран выбора вида спорта для создания нового события.
 */
@Composable
fun KindOfSportScreen(viewModel: CenterViewModel = koinViewModel()) {
    val kindOfSport = remember { KindOfSport.all }
    val handleEffects = remember { viewModel::handleEffects }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column {
            DSTopBar(title = stringResource(R.string.screen_kind_of_sport))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Dimens.SIZE_BASE.dp)
            ) {
                Spacer(modifier = Modifier.height(Dimens.SIZE_HALF.dp))

                Text(
                    text = "Для создания нового соревнования выберите подходящую дисциплину",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp),
                    contentPadding = PaddingValues(bottom = Dimens.SIZE_BASE.dp)
                ) {
                    items(kindOfSport) { item ->
                        KindOfSportCard(
                            kindOfSport = item,
                            // Мастер создания есть только для ориентирования.
                            isAvailable = item is KindOfSport.Orienteering,
                            onClick = { handleEffects(CenterEffects.OpenOrienteeringCreator) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Карточка выбора вида спорта.
 *
 * @param isAvailable false — соревнования в этом виде спорта пока не создать: карточка приглушена,
 * не нажимается и подписана «Скоро».
 */
@Composable
private fun KindOfSportCard(
    kindOfSport: KindOfSport,
    isAvailable: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isAvailable) Modifier.clickRipple(onClick = onClick) else Modifier),
        shape = RoundedCornerShape(Dimens.SIZE_BASE.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .padding(Dimens.SIZE_BASE.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val contentAlpha = if (isAvailable) 1f else UNAVAILABLE_ALPHA
            KindOfSportIcon(kindOfSport = kindOfSport, modifier = Modifier.alpha(contentAlpha))

            Spacer(modifier = Modifier.width(Dimens.SIZE_BASE.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .alpha(contentAlpha)
            ) {
                Text(
                    text = stringResource(kindOfSport.labelRes()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = getSportDescription(kindOfSport),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isAvailable) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_add_24px),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                Text(
                    text = stringResource(R.string.kind_of_sport_coming_soon),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Иконка вида спорта. */
@Composable
private fun KindOfSportIcon(kindOfSport: KindOfSport, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(48.dp)
            .background(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(
                when (kindOfSport) {
                    is KindOfSport.Orienteering -> R.drawable.ic_sport_orienteering_24px
                    is KindOfSport.CrossCountrySki -> R.drawable.ic_sport_skiing_24px
                    is KindOfSport.TrailRunning -> R.drawable.ic_sport_running_24px
                }
            ),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(24.dp)
        )
    }
}

/** Прозрачность содержимого карточки недоступного вида спорта. */
private const val UNAVAILABLE_ALPHA = 0.5f

/**
 * Возвращает краткое описание для вида спорта.
 */
private fun getSportDescription(kindOfSport: KindOfSport): String = when (kindOfSport) {
    is KindOfSport.Orienteering -> "Бег с картой и компасом"
    is KindOfSport.CrossCountrySki -> "Гонки на лыжах по пересеченной местности"
    is KindOfSport.TrailRunning -> "Бег по природному рельефу"
}

@Preview(showBackground = true)
@Composable
private fun KindOfSportScreenPreview() {
    MaterialTheme {
        KindOfSportScreen()
    }
}

@Preview(name = "Карточка дисциплины", showBackground = true)
@Preview(name = "Крупный шрифт", showBackground = true, fontScale = 1.5f)
@Composable
private fun KindOfSportCardPreview() {
    MaterialTheme {
        Column(verticalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
            KindOfSportCard(kindOfSport = KindOfSport.Orienteering, isAvailable = true, onClick = {})
            KindOfSportCard(kindOfSport = KindOfSport.CrossCountrySki, isAvailable = false, onClick = {})
            KindOfSportCard(kindOfSport = KindOfSport.TrailRunning, isAvailable = false, onClick = {})
        }
    }
}
