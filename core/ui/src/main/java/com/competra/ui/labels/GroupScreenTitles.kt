package com.competra.ui.labels

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.competra.resources.R

/** Заголовок таблицы сплитов группы: «Сплиты: М21», а пока группа не загружена — «Сплиты». */
@Composable
fun groupSplitsTitle(groupTitle: String): String =
    if (groupTitle.isBlank()) stringResource(R.string.screen_group_splits_empty)
    else stringResource(R.string.screen_group_splits, groupTitle)

/** Заголовок графика группы: «График: М21», а пока группа не загружена — «График». */
@Composable
fun groupGraphTitle(groupTitle: String): String =
    if (groupTitle.isBlank()) stringResource(R.string.screen_group_graph_empty)
    else stringResource(R.string.screen_group_graph, groupTitle)
