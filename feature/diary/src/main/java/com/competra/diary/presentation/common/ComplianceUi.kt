package com.competra.diary.presentation.common

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import com.competra.designsystem.colors.planComplianceColors
import com.competra.domain.diary.plan.PlanCompliance
import com.competra.domain.diary.plan.PlanComplianceLevel
import com.competra.domain.diary.plan.PlanProgress
import com.competra.domain.diary.plan.complianceLevel

/*
 * Показ цвета выполнения плана (этап 4д, раздел 13.2 спеки `training-plan-stages-3-4.md`). Цвета — из
 * `:core:designsystem` (`PlanComplianceColors`); рядом с цветом всегда процент или подпись. Те же правила в вебе —
 * `src/features/diary/ComplianceViews.tsx`.
 */

/** Цвет уровня; `null` — у нейтрального (цвет вида спорта, как раньше). */
@Composable
fun PlanComplianceLevel.color(): Color? {
    val colors = planComplianceColors()
    return when (this) {
        PlanComplianceLevel.GREEN -> colors.green
        PlanComplianceLevel.YELLOW -> colors.yellow
        PlanComplianceLevel.ORANGE -> colors.orange
        PlanComplianceLevel.MISSED -> colors.missed
        PlanComplianceLevel.SKIPPED -> colors.skipped
        PlanComplianceLevel.NEUTRAL -> null
    }
}

/** Цвет заливки (полоса карточки, полоска дня) — только у плановой с долей выполнения. */
@Composable
fun PlanCompliance.fillColor(): Color? = if (percent != null) level.color() else null

/** Процент выполнения: «98 %»; `null` — доли нет. */
fun PlanCompliance.percentText(): String? = percent?.let { "$it %" }

/**
 * Итог недели с окрашенным процентом: «План 6 ч · сделано 4 ч 40 мин (**78 %**) · 4 из 5» — процент цветом шкалы.
 * Текст тот же, что у [summaryText]; `null` — плановых нет.
 */
@Composable
fun PlanProgress.summaryAnnotated(): AnnotatedString? {
    val parts = summaryParts() ?: return null
    val color = complianceLevel()?.color()
    return buildAnnotatedString {
        append(parts.before)
        parts.percent?.let { percent ->
            append(" (")
            withStyle(SpanStyle(color = color ?: Color.Unspecified, fontWeight = FontWeight.Bold)) { append(percent) }
            append(")")
        }
        append(parts.after)
    }
}

/** Части строки итога недели: до процента, процент («78 %»), после процента. */
internal data class PlanSummaryParts(val before: String, val percent: String?, val after: String)
