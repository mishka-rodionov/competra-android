package com.competra.designsystem.components

import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.dropUnlessResumed
import com.competra.designsystem.theme.Dimens
import com.competra.resources.R

/**
 * Единая шапка экрана со стрелкой «назад».
 *
 * Стрелка делает то же, что системная кнопка «назад»: срабатывает `BackHandler` экрана, в том числе
 * предупреждение о несохранённых данных. Поэтому обработчика у неё нет — своё поведение задаётся через
 * `BackHandler`. На корневых экранах вкладок шапка не нужна.
 *
 * Высота не фиксирована: при крупном системном шрифте шапка растёт, а не обрезает текст.
 *
 * @param title Название экрана, до двух строк; пустая строка — в шапке только стрелка и действия.
 * @param subtitle Название соревнования под заголовком; пустое или null — строки нет.
 * @param actions Действия справа.
 */
@Composable
fun DSTopBar(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(modifier = modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .fillMaxWidth()
                .heightIn(min = TOP_BAR_MIN_HEIGHT)
                .padding(horizontal = Dimens.SIZE_QUARTER.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            DSBackButton()
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = Dimens.SIZE_QUARTER.dp, vertical = Dimens.SIZE_QUARTER.dp),
                verticalArrangement = Arrangement.Center
            ) {
                if (title.isNotBlank()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            actions()
        }
    }
}

/**
 * Стрелка «назад», равная системной кнопке. Тап во время перехода между экранами не учитывается —
 * иначе двойное нажатие закрыло бы сразу два экрана.
 */
@Composable
private fun DSBackButton() {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    IconButton(onClick = dropUnlessResumed { dispatcher?.onBackPressed() }) {
        Icon(
            imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_back_24px),
            contentDescription = stringResource(R.string.cd_back)
        )
    }
}

private val TOP_BAR_MIN_HEIGHT = 64.dp

@Preview(name = "Шапка", showBackground = true)
@Preview(name = "Шапка, крупный шрифт", showBackground = true, fontScale = 1.5f)
@Composable
private fun DSTopBarPreview() {
    MaterialTheme {
        Column {
            DSTopBar(title = "Стартовый протокол", subtitle = "Чемпионат города по ориентированию бегом")
            DSTopBar(title = "Шаг 1: Общая информация")
        }
    }
}
