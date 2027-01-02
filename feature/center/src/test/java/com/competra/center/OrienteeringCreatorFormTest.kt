package com.competra.center

import com.competra.center.data.creator.CreatorFormStep
import com.competra.center.data.creator.OrienteeringCreatorState
import com.competra.center.data.creator.canSaveCommonStep
import com.competra.center.data.creator.hasUnsavedChanges
import com.competra.center.data.creator.withLaterStepsOf
import com.competra.center.data.creator.withSavedForm
import com.competra.domain.models.orienteering.Distance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Когда мастер предупреждает о потере правок и что записывает «Сохранить и выйти». */
class OrienteeringCreatorFormTest {

    private val loaded = OrienteeringCreatorState(
        competitionId = "c1",
        title = "Кубок",
        address = "Парк",
        startDate = START,
        registrationStart = START - 10 * DAY,
        registrationEnd = START,
        maxParticipants = 100,
        contactPhone = "+70000000000",
        organizerName = "Организатор"
    ).withSavedForm()

    @Test
    fun `без правок и после возврата значения предупреждать не о чем`() {
        CreatorFormStep.entries.forEach { step ->
            assertFalse(OrienteeringCreatorState().hasUnsavedChanges(step))
            assertFalse(loaded.hasUnsavedChanges(step))
        }
        assertFalse(loaded.copy(title = "Другое").copy(title = "Кубок").hasUnsavedChanges(CreatorFormStep.COMMON))
    }

    @Test
    fun `правка видна только на своём шаге`() {
        val edited = loaded.copy(maxParticipants = 50)
        assertTrue(edited.hasUnsavedChanges(CreatorFormStep.REGISTRATION))
        assertFalse(edited.hasUnsavedChanges(CreatorFormStep.COMMON))
        assertFalse(edited.hasUnsavedChanges(CreatorFormStep.ORGANIZER))
    }

    @Test
    fun `дистанции и служебные поля правкой не считаются`() {
        val distance = Distance(
            competitionId = "c1",
            name = "М21",
            lengthMeters = 1,
            climbMeters = 0,
            controlsCount = 0,
            controlPoints = emptyList()
        )
        val edited = loaded.copy(
            distances = listOf(distance),
            isLoading = true,
            message = "Дистанции из XML"
        )
        CreatorFormStep.entries.forEach { assertFalse(edited.hasUnsavedChanges(it)) }
    }

    @Test
    fun `подставленные контакты сохраняются отдельно от введённого на первом шаге`() {
        val prefilled = OrienteeringCreatorState().withSavedForm().copy(title = "Кубок", contactPhone = "+7")
            .withSavedForm(listOf(CreatorFormStep.ORGANIZER))
        assertFalse(prefilled.hasUnsavedChanges(CreatorFormStep.ORGANIZER))
        assertTrue(prefilled.hasUnsavedChanges(CreatorFormStep.COMMON))
    }

    @Test
    fun `новое соревнование и форму без названия сохранить нельзя`() {
        assertTrue(loaded.canSaveCommonStep)
        assertFalse(loaded.copy(competitionId = null).canSaveCommonStep)
        assertFalse(loaded.copy(title = " ").canSaveCommonStep)
        assertFalse(loaded.copy(address = "").canSaveCommonStep)
    }

    @Test
    fun `первый шаг не затирает введённое дальше`() {
        val stored = loaded.toOrienteeringCompetition("u1")
        val stale = OrienteeringCreatorState(competitionId = "c1", title = "Новое", address = "Лес", startDate = START)
        val saved = stale.toOrienteeringCompetition("u1").withLaterStepsOf(stored, CreatorFormStep.COMMON).competition
        assertEquals("Новое", saved.title)
        assertEquals("Лес", saved.address)
        assertEquals(100, saved.maxParticipants)
        assertEquals(START - 10 * DAY, saved.registrationStart)
        assertEquals("+70000000000", saved.contactPhone)
        assertEquals("Организатор", saved.organizerName)
    }

    @Test
    fun `второй шаг сохраняет свои поля и не трогает организатора`() {
        val stored = loaded.toOrienteeringCompetition("u1")
        val saved = loaded.copy(maxParticipants = 50, contactPhone = "").toOrienteeringCompetition("u1")
            .withLaterStepsOf(stored, CreatorFormStep.REGISTRATION).competition
        assertEquals(50, saved.maxParticipants)
        assertEquals("+70000000000", saved.contactPhone)
    }

    @Test
    fun `окончание регистрации сдвигается вместе со стартом`() {
        fun endAfterMove(end: Long?): Long? {
            val stored = loaded.copy(registrationEnd = end).toOrienteeringCompetition("u1")
            return loaded.copy(startDate = START + 7 * DAY).toOrienteeringCompetition("u1")
                .withLaterStepsOf(stored, CreatorFormStep.COMMON).competition.registrationEnd
        }
        assertEquals(START + 7 * DAY, endAfterMove(START))
        assertEquals(START + 6 * DAY, endAfterMove(START - DAY))
        // Регистрацию закрыл организатор — этот момент от старта не зависит.
        assertEquals(START - 3 * DAY, endAfterMove(START - 3 * DAY))
        assertEquals(null, endAfterMove(null))
    }

    @Test
    fun `смена пояса оставляет начало регистрации в те же часы`() {
        val moscow = loaded.copy(timeZoneId = "Europe/Moscow")
        val stored = moscow.toOrienteeringCompetition("u1")
        // Новосибирск на 4 часа впереди Москвы: те же часы на часах наступают на 4 часа раньше.
        val shift = 4 * HOUR
        val saved = moscow.copy(timeZoneId = "Asia/Novosibirsk", startDate = START - shift)
            .toOrienteeringCompetition("u1").withLaterStepsOf(stored, CreatorFormStep.COMMON).competition
        assertEquals(START - 10 * DAY - shift, saved.registrationStart)
        assertEquals(START - shift, saved.registrationEnd)
    }

    private companion object {
        const val HOUR = 60L * 60 * 1000
        const val DAY = 24 * HOUR
        const val START = 1_800_000_000_000L
    }
}
