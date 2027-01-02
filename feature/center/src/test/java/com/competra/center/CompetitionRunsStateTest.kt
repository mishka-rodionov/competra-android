package com.competra.center

import com.competra.center.presentation.runs.CompetitionRunsState
import com.competra.domain.models.orienteering.CompetitionRun
import com.competra.domain.models.orienteering.CompetitionRuns
import com.competra.domain.models.orienteering.withCell
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Когда редактор заходов предупреждает о потере правок — [CompetitionRunsState.hasUnsavedChanges]. */
class CompetitionRunsStateTest {

    private val saved = CompetitionRuns(
        runs = listOf(CompetitionRun(id = "r1", competitionId = "c1", orderIndex = 1, title = "Заход 1"))
    ).withCell("r1", 1L, 10L).withCell("r1", 2L, 10L)

    private fun state(runs: CompetitionRuns) = CompetitionRunsState(runs = runs, savedRuns = saved)

    @Test
    fun `без правок и после возврата клетки предупреждать не о чем`() {
        assertFalse(CompetitionRunsState().hasUnsavedChanges)
        assertFalse(state(saved).hasUnsavedChanges)
        assertFalse(state(saved.withCell("r1", 1L, 20L).withCell("r1", 1L, 10L)).hasUnsavedChanges)
    }

    @Test
    fun `изменены название или дистанция`() {
        assertTrue(state(saved.copy(runs = saved.runs.map { it.copy(title = "Финал") })).hasUnsavedChanges)
        assertTrue(state(saved.withCell("r1", 1L, 20L)).hasUnsavedChanges)
    }
}
