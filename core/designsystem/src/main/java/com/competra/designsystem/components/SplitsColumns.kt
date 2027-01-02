package com.competra.designsystem.components

import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.competra.designsystem.theme.Dimens
import com.competra.designsystem.theme.tabularNumbers
import com.competra.resources.R

/** Сколько колонок помещается в ширину экрана. */
internal enum class SplitsLayout {
    /** Все колонки. */
    WIDE,

    /** Место по дистанции и темп — мелкой строкой под значениями. */
    STACKED,

    /** Туда же уходит и время от старта. */
    NARROW
}

/**
 * Ширина колонок таблицы сплитов по содержимому; ноль — колонки в этом виде таблицы нет.
 *
 * @property punchOrderShort То же, что [punchOrder], но с коротким заголовком «№».
 * @property legWithPace Время перегона вместе с темпом под ним.
 */
@Immutable
internal data class SplitsColumns(
    val punchOrder: Dp,
    val punchOrderShort: Dp,
    val courseOrder: Dp,
    val controlPoint: Dp,
    val leg: Dp,
    val legWithPace: Dp,
    val total: Dp
) {
    /** Самая полная раскладка, в которую все значения помещаются одной строкой. */
    fun fit(available: Dp): SplitsWidths {
        val variants = SplitsLayout.entries.map { widthsFor(it) }
        return (variants.firstOrNull { it.total(COLUMN_GAP) <= available } ?: variants.last())
            .stretchedTo(available, COLUMN_GAP)
    }

    private fun widthsFor(layout: SplitsLayout): SplitsWidths = when (layout) {
        SplitsLayout.WIDE -> SplitsWidths(layout, punchOrder, courseOrder, controlPoint, legWithPace, total)
        SplitsLayout.STACKED -> SplitsWidths(layout, punchOrderShort, 0.dp, controlPoint, leg, total)
        SplitsLayout.NARROW -> SplitsWidths(layout, punchOrderShort, 0.dp, controlPoint, leg, 0.dp)
    }
}

/** Ширина колонок в выбранной раскладке; ноль — колонка не показана. */
@Immutable
internal data class SplitsWidths(
    val layout: SplitsLayout,
    val punchOrder: Dp,
    val courseOrder: Dp,
    val controlPoint: Dp,
    val leg: Dp,
    val total: Dp
) {
    private val shown = listOf(punchOrder, courseOrder, controlPoint, leg, total).filter { it > 0.dp }

    fun total(gap: Dp): Dp = shown.fold(gap * (shown.size - 1)) { sum, width -> sum + width }

    /** Раздаёт свободное место показанным колонкам поровну. */
    fun stretchedTo(available: Dp, gap: Dp): SplitsWidths {
        val spare = ((available - total(gap)) / shown.size).coerceAtLeast(0.dp)
        fun stretch(width: Dp) = if (width > 0.dp) width + spare else width
        return copy(
            punchOrder = stretch(punchOrder),
            courseOrder = stretch(courseOrder),
            controlPoint = stretch(controlPoint),
            leg = stretch(leg),
            total = stretch(total)
        )
    }
}

@Immutable
internal class SplitsStyles(
    val header: TextStyle,
    val value: TextStyle,
    val controlPoint: TextStyle,
    val pace: TextStyle,
    val verticalPadding: Dp
)

@Composable
internal fun splitsStyles(isFull: Boolean): SplitsStyles {
    val typography = MaterialTheme.typography
    return SplitsStyles(
        header = if (isFull) typography.labelLarge else typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        value = (if (isFull) typography.bodyMedium else typography.bodySmall).tabularNumbers(),
        controlPoint = if (isFull) {
            typography.bodyLarge.tabularNumbers().copy(fontWeight = FontWeight.Bold)
        } else {
            typography.bodySmall.tabularNumbers()
        },
        pace = typography.labelSmall.tabularNumbers(),
        verticalPadding = if (isFull) Dimens.SIZE_HALFER.dp else Dimens.SIZE_HALF.dp
    )
}

@Composable
internal fun rememberSplitsColumns(
    rows: List<DSSplitRow>,
    isFull: Boolean,
    courseColumn: DSSplitsCourseColumn,
    styles: SplitsStyles
): SplitsColumns {
    @Composable
    fun titleWidth(title: String): Dp = rememberColumnWidth(listOf(title), styles.header)

    @Composable
    fun valueWidth(style: TextStyle = styles.value, value: (DSSplitRow) -> String): Dp =
        rememberColumnWidth(rows.map(value), style)

    val leg = maxOf(titleWidth(stringResource(R.string.splits_leg)), valueWidth { it.leg })
    val controlPoint = maxOf(
        titleWidth(stringResource(R.string.splits_control_point)),
        valueWidth(styles.controlPoint) { it.controlPoint }
    )
    val total = maxOf(titleWidth(stringResource(R.string.splits_total)), valueWidth { it.total })
    if (!isFull) return SplitsColumns(0.dp, 0.dp, 0.dp, controlPoint, leg, leg, total)

    val punchOrder = valueWidth { it.punchOrder }
    val paces = rows.mapNotNull { it.pace }.map { stringResource(R.string.splits_pace, it) }
    return SplitsColumns(
        punchOrder = maxOf(titleWidth(stringResource(R.string.splits_punch_order)), punchOrder),
        punchOrderShort = maxOf(titleWidth(stringResource(R.string.splits_punch_order_short)), punchOrder),
        courseOrder = maxOf(titleWidth(courseColumn.title()), valueWidth { it.courseOrder }),
        controlPoint = controlPoint,
        leg = leg,
        legWithPace = maxOf(leg, rememberColumnWidth(paces, styles.pace)),
        total = total
    )
}

/** Промежуток между колонками таблицы сплитов. */
internal val COLUMN_GAP = Dimens.SIZE_HALF.dp

/** Рассчитанная раскладка таблицы — общая для заголовка и всех строк. */
@Immutable
internal class SplitsTableSpec(
    val widths: SplitsWidths,
    val styles: SplitsStyles,
    val courseColumn: DSSplitsCourseColumn,
    val rowModifier: Modifier
)
