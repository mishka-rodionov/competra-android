# Дизайн-система Competra — «Лес»

> Единый источник правды по визуальному языку для **обоих** клиентов:
> `competra-android` (Jetpack Compose) и `competra-web-ts` (React, Tailwind).
> Меняешь токен здесь → зеркалишь в оба проекта. Не правь цвета/отступы «по месту».

Направление: **«Лес»** — природный аутдор. Хвойный зелёный как основной,
терракота как акцент, тёплый кремовый фон. Спокойно, премиально, «на природе».

Поддерживаются **светлая и тёмная** темы. Динамические цвета Android (Material You)
отключены — палитра у нас фирменная.

---

## 1. Цвета (Material 3 colorScheme)

### Светлая тема
| Роль | HEX | Назначение |
|---|---|---|
| primary | `#2E5D43` | Хвойный — основные действия, активные элементы |
| onPrimary | `#FFFFFF` | Текст/иконки на primary |
| primaryContainer | `#B6E5C9` | Светлый зелёный фон (бейджи, чипы) |
| onPrimaryContainer | `#0A2417` | Текст на primaryContainer |
| secondary | `#AD5431` | Терракота — акцент, второстепенные CTA |
| onSecondary | `#FFFFFF` | Текст на secondary |
| secondaryContainer | `#FCDBC8` | Светлая терракота-подложка |
| onSecondaryContainer | `#3A1A0C` | Текст на secondaryContainer |
| tertiary | `#616E51` | Приглушённая олива (доп. акцент) |
| tertiaryContainer / on… | `#E8EFDD` / `#1B2412` | Светлая олива-подложка и текст на ней |
| background | `#F4F1E8` | Кремовый фон экрана |
| onBackground | `#21302A` | Основной текст |
| surface | `#FFFFFF` | Карточки, листы, поверхности |
| onSurface | `#21302A` | Текст на surface |
| surfaceVariant | `#E5E2D6` | Разделители, второстепенные поверхности |
| onSurfaceVariant | `#4C5A50` | Второстепенный текст, иконки |
| outline | `#7E877C` | Обводки, бордеры |
| outlineVariant | `#C9CEC3` | Тонкие разделители |
| error | `#B3261E` | Ошибки |
| onError | `#FFFFFF` | Текст на error |
| errorContainer / on… | `#FADCD6` / `#4A100B` | Подложка ошибки и текст на ней |
| surfaceContainerLowest | `#FFFFFF` | |
| surfaceContainerLow | `#FBF9F4` | Нижние листы |
| surfaceContainer | `#F8F6EF` | Меню |
| surfaceContainerHigh | `#F6F3EB` | Диалоги |
| surfaceContainerHighest | `#EEEADF` | Карточки без явного цвета — бежевые, чуть темнее фона экрана |
| surfaceBright / surfaceDim | `#FFFFFF` / `#DDD9CC` | |
| inverseSurface / inverseOnSurface / inversePrimary | `#36453D` / `#EDF2EA` / `#7FCFA0` | Снекбар |

### Тёмная тема
| Роль | HEX | Назначение |
|---|---|---|
| primary | `#7FCFA0` | Светлый хвойный (на тёмном фоне) |
| onPrimary | `#06311D` | |
| primaryContainer | `#1E4A34` | |
| onPrimaryContainer | `#9CEBC0` | |
| secondary | `#E8A07C` | Светлая терракота |
| onSecondary | `#4A2210` | |
| secondaryContainer | `#693924` | |
| onSecondaryContainer | `#FCDBC8` | |
| tertiary | `#AEBE96` | |
| tertiaryContainer / on… | `#3A452D` / `#DCE7CB` | |
| background | `#121A15` | |
| onBackground | `#E1E6DD` | |
| surface | `#1B271F` | |
| onSurface | `#E1E6DD` | |
| surfaceVariant | `#3F4A42` | |
| onSurfaceVariant | `#BFCABE` | |
| outline | `#899389` | |
| outlineVariant | `#3F4A42` | |
| error | `#F2B8B5` | |
| onError | `#601410` | |
| errorContainer / on… | `#7A2A22` / `#FADCD6` | |
| surfaceContainerLowest | `#0E1511` | |
| surfaceContainerLow | `#18221B` | |
| surfaceContainer | `#1D2921` | |
| surfaceContainerHigh | `#243128` | |
| surfaceContainerHighest | `#2C3A30` | |
| surfaceBright / surfaceDim | `#37463C` / `#121A15` | |
| inverseSurface / inverseOnSurface / inversePrimary | `#E1E6DD` / `#2C3A30` / `#2E5D43` | |

### Контраст
- Текст — не ниже **4,5:1** к своему фону, линии и метки графиков — не ниже **3:1**, в обеих темах. Проверяют `ThemeContrastTest` (`:core:designsystem`) и `pnpm check:theme-contrast` в вебе. Новая пара «текст — фон» → добавь её в тест.
- Терракоту (`secondary`) и оливу (`tertiary`) текстом пишем только на `surface` и `background`: на `surfaceVariant` и бежевой карточке контраста не хватает. То же для смысловых цветов ниже: их фон — `surface`, `background` или свой `…Container`.

### Статусы соревнования (семантика)
Единые цвета для `CompetitionStatus` (бейджи, чипы):
| Статус | Светлая | Тёмная | Смысл |
|---|---|---|---|
| Черновик / запланировано | `onSurfaceVariant` | `onSurfaceVariant` | нейтральный |
| Регистрация открыта | `primary` (зелёный) | `primary` | можно записаться |
| Регистрация закрыта | `tertiary` (олива) | `tertiary` | ждём старта |
| Идёт | `secondary` (терракота) | `secondary` | активно сейчас |
| Завершено, в архиве | `finishedStatus` `#646C63` | `#97A097` | в прошлом |

### Цвета по смыслу
`semanticColors()` (`colors/SemanticColors.kt`). Цвет — для текста, иконок и рамок; контейнер — непрозрачный фон строки или карточки. Цвет никогда не единственный признак: рядом слово, знак или место.
| Роль | Светлая | Контейнер | Тёмная | Контейнер | Где |
|---|---|---|---|---|---|
| firstPlace | `#8E6708` | `#FFF7CC` | `#D79D0D` | `#3B401B` | первое место в результатах |
| warning | `#BB4200` | `#FFE8C7` | `#FF7C35` | `#3F391A` | КП не по порядку, отметки на чипе перед стартом |
| extraPunch | `#846B00` | `#FFFACE` | `#CDA600` | `#3B4223` | лишняя или повторная отметка |
| missedPunch | `#B3261E` | `#FCE8E5` | `#F2B8B5` | `#4B2A25` | пропущенный КП |
| success | `#2E7C32` | `#E4F3E5` | `#42B348` | `#223B26` | чип чист, номер записан, в коридоре |
| scan | `#0A70C1` | `#E9F4FE` | `#299AF3` | `#1C3234` | кнопка «Сканировать» на пульте |
| live / onLive | `#E32C27` / `#FFFFFF` | — | как в светлой | — | плашка LIVE |
| медали: gold / silver / bronze / onMedal | `#E0B00A` / `#A9B0B8` / `#C5824A` / `#2A2A2A` | — | как в светлой | — | места 1–3 в рейтинге |

В вебе — `--les-finished-status`, `--les-medal-*`, `--les-on-medal`; остальных ролей там нет, потому что нет таких экранов.

### Цвета данных
- **Графики, зоны пульса, виды спорта, фазы сезона, форма** — `chartColors()` (`colors/ChartColors.kt`), свой набор для каждой темы. В вебе те же HEX — `--les-chart-*`; для canvas их читает `useChartColors` (`src/lib/chartColors.ts`). Текстом эти цвета не пишем; для числа пульса есть `heartRateZoneTexts`.
- **Карта** — `MapColors` (`colors/MapColors.kt`): один набор на обе темы, потому что карта под линиями всегда светлая.

Новый цвет на экране — роль из этих наборов, а не `Color(0x…)` по месту.

### Шкала выполнения плана (дневник, этап 4д)
`PlanComplianceColors` (`colors/PlanComplianceColors.kt`), в вебе — `--les-compliance-*` (`src/index.css`). Текст этими цветами — ≥ 4,5:1 на surface / background / surfaceVariant, полоски — ≥ 3:1 и на primaryContainer. Рядом с цветом всегда процент или подпись.
| Уровень | Светлая | Тёмная | Смысл |
|---|---|---|---|
| green | `#256B2B` | `#81C784` | 80–120 % цели |
| yellow | `#7A5800` | `#E6C25A` | 50–80 % или 120–150 % |
| orange | `#B23C0A` | `#FF9E6B` | < 50 % или > 150 % |
| missed | `#B71C1C` | `#FF8A80` | контур пропущенной без причины |
| skipped | `#7E877C` | `#899389` | контур пропущенной с причиной (= outline) |

---

## 2. Типографика
База — стандартная Material 3 type scale, шрифт системный (`FontFamily.Default`).
Акценты по весам:
- `headlineSmall` / `titleLarge` — **Bold**, заголовки экранов и карточек
- `titleMedium` — **SemiBold**, подзаголовки
- `bodyLarge` / `bodyMedium` — Normal, основной текст
- `bodySmall` — мета-информация (дата, место)
- `labelLarge` — Medium, кнопки и ссылки-действия
- `labelMedium` / `labelSmall` — Medium, бейджи и подписи

### Числа
`theme/NumberTextStyles.kt`:
- `TextStyle.tabularNumbers()` — цифры одинаковой ширины (`tnum`): время, сплиты, места, очки, стартовые номера. Столбик стоит ровно, бегущее время не дёргается.
- `TextStyle.accentNumber()` — крупное главное число экрана (отсчёт, секундомер, пульс): то же плюс Bold без разрядки. Размер — от стиля или параметром.
- В вебе — класс `tabular-nums`.

---

## 3. Отступы (8pt-ритм)
Используем существующий `Dimens` (значения в dp):
- `SIZE_QUARTER` = 4 — микро-зазоры (иконка↔текст)
- `SIZE_HALF` = 8 — между карточками, мелкие отступы
- `SIZE_HALFER` = 12 — внутренние зазоры
- `SIZE_BASE` = 16 — стандартный padding контента/карточек
- `SIZE_BASE_HALF` = 24 — секции
- `SIZE_DOUBLE` = 32 — крупные блоки, пустые состояния

Не отступы: `ELEVATION_CARD` = 2 — тень карточки, `STROKE_THIN` = 1 — толщина тонкой рамки.

---

## 4. Формы
Используем существующий `shapes` (`theme/Shapes.kt`):
- extraSmall 4 · small 8 · medium 12 · **large 16**
- Карточки и крупные поверхности — `large` (16dp)
- Кнопки/поля — `small`/`medium`
- `shapes` передаётся в `MaterialTheme(...)`, поэтому формы компонентов берутся из темы.

---

## 5. Компоненты (спецификации)
Все — в `core/designsystem/.../components/`. Новый экран собираем из них, а не из «голых» Material-виджетов. Старые экраны переводим, когда работаем над ними.

- **Кнопка**: `DSButton`. Высота **от 56dp** (`COMPACT` — от 48dp), скругление 12dp; растёт вместе со шрифтом, поэтому `Modifier.height` ей не задаём. Один экран — одна основная кнопка.

  | Стиль | Вид | Когда |
  |---|---|---|
  | `PRIMARY` | заливка `primary` | главное действие экрана |
  | `SECONDARY` | контур, текст `primary` | остальные действия |
  | `DANGER` | заливка `error` | подтвердить необратимое |
  | `DANGER_OUTLINED` | контур, текст `error` | вход в опасное действие: «Выйти», «Удалить» |
  | `TEXT` | без рамки | действие внутри строки: «Повторить», «Засчитать» |

- **Карточка**: `DSCard` — во всю ширину, радиус 16dp, padding 16dp. `DEFAULT` — `surface` с тенью 2dp, `OUTLINED` — рамка без тени, `ACCENT` — `primaryContainer`, самое важное на экране.
- **Чип статуса**: `DSStatusChip`. Для соревнования — готовый `CompetitionStatusChip` (`core/ui`), он знает цвет и подпись статуса.
- **Строка перехода**: `DSNavigationRow` в общей `DSCard`, между строками — `DSRowDivider`. Одиночный переход — `DSNavigationCard`.
- **Пустое состояние**: `DSEmptyState` — чего нет и что сделать; кнопка следующего шага, если он есть.
- **Ошибка загрузки**: `DSErrorState` на весь экран, `DSErrorRow` под уже показанным списком. «Повторить» есть всегда.
- **Подтверждение**: `DSConfirmSheet` — нижняя шторка, а не диалог по центру. Заголовок — вопрос, кнопка — глагол («Удалить», а не «Да»), необратимое — красным.
- **Нижняя шторка**: `DSBottomDialog`. Если нужен сам `ModalBottomSheet`, всегда передавай ему `Modifier.belowStatusBar()`: без него высокая шторка качается. Длинное содержимое — с `verticalScroll`.
- **Несохранённые правки**: на экране-редакторе — `DSUnsavedChangesGuard`, правки определяет `hasUnsavedChanges` в состоянии.
- **Аватар**: `DSAvatar` — фото, без него инициалы, без имени — силуэт. Инициалы: первая буква имени и фамилии; если заполнено одно поле — первые буквы двух его слов. Правило одно с вебом (`src/lib/initials.ts`).
- **Номер в кружке**: `DSNumberBadge` — стартовый номер, место. Длинный номер растягивает кружок в капсулу и никогда не обрезается.
- **Таблица сплитов**: `DSSplitsTable` — краткая для участника, полная (`isFull`) для организатора.
- **Шапка**: `DSTopBar(title, subtitle, actions)` на каждом экране, кроме корневых экранов вкладок. `title` — название экрана (`screen_*` в `core/resources`), `subtitle` — название соревнования. Высота от 64dp, растёт вместе со шрифтом. Стрелка равна системной «назад»: своё поведение — через `BackHandler`, отдельного обработчика у неё нет. Поверх карты на весь экран — `FilledIconButton` со стрелкой.
- **Иконка-кнопка на подложке**: `DSRoundIconButton`. Кружок 24–40dp, область нажатия всегда 48dp.
- Поля и текст — `DSTextInput`, `DSText`.

### Таблицы
- Ширина колонки — по самому длинному значению (`rememberColumnWidth`), а не числом dp. Числа и заголовки не переносятся.
- Горизонтальной прокрутки нет. Не хватает места — второстепенные колонки уходят мелкой строкой под основную.
- Подсветка строки идёт до краёв таблицы; рядом с цветом — слово или легенда.

### Preview
`@DSPreviews` — светлая тема, тёмная и `fontScale = 1.5` на ширине 360dp. Содержимое — в `DSPreviewTheme`, иначе будут стандартные цвета Material.

### Иконки по смыслу
Одно действие — одна иконка на всех экранах. Файлы — `core/resources/src/main/res/drawable/`.

| Смысл | Иконка |
|---|---|
| Считать чип, ожидание чипа | `ic_contactless_24px` |
| Очистить чип | `ic_eraser_24px` (корзина — только удаление) |
| Рейтинг, результаты | `ic_trophy_24px` |
| Заявки на вступление | `ic_person_add_24px` |
| Уведомления | `ic_notifications_24px` |
| Часовой пояс | `ic_language_24px` |
| Переход внутрь | `ic_chevron_forward_24px` |
| Правка / удаление | `edit` / `delete` |
| Место на местности | `ic_location_on_24px` (не для пустых состояний и переходов) |
| Карта | `map_24dp` |
| Пустой список людей / времени / жеребьёвки | `ic_groups_24px` / `ic_schedule_24px` / `ic_shuffle_24px` |

### Доступность
- Область нажатия — не меньше 48dp. `Modifier.size` меньше 48dp на самой кнопке сжимает и область: уменьшай содержимое, а не кнопку.
- `contentDescription` — на русском, из `core/resources` (`cd_*`), и говорит, что произойдёт: «Удалить дистанцию», а не «Корзина». Иконка рядом с видимой подписью — `null`.
- Символ вместо иконки («↑», «+») — `clearAndSetSemantics` с описанием.
- У блоков с текстом — `heightIn(min = …)`, а не `height(…)`. На новый экран и компонент — `@DSPreviews`.

---

## 6. Где живут токены
- **Android**: цветовые схемы — в `core/designsystem` (а не в `app/ui/theme`); `app` их потребляет. `Dimens`, `Shapes` — уже здесь.
- **Web** (`competra-web-ts`): `src/index.css` — те же HEX в CSS-переменных `--les-*`, светлая и тёмная темы. Ролей `surfaceContainer*` там нет.
- При изменении любого токена — обнови обе стороны и этот документ.
