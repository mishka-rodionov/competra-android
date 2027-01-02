package com.competra.designsystem.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.DSPreviewColumn
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.resources.R

/**
 * Круглый аватар: фото, без него — инициалы ([avatarInitials]), без имени — силуэт. Инициалы лежат под фото,
 * поэтому видны и пока оно загружается, и если загрузить не удалось. Тап по фото открывает его на весь экран.
 *
 * @param photoUrl Ссылка на фото; пусто — фото нет.
 * @param firstName Имя.
 * @param lastName Фамилия.
 * @param size Диаметр.
 * @param cropRect Выбранная область фото.
 */
@Suppress("LongParameterList") // Три поля профиля, размер и обычные необязательные параметры.
@Composable
fun DSAvatar(
    photoUrl: String?,
    firstName: String?,
    lastName: String?,
    size: Dp,
    modifier: Modifier = Modifier,
    cropRect: FractionalRect? = null
) {
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primaryContainer),
        contentAlignment = Alignment.Center
    ) {
        val hasPhoto = !photoUrl.isNullOrBlank()
        AvatarPlaceholder(
            initials = avatarInitials(firstName, lastName),
            avatarSize = size,
            // Под фото подпись не нужна: описание есть у самого фото.
            description = if (hasPhoto) null else stringResource(R.string.cd_profile_photo_missing)
        )
        if (hasPhoto) {
            NetworkImage(
                url = photoUrl,
                cropRect = cropRect,
                contentDescription = stringResource(R.string.cd_profile_photo),
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun AvatarPlaceholder(initials: String, avatarSize: Dp, description: String?) {
    val contentSize = avatarSize * CONTENT_FRACTION
    val color = MaterialTheme.colorScheme.onPrimaryContainer
    Box(
        modifier = Modifier.clearAndSetSemantics { if (description != null) contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        if (initials.isEmpty()) {
            Icon(
                imageVector = ImageVector.vectorResource(R.drawable.ic_person_24px),
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(avatarSize * ICON_FRACTION)
            )
        } else {
            // Размер — от круга, а не от системного шрифта: иначе крупные буквы не поместятся.
            val fontSize = with(LocalDensity.current) { contentSize.toSp() }
            Text(
                text = initials,
                style = TextStyle(fontSize = fontSize, fontWeight = FontWeight.SemiBold),
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

private const val CONTENT_FRACTION = 0.4f
private const val ICON_FRACTION = 0.6f

@DSPreviews
@Composable
private fun DSAvatarPreview() {
    DSPreviewColumn {
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SIZE_HALF.dp)) {
            DSAvatar(photoUrl = null, firstName = "Иван", lastName = "Петров", size = 80.dp)
            DSAvatar(photoUrl = null, firstName = "Мария", lastName = "", size = 80.dp)
            DSAvatar(photoUrl = null, firstName = "", lastName = "", size = 80.dp)
        }
    }
}
