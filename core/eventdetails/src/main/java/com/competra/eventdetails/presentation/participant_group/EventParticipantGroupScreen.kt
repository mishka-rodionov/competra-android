package com.competra.eventdetails.presentation.participant_group

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.competra.designsystem.components.DSTopBar
import com.competra.designsystem.components.belowStatusBar
import com.competra.designsystem.theme.DSPreviewTheme
import com.competra.designsystem.theme.DSPreviews
import com.competra.designsystem.theme.Dimens
import com.competra.designsystem.theme.tabularNumbers
import com.competra.domain.models.Gender
import com.competra.domain.models.cyclic_event.EventParticipantGroup
import com.competra.domain.models.cyclic_event.GroupEligibility
import com.competra.domain.models.cyclic_event.ProfileFix
import com.competra.domain.models.cyclic_event.birthYearsRange
import com.competra.domain.models.cyclic_event.groupGenderRestriction
import com.competra.domain.models.events.EventStatus
import com.competra.domain.models.orienteering.OrienteeringParticipant
import com.competra.eventdetails.data.participant_group.EventParticipantGroupState
import com.competra.eventdetails.data.registration.RegistrationTeamState
import com.competra.eventdetails.presentation.HeaderCell
import com.competra.eventdetails.presentation.NumberCell
import com.competra.eventdetails.presentation.TABLE_COLUMN_GAP
import com.competra.eventdetails.presentation.TableRow
import com.competra.eventdetails.presentation.minNameWidth
import com.competra.eventdetails.presentation.registration.CancelRegistrationButton
import com.competra.eventdetails.presentation.registration.CheckGenderHint
import com.competra.eventdetails.presentation.registration.RegistrationTeamField
import com.competra.eventdetails.presentation.tableColumnWidth
import com.competra.resources.R
import com.competra.ui.BaseAction
import com.competra.utils.DateTimeFormat
import org.koin.androidx.compose.koinViewModel

/**
 * Экран списка участников группы события.
 * @param eventId Идентификатор события.
 * @param participantGroup Данные группы участников.
 * @param viewModel Вьюмодель экрана.
 */
@Composable
fun EventParticipantGroupScreen(
    eventId: String,
    participantGroup: EventParticipantGroup,
    viewModel: EventParticipantGroupViewModel = koinViewModel()
) {
    val state by viewModel.state.collectAsState()
    val teamState by viewModel.registrationTeamState.collectAsState()

    LaunchedEffect(eventId, participantGroup) {
        viewModel.initialize(eventId, participantGroup)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        DSTopBar(
            title = stringResource(R.string.screen_group, participantGroup.title),
            subtitle = state.competitionTitle
        )
        EventParticipantGroupContent(
            participantGroup = participantGroup,
            state = state,
            onAction = viewModel::onAction
        )
    }

    if (state.isRegistrationSheetVisible) {
        GroupRegistrationBottomSheet(
            groupTitle = participantGroup.title,
            isRegistering = state.isRegistering,
            teamState = teamState,
            onAction = viewModel::onAction
        )
    }
}

/**
 * Шторка регистрации в группу: поле «Клуб/команда» и подтверждение.
 * @param groupTitle Название группы.
 * @param isRegistering Идёт запрос регистрации.
 * @param teamState Состояние поля «Клуб/команда».
 * @param onAction Обработчик действий.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GroupRegistrationBottomSheet(
    groupTitle: String,
    isRegistering: Boolean,
    teamState: RegistrationTeamState,
    onAction: (BaseAction) -> Unit
) {
    val onDismiss = { onAction(EventParticipantGroupAction.HideRegistrationSheet) }
    ModalBottomSheet(
        modifier = Modifier.belowStatusBar(),
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { Spacer(modifier = Modifier.height(16.dp)) }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Поле прокручивается, кнопки закреплены внизу — на маленьких экранах с открытой
            // клавиатурой поле не обрезается.
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Регистрация в группу $groupTitle",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                RegistrationTeamField(
                    state = teamState,
                    onCommandNameChange = { onAction(EventParticipantGroupAction.CommandNameChanged(it)) },
                    onSuggestionSelect = { onAction(EventParticipantGroupAction.SelectTeamSuggestion(it)) },
                    onOpenClub = { onAction(EventParticipantGroupAction.OpenClub(it)) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    enabled = !isRegistering
                ) {
                    Text("Отмена")
                }
                Button(
                    onClick = { onAction(EventParticipantGroupAction.ConfirmRegistration) },
                    modifier = Modifier.weight(1f),
                    enabled = !isRegistering
                ) {
                    if (isRegistering) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Text("Готово")
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Контент экрана группы участников события.
 * @param participantGroup Данные группы.
 * @param state Состояние экрана.
 * @param onAction Обработчик действий пользователя.
 */
@Composable
private fun EventParticipantGroupContent(
    participantGroup: EventParticipantGroup,
    state: EventParticipantGroupState,
    onAction: (BaseAction) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // Кнопка скрыта, если пользователь уже зарегистрирован в другой группе этого события
        val showRegistrationButton = state.eventStatus == EventStatus.REGISTRATION
            && (!state.isUserRegisteredInEvent || state.isUserRegistered)
        if (showRegistrationButton) {
            RegistrationButton(
                isUserRegistered = state.isUserRegistered,
                isRegistering = state.isRegistering,
                isEligible = state.eligibility !is GroupEligibility.NotEligible,
                onAction = onAction
            )
        }

        val notEligible = state.eligibility as? GroupEligibility.NotEligible
        if (state.eventStatus == EventStatus.REGISTRATION && !state.isUserRegisteredInEvent && notEligible != null) {
            NotEligibleBlock(notEligible = notEligible, onAction = onAction)
        }

        RestrictionsInfo(group = participantGroup, competitionYear = state.competitionYear)

        DistanceInfoBlock(group = participantGroup)

        Text(
            text = "Участники (${state.participants.size})",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(vertical = 16.dp)
        )

        // Список участников (отсортирован по стартовому времени, затем по стартовому номеру)
        val sorted = state.participants.sortedWith(
            compareBy({ if (it.startTime > 0L) 0 else 1 }, { it.startTime }, { it.startNumber })
        )
        StartProtocol(sorted, modifier = Modifier.weight(1f))
    }
}

/**
 * Причина, по которой группа не подходит пользователю, и переход в профиль, если её можно устранить там.
 */
@Composable
private fun NotEligibleBlock(notEligible: GroupEligibility.NotEligible, onAction: (BaseAction) -> Unit) {
    Column(modifier = Modifier.padding(top = 8.dp)) {
        Text(
            text = notEligible.reason,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
        when (notEligible.profileFix) {
            ProfileFix.ADD_GENDER, ProfileFix.ADD_BIRTH_DATE ->
                TextButton(onClick = { onAction(EventParticipantGroupAction.OpenProfile) }) {
                    Text(text = "Открыть профиль")
                }
            ProfileFix.CHECK_GENDER ->
                CheckGenderHint(onOpenProfile = { onAction(EventParticipantGroupAction.OpenProfile) })
            ProfileFix.NONE -> Unit
        }
    }
}

/**
 * Ограничения группы по полу и возрасту. Возраст считается по году рождения — поэтому рядом
 * показываем и сами годы. Не отображается, если ограничений нет.
 */
@Composable
private fun RestrictionsInfo(group: EventParticipantGroup, competitionYear: Int?) {
    val minAge = group.minAge?.takeIf { it > 0 }
    val maxAge = group.maxAge?.takeIf { it > 0 }
    val ages = when {
        minAge != null && maxAge != null -> "$minAge–$maxAge лет"
        minAge != null -> "от $minAge лет"
        maxAge != null -> "до $maxAge лет"
        else -> null
    }?.let { ages ->
        competitionYear?.let { birthYearsRange(minAge, maxAge, it) }?.let { "$ages ($it)" } ?: ages
    }
    val gender = when (groupGenderRestriction(group.gender)) {
        Gender.MALE -> "Мужчины"
        Gender.FEMALE -> "Женщины"
        else -> null
    }
    val text = listOfNotNull(gender, ages).joinToString(" • ")
    if (text.isEmpty()) return
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp)
    )
}

/**
 * Блок с информацией о дистанции группы. Не отображается, если данных нет.
 */
@Composable
private fun DistanceInfoBlock(group: EventParticipantGroup) {
    val hasDistanceInfo = group.distanceName != null
        || group.distanceLengthMeters != null
        || group.distanceClimbMeters != null
        || group.distanceControlsCount != null
        || group.controlTimeMinutes != null

    if (!hasDistanceInfo) return

    Column(modifier = Modifier.padding(vertical = 8.dp)) {
        val stats = listOfNotNull(
            group.distanceName,
            group.distanceLengthMeters?.let { formatMeters(it) },
            group.distanceClimbMeters?.let { "набор $it м" },
            group.distanceControlsCount?.let { "КП: $it" },
            group.controlTimeMinutes?.let { minutes ->
                // При IGNORE КВ носит справочный характер — говорим об этом прямо,
                // иначе участник решит, что его снимут.
                when (group.overtimePolicy) {
                    "DISQUALIFY" -> "КВ: $minutes мин"
                    "SCORE_PENALTY" -> "КВ: $minutes мин (штраф очками)"
                    else -> "КВ: $minutes мин (справочно)"
                }
            }
        )
        if (stats.isNotEmpty()) {
            Text(
                text = stats.joinToString(" • "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val description = group.distanceDescription
        if (!description.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatMeters(meters: Int): String {
    return if (meters >= 1000) {
        val km = meters / 1000.0
        if (km == km.toLong().toDouble()) "${km.toLong()} км" else "${"%.1f".format(km)} км"
    } else {
        "$meters м"
    }
}

/**
 * Кнопка регистрации/отмены регистрации.
 * @param isUserRegistered Зарегистрирован ли пользователь.
 * @param isRegistering Состояние процесса регистрации.
 * @param isEligible Подходит ли группа пользователю по полу и возрасту (иначе регистрация неактивна).
 * @param onAction Обработчик действий.
 */
@Composable
private fun RegistrationButton(
    isUserRegistered: Boolean,
    isRegistering: Boolean,
    isEligible: Boolean,
    onAction: (BaseAction) -> Unit
) {
    if (isUserRegistered) {
        CancelRegistrationButton(
            isInProgress = isRegistering,
            onConfirm = { onAction(EventParticipantGroupAction.CancelRegistration) }
        )
    } else {
        Button(
            onClick = { onAction(EventParticipantGroupAction.RegisterUser) },
            enabled = !isRegistering && isEligible
        ) {
            if (isRegistering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
            } else {
                Text(text = "Зарегистрироваться")
            }
        }
    }
}

/**
 * Стартовый протокол: номер, участник с командой, время старта. Ширина колонок — по самому длинному значению;
 * если фамилии остаётся слишком мало места, время уходит под неё.
 */
@Composable
private fun StartProtocol(participants: List<OrienteeringParticipant>, modifier: Modifier = Modifier) {
    val style = MaterialTheme.typography.bodyMedium.tabularNumbers()
    val numberStyle = style.copy(fontWeight = FontWeight.Bold)
    val number = tableColumnWidth(R.string.results_number, participants.map { it.numberLabel() }, numberStyle)
    val time = tableColumnWidth(R.string.start_protocol_time, participants.map { formatStartTime(it.startTime) }, style)
    BoxWithConstraints(modifier = modifier.padding(horizontal = Dimens.SIZE_QUARTER.dp)) {
        val nameWidth = maxWidth - number - time - TABLE_COLUMN_GAP * 2
        val timeColumn = time.takeIf { nameWidth >= minNameWidth(style) }
        Column {
            TableRow(modifier = Modifier.padding(vertical = Dimens.SIZE_HALF.dp)) {
                HeaderCell(R.string.results_number, Modifier.width(number))
                HeaderCell(R.string.results_participant, Modifier.weight(1f))
                if (timeColumn != null) {
                    HeaderCell(R.string.start_protocol_time, Modifier.width(timeColumn), TextAlign.End)
                }
            }
            HorizontalDivider()
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(participants) { participant ->
                    StartProtocolRow(participant, number, timeColumn)
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                    )
                }
            }
        }
    }
}

/**
 * Строка стартового протокола для одного участника.
 * @param participant Данные участника.
 * @param numberColumn Ширина колонки номера.
 * @param timeColumn Ширина колонки времени; null — время стоит под фамилией.
 */
@Composable
private fun StartProtocolRow(participant: OrienteeringParticipant, numberColumn: Dp, timeColumn: Dp?) {
    val style = MaterialTheme.typography.bodyMedium.tabularNumbers()
    val startTime = formatStartTime(participant.startTime)
    TableRow(
        modifier = Modifier.padding(vertical = Dimens.SIZE_TEN.dp),
        verticalAlignment = if (timeColumn == null) Alignment.Top else Alignment.CenterVertically
    ) {
        NumberCell(participant.numberLabel(), style, Modifier.width(numberColumn), fontWeight = FontWeight.Bold)
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${participant.lastName} ${participant.firstName}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            if (participant.commandName.isNotBlank()) {
                Text(
                    text = participant.commandName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (timeColumn == null && participant.startTime > 0L) {
                NumberCell(stringResource(R.string.start_protocol_time_value, startTime), style)
            }
        }
        if (timeColumn != null) NumberCell(startTime, style, Modifier.width(timeColumn), textAlign = TextAlign.End)
    }
}

private fun OrienteeringParticipant.numberLabel(): String = startNumber.ifBlank { "—" }

private fun formatStartTime(timestamp: Long): String {
    if (timestamp <= 0L) return "—"
    return DateTimeFormat.transformLongToTime(timestamp)
}

@DSPreviews
@Composable
private fun EventParticipantGroupScreenPreview() {
    DSPreviewTheme {
        Surface {
            EventParticipantGroupContent(
                participantGroup = EventParticipantGroup(
                    groupId = "1",
                    title = "М21",
                    description = "Мужчины 21 год и старше",
                    maxParticipant = 100,
                    registeredParticipant = 4,
                    distanceName = "Длинная",
                    distanceLengthMeters = 7500,
                    distanceClimbMeters = 280,
                    distanceControlsCount = 12
                ),
                state = EventParticipantGroupState(
                    eventStatus = EventStatus.REGISTRATION,
                    participants = listOf(
                        OrienteeringParticipant(
                            id = "id1", userId = "u1", firstName = "Иван", lastName = "Иванов",
                            groupId = 1, groupName = "М21", competitionId = "1", commandName = "СК Компас",
                            startNumber = "101", startTime = 1700000000000L, chipNumber = "111", comment = "", isChipGiven = true
                        ),
                        OrienteeringParticipant(
                            id = "id2", userId = "u2", firstName = "Пётр", lastName = "Петров",
                            groupId = 1, groupName = "М21", competitionId = "1", commandName = "СК Буссоль",
                            startNumber = "102", startTime = 1700000120000L, chipNumber = "222", comment = "", isChipGiven = true
                        ),
                        OrienteeringParticipant(
                            id = "id3", userId = "u3", firstName = "Сидор", lastName = "Сидоров",
                            groupId = 1, groupName = "М21", competitionId = "1", commandName = "",
                            startNumber = "103", startTime = 1700000240000L, chipNumber = "333", comment = "", isChipGiven = false
                        ),
                        OrienteeringParticipant(
                            id = "id4", userId = "u4", firstName = "Алексей", lastName = "Алексеев",
                            groupId = 1, groupName = "М21", competitionId = "1", commandName = "СК Азимут",
                            startNumber = "", startTime = 0L, chipNumber = "", comment = "", isChipGiven = false
                        )
                    )
                ),
                onAction = {}
            )
        }
    }
}
