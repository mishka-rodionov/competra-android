package com.competra.designsystem.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** Инициалы аватара без фото. Те же случаи проверяет `scripts/check-initials.ts` в вебе. */
class AvatarInitialsTest {

    @Test
    fun `first letters of first and last name`() = assertEquals("ИП", avatarInitials("Иван", "Петров"))

    @Test
    fun `lower case becomes upper case`() = assertEquals("ЁЩ", avatarInitials("ёлка", "щукин"))

    @Test
    fun `double name and surname give one letter each`() =
        assertEquals("АС", avatarInitials("Анна Мария", "Салтыкова-Щедрина"))

    @Test
    fun `single word gives one letter`() {
        assertEquals("М", avatarInitials("Мария", ""))
        assertEquals("П", avatarInitials(null, "Петров"))
    }

    @Test
    fun `full name typed into one field gives two letters`() {
        assertEquals("ИП", avatarInitials("Иван Петров", ""))
        assertEquals("ПИ", avatarInitials(" ", "Петров  Иван Сергеевич"))
    }

    @Test
    fun `spaces and signs before a letter are skipped`() =
        assertEquals("ИП", avatarInitials("  «Иван»", "-Петров"))

    @Test
    fun `no letters means no initials`() {
        assertEquals("", avatarInitials(null, null))
        assertEquals("", avatarInitials("", "   "))
        assertEquals("", avatarInitials("—", "🙂"))
    }

    @Test
    fun `field without letters does not hide the other one`() = assertEquals("П", avatarInitials("-", "Петров"))
}
