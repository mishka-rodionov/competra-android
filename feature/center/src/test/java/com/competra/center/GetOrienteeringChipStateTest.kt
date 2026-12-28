package com.competra.center

import com.competra.center.data.get_chip.GetOrienteeringChipState
import com.competra.domain.models.orienteering.OrienteeringParticipant
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Когда выдача чипов предупреждает о потере правок — [GetOrienteeringChipState.hasUnsavedChanges]. */
class GetOrienteeringChipStateTest {

    private val participant = OrienteeringParticipant(
        id = "p1",
        userId = "",
        firstName = "Иван",
        lastName = "Иванов",
        groupId = 1L,
        groupName = "М21",
        competitionId = "c1",
        commandName = "",
        startNumber = "1",
        startTime = 0L,
        chipNumber = "10",
        comment = "",
        isChipGiven = false,
    )

    private fun state(current: OrienteeringParticipant) =
        GetOrienteeringChipState(participants = listOf(current), savedParticipants = listOf(participant))

    @Test
    fun `без правок предупреждать не о чем`() {
        assertFalse(GetOrienteeringChipState().hasUnsavedChanges)
        assertFalse(state(participant).hasUnsavedChanges)
    }

    @Test
    fun `изменён номер чипа или отметка выдачи`() {
        assertTrue(state(participant.copy(chipNumber = "11")).hasUnsavedChanges)
        assertTrue(state(participant.copy(isChipGiven = true)).hasUnsavedChanges)
    }
}
