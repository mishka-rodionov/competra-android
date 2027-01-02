package com.competra.profile.presentation

import com.competra.domain.models.Gender
import com.competra.domain.models.user.User
import com.competra.profile.presentation.profile_editor.ProfileEditorState
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Когда редактор профиля предупреждает о потере правок — [ProfileEditorState.hasUnsavedChanges]. */
class ProfileEditorStateTest {

    private val user = User(
        id = "u1",
        firstName = "Иван",
        lastName = "Иванов",
        middleName = null,
        birthDate = 0L,
        gender = Gender.MALE,
        avatarUrl = "",
        phoneNumber = null,
        email = "ivanov@example.com",
        qualification = emptyList(),
        maxHeartRate = 190,
    )
    private val state = ProfileEditorState(user = user, savedUser = user, maxHeartRateInput = "190")

    @Test
    fun `без правок предупреждать не о чем`() {
        assertFalse(ProfileEditorState().hasUnsavedChanges)
        assertFalse(state.hasUnsavedChanges)
        // Поле тронули и очистили: пустое значение — то же, что отсутствующее.
        assertFalse(state.copy(user = user.copy(middleName = "", phoneNumber = "")).hasUnsavedChanges)
    }

    @Test
    fun `изменены имя или пульс`() {
        assertTrue(state.copy(user = user.copy(firstName = "Пётр")).hasUnsavedChanges)
        assertTrue(state.copy(maxHeartRateInput = "").hasUnsavedChanges)
        assertTrue(state.copy(restingHeartRateInput = "50").hasUnsavedChanges)
    }
}
