package com.competra.designsystem.components

/**
 * Инициалы для аватара без фото: «Иван», «Петров» → «ИП».
 *
 * Заполнено только одно поле — первые буквы двух его слов, а у одного слова одна буква. Знаки перед буквой
 * пропускаются, слово без букв и цифр не учитывается. Букв нет совсем — пустая строка, вместо инициалов рисуется
 * силуэт. То же правило в вебе — `src/lib/initials.ts`.
 */
fun avatarInitials(firstName: String?, lastName: String?): String {
    val first = firstName.initialsOfWords()
    val last = lastName.initialsOfWords()
    val initials = if (first.isNotEmpty() && last.isNotEmpty()) {
        listOf(first.first(), last.first())
    } else {
        (first + last).take(MAX_INITIALS)
    }
    return initials.joinToString(separator = "")
}

/** Первая буква или цифра каждого слова, заглавная. */
private fun String?.initialsOfWords(): List<Char> =
    orEmpty().split(WHITESPACE).mapNotNull { word -> word.firstOrNull(Char::isLetterOrDigit)?.uppercaseChar() }

private val WHITESPACE = Regex("\\s+")
private const val MAX_INITIALS = 2
