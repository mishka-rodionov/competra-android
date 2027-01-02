package com.competra.profile.presentation.main_profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.competra.designsystem.components.DSAvatar
import com.competra.designsystem.components.DSButton
import com.competra.designsystem.components.DSButtonStyle
import com.competra.designsystem.components.DSCard
import com.competra.designsystem.components.DSConfirmSheet
import com.competra.designsystem.components.DSNavigationRow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.competra.designsystem.components.DSRoundIconButton
import com.competra.designsystem.components.DSRowDivider
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.competra.designsystem.theme.DSPreviewTheme
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.domain.models.Gender
import com.competra.domain.models.user.User
import com.competra.profile.data.ProfileAction
import com.competra.profile.data.ProfileState
import com.competra.resources.R
import com.competra.ui.components.toFractionalRect
import com.competra.utils.DateTimeFormat
import org.koin.androidx.compose.koinViewModel

/**
 * Экран профиля пользователя.
 * Обеспечивает отображение данных профиля или предложение авторизации.
 */
@Composable
fun ProfileScreen(viewModel: ProfileViewModel = koinViewModel()) {

    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.getCurrentUser()
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        if (state.user == null) {
            UnauthorizedUser(viewModel::onAction)
        } else {
            AuthorizedUser(state, viewModel::onAction)
        }
    }
}

/**
 * Отображение для неавторизованного пользователя.
 * Привлекательный экран с предложением войти в систему.
 */
@Composable
fun UnauthorizedUser(userAction: (ProfileAction) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.SIZE_BASE.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_account_circle_24px),
            contentDescription = null,
            modifier = Modifier.size(120.dp),
            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
        )
        
        Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))
        
        Text(
            text = "Добро пожаловать!",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )
        
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
        
        Text(
            text = "Войдите или зарегистрируйтесь, чтобы сохранять свои достижения и участвовать в событиях.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Dimens.SIZE_BASE.dp)
        )
        
        Spacer(modifier = Modifier.height(Dimens.SIZE_TRIPLE.dp))
        
        DSButton(
            text = "Войти",
            modifier = Modifier.fillMaxWidth(),
            onClick = { userAction.invoke(ProfileAction.ToAuth) }
        )

        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

        DSButton(
            text = "Создать аккаунт",
            modifier = Modifier.fillMaxWidth(),
            style = DSButtonStyle.SECONDARY,
            onClick = { userAction.invoke(ProfileAction.ToRegister) }
        )
    }
}

/**
 * Отображение данных авторизованного пользователя.
 * Группирует информацию в карточки и разделы для лучшего UX.
 */
@Composable
fun AuthorizedUser(state: ProfileState, onAction: (ProfileAction) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.SIZE_BASE.dp)
    ) {
        ProfileHeaderCard(user = state.user, onEdit = { onAction(ProfileAction.ToProfileEditor) })
        Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))
        ActivitySection(state, onAction)
        Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))
        SettingsSection(onAction)
        Spacer(modifier = Modifier.height(Dimens.SIZE_DOUBLE.dp))
        AccountActions(isDeleteConfirmShown = state.showDeleteAccountConfirm, onAction = onAction)
    }
}

/** Аватар с кнопкой редактирования, имя и дата рождения. */
@Composable
private fun ProfileHeaderCard(user: User?, onEdit: () -> Unit) {
    DSCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Аватар с кнопкой редактирования
            Box {
                DSAvatar(
                    photoUrl = user?.avatarUrl,
                    firstName = user?.firstName,
                    lastName = user?.lastName,
                    size = 80.dp,
                    cropRect = user?.avatarCropRect?.toFractionalRect()
                )
                
                // Место под нажатие больше кружка: сдвиг оставляет сам кружок на краю фото.
                DSRoundIconButton(
                    icon = ImageVector.vectorResource(R.drawable.edit),
                    contentDescription = stringResource(R.string.cd_edit_profile),
                    onClick = onEdit,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = Dimens.SIZE_HALFER.dp, y = Dimens.SIZE_HALFER.dp),
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    containerSize = Dimens.SIZE_BASE_HALF.dp
                )
            }

            Spacer(modifier = Modifier.width(Dimens.SIZE_BASE.dp))

            Column {
                Text(
                    text = "${user?.firstName} ${user?.lastName}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = DateTimeFormat.transformLongToDisplayDate(user?.birthDate),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Раздел «Активность»: старты и результаты пользователя. */
@Composable
private fun ActivitySection(state: ProfileState, onAction: (ProfileAction) -> Unit) {
    Text(
        text = "Активность",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
    )
    
    DSCard(contentPadding = PaddingValues()) {
        Column {
            DSNavigationRow(
                text = "Предстоящие старты",
                icon = ImageVector.vectorResource(R.drawable.ic_date_range_24px),
                onClick = { onAction(ProfileAction.ToUserRegistrations) }
            )
            DSRowDivider()
            // Пункт вернётся вместе с самим экраном — п. 4.4 в docs/specs/ui-ux-improvements.md.
//                ProfileMenuItem(
//                    text = "Мои результаты",
//                    icon = ImageVector.vectorResource(R.drawable.ic_star_24px),
//                    onClick = { /* TODO */ }
//                )
//                HorizontalDivider(
//                    modifier = Modifier.padding(horizontal = Dimens.SIZE_BASE.dp),
//                    thickness = 0.5.dp,
//                    color = LightColors.greyB8.copy(alpha = 0.3f)
//                )
            DSNavigationRow(
                text = "Результаты в протоколах",
                icon = ImageVector.vectorResource(R.drawable.ic_trophy_24px),
                subtitle = when {
                    state.linkSuggestionsCount > 0 -> "Найдены похожие на ваши: ${state.linkSuggestionsCount}"
                    state.pendingLinkRequestsCount > 0 -> "Заявок на рассмотрении: ${state.pendingLinkRequestsCount}"
                    else -> "Привяжите результаты, внесённые организатором вручную"
                },
                isHighlighted = state.linkSuggestionsCount > 0,
                onClick = { onAction(ProfileAction.ToResultLinks) }
            )
        }
    }
}

/** Раздел «Дополнительно»: сервисы, инструкции и настройки. */
@Composable
private fun SettingsSection(onAction: (ProfileAction) -> Unit) {
    Text(
        text = "Дополнительно",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 8.dp, bottom = 8.dp)
    )

    DSCard(contentPadding = PaddingValues()) {
        DSNavigationRow(
            text = "Часы и сервисы",
            icon = ImageVector.vectorResource(R.drawable.ic_watch_24px),
            subtitle = "Тренировки с часов — в дневник автоматически",
            onClick = { onAction(ProfileAction.ToDeviceConnections) }
        )
        DSRowDivider()
        DSNavigationRow(
            text = "Инструкции",
            icon = ImageVector.vectorResource(R.drawable.ic_menu_book_24px),
            subtitle = "Как провести соревнование: пошаговые гиды",
            onClick = { onAction(ProfileAction.ToGuides) }
        )
        DSRowDivider()
        DSNavigationRow(
            text = "О приложении",
            icon = ImageVector.vectorResource(R.drawable.ic_info_24px),
            onClick = { onAction(ProfileAction.ToAboutApp) }
        )
        DSRowDivider()
        DSNavigationRow(
            text = "Push-уведомления",
            icon = ImageVector.vectorResource(R.drawable.ic_notifications_24px),
            onClick = { onAction(ProfileAction.ToPushPreferences) }
        )
        DSRowDivider()
        DSNavigationRow(
            text = "Показать онбординг снова",
            icon = ImageVector.vectorResource(R.drawable.play_arrow_24px),
            onClick = { onAction(ProfileAction.ShowOnboarding) }
        )
    }
}

/** Выход и удаление аккаунта, оба — с подтверждением. */
@Composable
private fun AccountActions(isDeleteConfirmShown: Boolean, onAction: (ProfileAction) -> Unit) {
    var showLogoutSheet by remember { mutableStateOf(false) }

    DSButton(
        text = "Выйти",
        modifier = Modifier.fillMaxWidth(),
        style = DSButtonStyle.DANGER_OUTLINED,
        onClick = { showLogoutSheet = true }
    )

    Spacer(modifier = Modifier.height(Dimens.SIZE_BASE.dp))

    DSButton(
        text = "Удалить аккаунт",
        modifier = Modifier.fillMaxWidth(),
        style = DSButtonStyle.DANGER_OUTLINED,
        onClick = { onAction(ProfileAction.OpenDeleteAccountConfirm) }
    )

    if (showLogoutSheet) {
        DSConfirmSheet(
            title = "Выйти из аккаунта?",
            confirmText = "Выйти",
            onConfirm = {
                showLogoutSheet = false
                onAction(ProfileAction.Logout)
            },
            onDismiss = { showLogoutSheet = false }
        )
    }

    if (isDeleteConfirmShown) {
        DSConfirmSheet(
            title = "Удалить аккаунт?",
            message = "Аккаунт и связанные с ним персональные данные будут удалены безвозвратно. " +
                "Это действие нельзя отменить.",
            confirmText = "Удалить безвозвратно",
            isDanger = true,
            onConfirm = { onAction(ProfileAction.DeleteAccount) },
            onDismiss = { onAction(ProfileAction.CloseDeleteAccountConfirm) }
        )
    }
}

@DSPreviews
@Composable
private fun AuthorizedUserPreview() {
    DSPreviewTheme {
        AuthorizedUser(
            state = ProfileState(
                user = User(
                    id = "1",
                    firstName = "Иван",
                    lastName = "Иванов",
                    middleName = null,
                    birthDate = 0L,
                    gender = Gender.MALE,
                    avatarUrl = "",
                    phoneNumber = null,
                    email = "ivanov@example.com",
                    qualification = emptyList()
                )
            ),
            onAction = {}
        )
    }
}

@DSPreviews
@Composable
private fun UnauthorizedUserPreview() {
    DSPreviewTheme { UnauthorizedUser(userAction = {}) }
}
