# Skill: конвенции аналитических событий

Справочник по именованию и структуре событий в `AnalyticsEvent` / `AnalyticsScreen`. На этот файл ссылается [workflows/analytics.md](../workflows/analytics.md).

Все события идут в Яндекс AppMetrica через [`AppMetricaAnalyticsTracker`](../../core/analytics/src/main/java/com/competra/analytics/AppMetricaAnalyticsTracker.kt). Словарь событий — [`AnalyticsEvent.kt`](../../core/analytics/src/main/java/com/competra/analytics/AnalyticsEvent.kt), словарь экранов — [`AnalyticsScreen.kt`](../../core/analytics/src/main/java/com/competra/analytics/AnalyticsScreen.kt).

## Имена событий

- `snake_case`, латиница, без префикса проекта.
- Формат: `<domain>_<action>` или `<domain>_<entity>_<state>`.
  - `<domain>` — `auth`, `event`, `nfc`, `profile`, `create_competition`, `participant`, `results`, ...
  - `<action>` / `<state>` — `opened`, `clicked`, `submitted`, `viewed`, `applied`, `success`, `failed`, `attempted`, `started`, `finished`.
- Имя должно читаться как «что произошло», а не «что я нажал». `event_register_clicked` (что произошло: клик по регистрации), не `click_register_button` (что я нажал).

### Примеры из текущего кода

| Имя | Когда | Файл |
|---|---|---|
| `event_opened` | Открыта карточка соревнования | `EventsViewModel.kt` |
| `event_register_clicked` | Нажата кнопка «зарегистрироваться» | `EventDetailsViewModel.kt`, `EventParticipantGroupViewModel.kt` |
| `event_registered` | Регистрация на соревнование прошла (`team_source`: club_team / club / protocol / custom / none) | `EventDetailsViewModel.kt`, `EventParticipantGroupViewModel.kt` |
| `event_registration_cancelled` | Регистрация отменена: пользователь подтвердил, сервер ответил успехом (`event_id`) | `EventDetailsViewModel.kt`, `EventParticipantGroupViewModel.kt` |
| `club_join_hint_clicked` | Нажата подсказка «такой клуб есть в Competra» под полем команды | `EventDetailsViewModel.kt`, `EventParticipantGroupViewModel.kt` |
| `center_login_clicked` | Нажата кнопка «Войти» на вкладке «Центр» | `CenterViewModel.kt` |
| `auth_login_requested` | Запрошен код авторизации | `AuthViewModel.kt` |
| `auth_login_failed` | Авторизация не удалась | `AuthCodeViewModel.kt` |
| `nfc_chip_read_attempted` | Зафиксирована попытка чтения чипа | `OrientReadCardViewModel.kt` |
| `nfc_chip_written` | На экране «Станции и чипы» чип очищен или записан номер (`operation`: clear / write_number; `batch`: подряд или разово) | `StationToolsViewModel.kt` |
| `create_competition_step_completed` | Пользователь закончил один из шагов мастера | `OrienteeringCreatorViewModel.kt` |
| `create_competition_courses_imported` | В мастере импортированы дистанции из IOF XML (`courses_count`) | `OrienteeringCreatorViewModel.kt`, web `CreateCompetitionPage.tsx` |
| `create_competition_standard_groups_added` | В мастере добавлены стандартные группы (`groups_count`) | `OrienteeringCreatorViewModel.kt`, web `CreateCompetitionPage.tsx` |
| `create_competition_finished` | Мастер создания прошёл до конца (`format`: forward / marking / by_choice_score / by_choice_min_controls; `team_scoring`: none / groups / both; `is_finish_registration`; `mixed_format` — есть дистанция с форматом, отличным от формата соревнования; `discipline`: classic / labyrinth; `runs_count` — число заходов, 0 без заходов; `chip_reuse`; `mispunch_policy`: disqualify / penalty) | `OrienteeringCreatorViewModel.kt` |
| `team_standings_opened` | Открыт командный зачёт в результатах (`competition_id`) | `OrienteeringCompetitionResultsViewModel.kt`, `EventResultsViewModel.kt` |
| `participant_added` | Организатор добавил участника в диалоге «Новый участник» (`method`: manual / history — из подсказки по прошлым соревнованиям; `out_of_competition`: участник добавлен вне конкурса) | `ParticipantListViewModel.kt`, `OrientReadCardViewModel.kt`, web `ParticipantEditorDialog.tsx` |
| `participant_out_of_competition_changed` | Организатор поставил или снял отметку «Вне конкурса» у существующего участника (`enabled`: true / false; `source`: participant_list / finish_read) | `ParticipantListViewModel.kt`, `OrientReadCardViewModel.kt`, web `ParticipantEditorDialog.tsx` |
| `participants_bulk_added` | Организатор добавил в группу сразу несколько людей из прошлых соревнований (`participants_count`) | `ParticipantListViewModel.kt` |
| `participant_drawn` | Прошла жеребьёвка (`is_redraw`: true — повторная, false — первая) | `DrawViewModel.kt` |
| `participant_dns_marked` | Участник отмечен «Не стартовал» | `ParticipantListViewModel.kt` |
| `finish_read_assigned` | «Регистрация на финише»: считывание незнакомого чипа привязано к участнику (`target`: new_participant / existing_participant; `source`: on_read / queue) | `OrientReadCardViewModel.kt` |
| `result_status_changed_manually` | «Регистрация на финише»: организатор вручную снял или засчитал результат (`status`: finished / dsq) | `OrientReadCardViewModel.kt` |
| `finish_participant_edited` | «Регистрация на финише»: организатор исправил участника на экране считывания (`group_changed`: true / false) | `OrientReadCardViewModel.kt` |
| `chip_issued` | «Переиспользовать чипы»: чип привязан к участнику (`where`: start — выдача на старте / finish — привязка при считывании / manual — перепривязка в «Выданных чипах»; `reassigned` — чип был у другого участника). Номер чипа и ФИО не передаём | `ChipIssueViewModel.kt`, `OrientReadCardViewModel.kt`, `IssuedChipsViewModel.kt` |
| `chip_released` | Чип освобождён (`reason`: read — результат сохранён / manual — «Освободить» или «Отвязать») | `OrientReadCardViewModel.kt`, `IssuedChipsViewModel.kt` |
| `chip_reread_detected` | Чип считан повторно — показан сохранённый результат, новый не создан | `OrientReadCardViewModel.kt` |
| `chip_not_cleared_warning` | На чипе остались отметки предыдущего участника (`where`: start — подсказка при выдаче / finish — отметки отброшены при считывании) | `ChipIssueViewModel.kt`, `OrientReadCardViewModel.kt` |
| `labyrinth_run_switched` | Организатор сменил заход вручную (`source`: read — на экране считывания / issue — на экране выдачи) | `OrientReadCardViewModel.kt`, `ChipIssueViewModel.kt` |
| `finish_chip_unlinked` | «Регистрация на финише»: организатор отвязал чип — считывание вернулось в неразобранные (`participant_deleted`: true / false) | `OrientReadCardViewModel.kt` |
| `diary_sensor_search_started` | «Мой пульсометр»: нажато «Найти пульсометр» / «Заменить» | `SensorsViewModel.kt` |
| `diary_sensor_paired` | Пульсометр сохранён (`sensor_type`: heart_rate; `manufacturer`: polar / garmin / wahoo / coospo / magene / other; `is_replacement`) | `SensorsViewModel.kt` |
| `diary_sensor_pair_failed` | Поиск или тестовое подключение не удались (`reason`: bluetooth_off / no_permission / not_found / connection_failed) | `SensorsViewModel.kt` |
| `diary_sensor_removed` | Пульсометр удалён (`sensor_type`) | `SensorsViewModel.kt` |
| `diary_sensor_disconnected` | Один раз в конце тренировки, если связь с датчиком рвалась (`disconnects_count`) | `WorkoutTrackingService.kt` |
| `diary_workout_type_selected` | «Какая тренировка?»: выбрана плитка, для ориентирования — вариант в шторке (`sport_type`: running / cycling / skiing / orienteering; `training_kind`: regular / azimuth) | `WorkoutTypePickerViewModel.kt` |
| `diary_workout_saved` | Сохранена тренировка: редактор и завершение live-трекинга (`sport_type`: running / cycling / skiing / orienteering / strength / walking_hiking / other, `status`, `is_new`, `has_heart_rate`) | `WorkoutEditorViewModel.kt`, `WorkoutTrackingService.kt`, web `WorkoutEditorPage.tsx` |
| `diary_planned_session_saved` | Сохранена плановая тренировка (`sport_type`, `workout_type`: easy / long / tempo / intervals / technique / strength / recovery / race / other, `is_new`, `has_target_intensity`, `source`: calendar_day / editor); текст задания не передаётся | `PlannedSessionEditorViewModel.kt`, web `PlannedSessionEditorPage.tsx` |
| `diary_planned_session_started` | «Начать» на карточке плановой (`sport_type`, `workout_type`) | `DiaryListViewModel.kt` |
| `diary_workout_linked_to_plan` | Тренировка привязана к плановой (`source`: started_from_plan — сохранена live-тренировка, начатая с плана, или «Записать»; save_prompt — «Да» на вопрос после сохранения; detail — «Привязать к плану» в карточке; import — «Это тренировка по плану?» на экране проверки импорта файла) | `WorkoutTrackingService.kt`, `WorkoutEditorViewModel.kt`, `DiaryListViewModel.kt`, `WorkoutDetailViewModel.kt`, `WorkoutImportViewModel.kt`, web `WorkoutEditorPage.tsx`, `WorkoutDetailPage.tsx`, `DiaryImportPage.tsx` |
| `diary_workout_rpe_set` | Поставлен RPE (`rpe` 1–10 — субъективная оценка, не данные о здоровье; `source`: after_save — шторка после live-тренировки, editor — редактор или карточка тренировки; import — экран проверки импорта файла) | `DiaryListViewModel.kt`, `WorkoutEditorViewModel.kt`, `WorkoutDetailViewModel.kt`, `WorkoutImportViewModel.kt`, web `WorkoutEditorPage.tsx`, `WorkoutDetailPage.tsx`, `DiaryImportPage.tsx` |
| `diary_race_workout_rpe_prompted` | Показана шторка «Как тяжело было на старте «…»?» для тренировки-старта, которую сервер создал из результатов соревнования (один раз на тренировку; оценка уходит `diary_workout_rpe_set`, `source`: after_save) | `DiaryListViewModel.kt` |
| `diary_form_opened` | Открыта «Форма» — CTL / ATL / TSB (`history_days`: <42 / 42-180 / >180 — длина истории тренировок); значения формы не передаются. Экран — `diary_form` | `FormViewModel.kt`, web `DiaryFormPage.tsx` |
| `diary_season_saved` | Сохранён сезон (`is_new`). Экран «Сезон» — `diary_season` | `SeasonViewModel.kt`, web `DiarySeasonPage.tsx` |
| `diary_block_saved` | Сохранён блок плана (`phase`: base / build / peak / race / recovery / transition; `weeks_count`; `has_target_volume`; `has_zone_target`; `is_new`); название и заметки не передаются. Экран — `diary_block_editor` | `BlockEditorViewModel.kt`, web `BlockEditorDialog.tsx` |
| `diary_planned_session_skipped` | «Пропущу…» на карточке плановой (`reason`: illness / injury / fatigue / weather / work / family / other); заметка не передаётся | `DiaryListViewModel.kt`, web `PlanViews.tsx` |
| `diary_week_copied` | Скопирована неделя плана (`mode`: replace / append; `sessions_count` — сколько плановых создано) | `DiaryListViewModel.kt`, web `WeekPlanDialogs.tsx` |
| `diary_template_applied` | Применён шаблон недели (`target`: week / block; `sessions_count`) | `DiaryListViewModel.kt`, `BlockEditorViewModel.kt`, web `WeekPlanDialogs.tsx`, `BlockEditorDialog.tsx` |
| `diary_workout_imported` | Сохранена тренировка из файла FIT / GPX / TCX — новая или заменой трека и пульса у дубля, по событию на тренировку мультиспорта (`format`: fit / gpx / tcx; `source_app`: garmin / polar / suunto / coros / wahoo / strava / other — только если производитель есть в файле; `is_duplicate_replace`; `has_heart_rate`). Трек, пульс и время не передаются. Экран — `diary_import` | `WorkoutImportViewModel.kt`, web `DiaryImportPage.tsx` |
| `diary_view_mode_changed` | В «Дневнике» переключено «Список \| Календарь» (`mode`: list / calendar); экран `diary_calendar` шлётся тут же при переходе в календарь | `DiaryListViewModel.kt`, web `DiaryPage.tsx` |
| `diary_stats_period_changed` | В «Статистике» выбран период (`period`: week / month / year); листание стрелками события не шлёт | `StatsViewModel.kt`, web `DiaryStatsPage.tsx` |
| `diary_azimuth_course_created` | Тренировка азимута: сохранена тренировочная дистанция (`source`: competition_distance / manual / web_import / iof_import; `points_count`; `has_map`) | `AzimuthCourseEditorViewModel.kt`, `TrainOnDistanceLauncher.kt` |
| `diary_azimuth_started` | Тренировка азимута: нажато «Начать» (`mode`: blind / corridor / coach; `corridor_m`; `legs_count`; `cue_channel`: sound / vibration / voice) | `AzimuthSetupViewModel.kt` |
| `diary_azimuth_finished` | Тренировка азимута сохранена — вручную или после финиша (`mode`, `legs_total`, `legs_completed`, `legs_skipped`, `has_poor_gps`). Координаты, промахи и отклонения не передаются | `WorkoutTrackingService.kt` |
| `diary_device_connected` | «Часы и сервисы»: канал подключён (`provider`: health_connect / polar). Экраны — `diary_device_connections`, `diary_device_consent` | `HealthConnectSyncRunner.kt` |
| `diary_device_disconnected` | Канал отключён (`provider`; `by`: user / provider — отозван у производителя) | `HealthConnectSyncRunner.kt` |
| `diary_device_sync_finished` | Синхронизация канала принесла новые тренировки (`provider`; `workouts_count`: 1 / 2-5 / >5; `source_app`: garmin / polar / samsung / other). Содержимое тренировок не передаётся | `HealthConnectSyncRunner.kt` |
| `diary_device_sync_failed` | Синхронизация канала не прошла — один раз на смену причины (`provider`; `reason`: no_permission / route_consent / token_revoked / network / parse_error) | `HealthConnectSyncRunner.kt` |
| `diary_device_workouts_merged` | «Объединить» тренировку телефона с тренировкой с часов (`provider`) | `WorkoutDetailViewModel.kt` |
| `profile_heart_rate_saved` | В профиле сохранены изменённые ЧСС макс / покоя (`has_max_heart_rate`, `has_resting_heart_rate`); значения пульса не передаются | `ProfileEditorViewModel.kt`, web `ProfileEditorPage.tsx` |

### Анти-паттерны

- ❌ `OnRegisterClick`, `RegisterClick` — это имя `Action`, не события. Имя события — `<domain>_<action>` в `snake_case`.
- ❌ `clickRegister`, `screenEvents` — camelCase.
- ❌ `competra_event_opened` — префикс проекта избыточен.
- ❌ `event_opened_v2` — версии не в имени; меняется набор параметров → новое имя или просто дополнение к параметрам.

## Имена экранов

- `snake_case`, формат `<area>_<screen>`: `events_list`, `event_details`, `profile_home`, `auth_code`, `nfc_read_card`, `create_competition_common`.
- Имя задаётся в `AnalyticsScreen.screenName` (см. [`AnalyticsScreen.kt`](../../core/analytics/src/main/java/com/competra/analytics/AnalyticsScreen.kt)).
- `<area>` совпадает с feature-модулем или функциональной зоной: `events`, `event`, `center`, `profile`, `auth`, `nfc`, `participant`.

## Параметры событий

- Ключи — `snake_case`.
- **Категориальные значения** — через enum внутри `AnalyticsEvent`, не строковые литералы. Это даёт компайл-тайм проверку и единый список значений.
  - Образцы: `AnalyticsEvent.EventSource`, `AuthFailureReason`, `NfcCardType`, `CreateCompetitionStep`, `ParticipantAddMethod`.
  - В `params` enum конвертируется в строку через `.name.lowercase()`.
- **Числовые ID** — `event_id`, `competition_id`, `participant_id`, тип `Long`.
- **Счётчики** — `participants_count`, `kinds_count` (тип `Int`).
- **Boolean-флаги** — формат `has_<something>` или `is_<something>`: `has_date_from`, `is_authorized`.
- **Free-form строка** допустима только когда категорий слишком много (например, `reason: String` в `NfcChipReadFailed`). Если категорий конечно много — делать enum.

## Что НЕЛЬЗЯ передавать в параметрах

- **PII в открытом виде:**
  - email → только домен (`email_domain`), см. `AnalyticsEvent.AuthLoginRequested`.
  - телефон, ФИО, дата рождения — не передавать.
  - точные GPS-координаты пользователя.
- **Секреты:** токены, ключи, chip UID (это идентификатор оборудования участника — приватные данные).
- **Сообщения серверных ошибок:** могут содержать PII или внутренние детали API. Передавать категорию (`reason: invalid_code`), не текст.

User ID — отдельный канал через `AnalyticsTracker.setUserId(userId)`, не параметр события.

## Структура кейса `AnalyticsEvent`

`AnalyticsEvent` — `sealed class` с двумя аргументами в primary: `eventName: String` и `params: Map<String, Any?>`.

### Событие без параметров

```kotlin
data object AuthCodeSubmitted : AnalyticsEvent("auth_code_submitted")
```

### Событие с параметрами

```kotlin
class EventOpened(eventId: Long, source: EventSource) : AnalyticsEvent(
    "event_opened",
    mapOf("event_id" to eventId, "source" to source.name.lowercase()),
)
```

Правила:
- Если событие принимает доменные значения → используем enum, в `params` мапим в `.name.lowercase()`.
- Если параметров два и больше → `class` с явным конструктором; параметры в `mapOf` собираем вручную.
- Если параметров нет → `data object`.

### Когда параметров много / они меняются

Если хочется передать «всё подряд» (как в `EventFilterApplied(filters: Map<...>)`) — лучше принять `Map<String, Any?>` или собрать его в маленьком private-расширении. Не плодить 10 параметров в конструкторе.

## Чек-лист перед коммитом нового события

- [ ] Имя в `snake_case`, формат `<domain>_<action>`.
- [ ] Категориальные значения вынесены в enum.
- [ ] PII не уходит в параметры.
- [ ] Если событие про конкретную сущность (соревнование, участник) — есть параметр-ID.
- [ ] Если есть `state` (success/failed) — он отдельным значением или отдельным событием, а не в имени с suffix-ом версии.
