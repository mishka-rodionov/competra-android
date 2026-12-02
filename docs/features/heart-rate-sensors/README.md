# Пульсометр в «Дневнике тренировок»

Спека и решения — [docs/specs/heart-rate-sensors.md](../../specs/heart-rate-sensors.md). Здесь — что сделано в этапе 1.

## Зачем

Спортсмен подключает свой BLE-пульсометр (Polar H10, Garmin HRM, Wahoo TICKR, Coospo, Magene, часы в режиме трансляции пульса) и видит пульс во время тренировки, а после неё — разбор по пульсовым зонам на телефоне и на сайте. Работает со стандартным Bluetooth Heart Rate Service `0x180D`, без SDK производителей, во всех флейворах (`gplay`, `rustore`, `huawei`). Это первый шаг направления «внешние датчики»: модуль `:core:sensors` рассчитан и на другие типы датчиков.

## Как пользоваться

### Android

1. **«Мой пульсометр».** На вкладке «Дневник» — иконка сердца справа от заголовка «Тренировочный дневник» (или нажатие на плашку пульса на экране тренировки).
   - «Найти пульсометр» (если пульсометр уже сохранён — «Заменить пульсометр»). При первом поиске приложение просит разрешение Bluetooth (Android 12+: «Устройства поблизости»; Android 8–11 — геолокация, она уже выдана приложению). Если Bluetooth выключен — сообщение «Bluetooth выключен» и кнопка «Включить Bluetooth».
   - Поиск идёт до 20 секунд, найденные датчики — списком с силой сигнала. Касание датчика — тестовое подключение: живой пульс крупным числом, производитель и батарея, подсказка смочить электроды.
   - «Сохранить». При первом сохранении — согласие: «Данные пульса сохраняются в вашей тренировке и синхронизируются с аккаунтом. Их видите только вы». Без согласия датчик не сохраняется.
   - Сохранённый пульсометр — карточка с именем, производителем, батареей и кнопкой «Удалить». Пульсометр один: сохранение нового заменяет старый.
   - Пока экран открыт, приложение само подключается к сохранённому пульсометру и показывает на карточке живой пульс крупным числом «72 уд/мин» (и свежую батарею); пока числа нет — «Подключение…», «Ожидание пульса…», «Нет контакта — смочите электроды», «Нет связи, повтор через 5 с». Так можно проверить, что надетый датчик работает, без старта тренировки. Уход с экрана или сворачивание приложения отключает датчик; на время поиска и тестового подключения связь тоже снимается. Во время тренировки второе подключение не открывается — на карточке пульс из тренировки с подписью «Идёт тренировка — пульс с её подключения».
2. **Тренировка.** «Начать тренировку» → приложение само подключается к сохранённому пульсометру (старт тренировки подключения не ждёт). Под карточкой времени и дистанции — плашка пульса: число в цвете зоны и «уд/мин • Z3»; пока данных нет — «Подключение…», «Нет контакта — смочите электроды», «Нет связи, повтор через 10 с», «Bluetooth выключен», «Нет разрешения Bluetooth». В уведомлении: «5,2 км • 31 мин • ♥ 152». Без сохранённого пульсометра плашки нет.
3. **Детали тренировки.** «Средний пульс» и «Максимальный пульс» в сводке; блок «Пульс» — график с цветными полосами зон, «Время в зонах» (полосы, минуты и проценты), «Настроить зоны» → редактор профиля.
4. **Трек.** «Посмотреть трек» → у тренировки с пульсом внизу переключатель «Скорость» / «Пульс» и легенда (градиент «медленнее — быстрее», цвета зон Z1–Z5 или шкала от минимального до максимального пульса). Экспорт GPX (кнопка «Поделиться») пишет пульс в каждую точку.
5. **Профиль.** «Редактирование профиля» → блок «Пульсовые зоны»: «ЧСС макс» и «ЧСС покоя» (оба необязательны) и предпросмотр границ пяти зон.

### Web (competra.ru)

- **Дневник → тренировка** (`/diary/:id`): «Средний пульс», «Максимальный пульс», блок «Пульс» с графиком и «Временем в зонах», ссылка «Настроить зоны» → `/profile/edit`.
- **Трек** (`/diary/:id/track`): у тренировки с пульсом — кнопки «Скорость» / «Пульс» и легенда.
- **Профиль → Редактирование** (`/profile/edit`): «ЧСС макс», «ЧСС покоя», предпросмотр зон.
- Подключения к датчику в вебе нет — пульс приходит только из Android-тренировок.

## Правила и граничные случаи

- **Пульсовые зоны** — 5 зон с границами 50–60–70–80–90–100 % от ЧСС макс. Задана ЧСС покоя — по резерву (Карвонен): `покой + p × (макс − покой)`. ЧСС макс не задана — оценка по дате рождения `208 − 0,7 × возраст` с подписью «Оценка по возрасту: 181». Нет ни ЧСС макс, ни даты рождения — зоны не показываются, только график. Границы округляются половиной вверх целочисленно, возраст — полных лет по UTC-датам; Android и web дают одинаковые числа.
- Зоны в разборе считаются по **текущим** значениям профиля, а не по значениям на момент тренировки.
- **Время в зонах:** каждый отсчёт длится до следующего, но не больше 5 с (обрыв связи и пауза не засчитываются), последний — 1 с. Пульс ниже первой зоны — строка «Ниже Z1» (если такое время было).
- **Запись:** не чаще одного отсчёта в секунду (последний за секунду), время отсчёта — часы телефона, как у точек трека. Отсчёты без контакта с кожей и пульс вне 25–240 уд/мин не пишутся. На паузе связь держится, пульс на экране обновляется, но в тренировку не попадает. Без GPS-фиксов (зал, дорожка) пульс всё равно пишется.
- **Чек-пойнт** раз в 30 с сохраняет пульс вместе с треком — при убийстве сервиса теряются только последние секунды.
- **Обрыв связи:** `gatt.close()` и переподключение с паузами 2 → 5 → 10 → 30 с, дальше каждые 30 с до конца тренировки. Bluetooth выключен или нет разрешения — повторная проверка каждые 5 с.
- **Polar H10 и другие ремни:** у H10 два BLE-канала; если оба заняты (часы + Polar Flow), тестовое подключение через 20 с сообщает «Не удалось подключиться» с подсказкой отключить одно из устройств. Без контакта с кожей ремень засыпает — переподключение подхватит его после надевания.
- **Без разрешения Bluetooth** сервис тренировки стартует только с типом `location`, как раньше; с разрешением и сохранённым пульсометром — `location|connectedDevice`.
- **Сохранённый пульсометр** хранится только на телефоне (адрес Bluetooth вне его смысла не имеет) и не синхронизируется.
- **Редактирование тренировки** (Android и web) сохраняет пульс как был. Заодно исправлено: правка тренировки на Android раньше теряла серверный id и трек (синк создавал дубль на сервере).
- **ЧСС в профиле:** 30–250 уд/мин, покоя < макс — проверка в клиенте и на сервере (HTTP 400 с текстом ошибки).
- **GPX:** пульс в расширении Garmin TrackPointExtension (`<extensions><gpxtpx:TrackPointExtension><gpxtpx:hr>152</gpxtpx:hr>…`), точке — ближайший по времени отсчёт не дальше 5 с. Без пульса GPX прежний.
- **Конфиденциальность:** пульс — данные о здоровье (особая категория по 152-ФЗ). Согласие при первом сохранении пульсометра; пульс тренировки и ЧСС профиля видит только владелец (в публичных ответах сервера их нет); пункт в политике конфиденциальности (competra.ru, раздел 2).

## Как устроено

### Формат пульса

`HeartRateCodec`: отсчёты через `;`, поля `tOffsetSec:bpm`, смещение в секундах от `startedAt` тренировки, одинаковые подряд значения не сжимаются (≈ 30 КБ на час). Агрегаты — среднее арифметическое отсчётов (округление) и максимум. Три копии, правятся вместе:

- Android — `domain/src/main/java/com/competra/domain/diary/HeartRateCodec.kt`;
- eSport — `eSport/src/main/kotlin/domain/diary/HeartRateCodec.kt`;
- web — `src/lib/heartRate.ts`.

### Bluetooth (Android, `:core:sensors`)

| Файл | Что |
|---|---|
| `core/sensors/.../HeartRateMeasurementParser.kt` | Разбор `0x2A37`: uint8/uint16, контакт (биты 1–2), Energy Expended (бит 3, сдвиг смещения), RR в 1/1024 с (бит 4) |
| `core/sensors/.../ble/BleScanner.kt` | `BluetoothLeScanner`, `ScanFilter` по `0x180D`, `SCAN_MODE_LOW_LATENCY`, 20 с |
| `core/sensors/.../ble/BleGattSession.kt` | Одна GATT-сессия: `connectGatt(autoConnect=false, TRANSPORT_LE)` → `discoverServices()` → чтение производителя (`0x2A29`) и батареи (`0x2A19`) → запись CCCD (`0x2902`). Очередь операций (`Mutex`, по одной, таймаут 5 с), колбэки Binder → `callbackFlow` |
| `core/sensors/.../ble/BleSensorHub.kt` | `SensorHub`: `scan()`, `connect(sensor): Flow<SensorState>` с переподключением, общий поток `heartRate`, `deviceInfo` (производитель, батарея) |
| `core/sensors/.../BluetoothPermissions.kt` | Набор разрешений по версии Android |
| `core/sensors/.../di/sensorsModule.kt` | Koin, регистрируется в `CompetraApp` |

Разрешения в `app/src/main/AndroidManifest.xml`: `BLUETOOTH_SCAN` (`neverForLocation`), `BLUETOOTH_CONNECT`, `BLUETOOTH`/`BLUETOOTH_ADMIN` (`maxSdkVersion=30`), `FOREGROUND_SERVICE_CONNECTED_DEVICE`, `uses-feature bluetooth_le required=false`; у `WorkoutTrackingService` — `foregroundServiceType="location|connectedDevice"`, тип при старте выбирается через `ServiceCompat.startForeground`.

### Android: домен, данные, UI

- Домен (`:domain`): `models/sensors/` — `SensorType`, `PairedSensor`, `DiscoveredSensor`, `SensorState`, `HeartRateSample`, `SensorManufacturer`; `repository/sensors/PairedSensorRepository`; `diary/HeartRateCodec.kt` (+ `HeartRateSampler` — один отсчёт в секунду), `diary/HeartRateZones.kt` (зоны, `timeInZonesSec`, `heartRateAt`, `heartRateTrackColoring`, `HeartRateProfileValidation`).
- Room v63 (`MIGRATION_62_63`): `workouts.hrEncoded`, `avgHeartRate`, `maxHeartRate`; таблица `paired_sensors` (`address` PK, `type`, `name`, `manufacturer`, `batteryPercent`, `pairedAt`) — список под будущие типы, сейчас один на тип; `users.maxHeartRate`, `restingHeartRate`. Флаг согласия — DataStore `sensors_prefs` (`PairedSensorRepositoryImpl`).
- Сеть: `WorkoutRequest`/`WorkoutResponse` — `heartRateEncoded`, `avgHeartRate`, `maxHeartRate`; `UserResponse` — `max_heart_rate`, `resting_heart_rate`; `UserProfileUpdateRequest` — `update_heart_rate`, `max_heart_rate`, `resting_heart_rate`. Синк тренировок прежний (`WorkoutSyncOrchestrator`), поля идут через мапперы.
- Запись: `app/.../service/WorkoutTrackingService.kt` — подключение через `SensorHub`, `HeartRateSampler`, тот же `checkpoint()`, пульс в `WorkoutTrackingSnapshot` (`heartRateBpm`, `sensorState`) и в уведомлении, батарея — в `paired_sensors`.
- `:feature:diary`: `presentation/sensors/SensorsScreen.kt` + `SensorsViewModel.kt` (маршрут `DiaryNavigation.SensorsRoute`), плашка пульса в `presentation/tracking/LiveTrackingScreen.kt`, разбор в `presentation/detail/WorkoutDetailScreen.kt` и `presentation/common/HeartRateCharts.kt`, раскраска трека в `presentation/track/WorkoutTrackScreen.kt` и `presentation/common/WorkoutTrackColoring.kt` (скорость — тот же `speedProfile`, что у треков соревнований), GPX — `presentation/common/GpxExporter.kt`.
- «Настроить зоны» ведёт в `ProfileNavigation.ProfileEditorRoute`, зарегистрированный и в графе вкладки «Дневник» (`MainActivity`).
- `:feature:profile`: `profile_editor/ProfileEditorScreen.kt` / `ProfileEditorViewModel.kt` / `ProfileEditorState.kt`; цвета и список зон — `core/ui/.../components/HeartRateZonesView.kt`.

### eSport

- `workouts`: `hr_track text`, `avg_heart_rate int`, `max_heart_rate int` (`ALTER … IF NOT EXISTS` в `Databases.kt`), `data/database/entity/diary/Workouts.kt`; `DiaryWorkoutService` пересчитывает агрегаты по строке пульса.
- `users`: `max_heart_rate int`, `resting_heart_rate int` (`UsersSchema.kt`); в `UserResponse` — только в собственном профиле (`verify_code`, `refresh_token`, `GET`/`PATCH /user/profile`). `PATCH /user/profile` меняет ЧСС только с `update_heart_rate: true`, проверка — `domain/diary/HeartRateProfile.kt`.
- Описание — `eSport/docs/API.md` (разделы «Пользователь и авторизация», «Тренировочный дневник»).

### Web

- `src/lib/heartRate.ts` — декодер, агрегаты, зоны, время в зонах, сопоставление по времени, раскраска трека, цвета зон, проверка ЧСС (порт Android, проверен на тех же примерах, что юнит-тесты Android).
- `src/features/diary/HeartRateViews.tsx` — график (chart.js + annotation-полосы зон), время в зонах, список зон.
- `src/pages/WorkoutDetailPage.tsx`, `WorkoutTrackPage.tsx` (+ `components/TrackMapView.tsx`, проп `lines`), `ProfileEditorPage.tsx`, `WorkoutEditorPage.tsx` (пульс передаётся как был), `api/userRepository.ts`, `types/workout.ts`, `types/user.ts`.
- Политика конфиденциальности — `src/features/legal/privacyPolicyContent.ts`.

### Тесты

- Android: `core/sensors/src/test/.../HeartRateMeasurementParserTest.kt` (uint8/uint16, Energy Expended, несколько RR, нет контакта, обрезанные пакеты), `domain/src/test/.../diary/HeartRateTest.kt` (кодек, сэмплер, зоны, оценка по возрасту, время в зонах, сопоставление по времени, раскраска), `feature/diary/src/test/.../GpxExporterTest.kt` (пульс в GPX).
- eSport: `src/test/kotlin/domain/diary/HeartRateCodecTest.kt` (формат, агрегаты, проверка ЧСС профиля).

## Аналитика

| Событие | Когда | Параметры |
|---|---|---|
| экран `diary_sensors` | «Мой пульсометр» (`route.contains("SensorsRoute")`) | — |
| `diary_sensor_search_started` | «Найти пульсометр» / «Заменить пульсометр» | — |
| `diary_sensor_paired` | Пульсометр сохранён | `sensor_type` (`heart_rate`), `manufacturer` (`polar` / `garmin` / `wahoo` / `coospo` / `magene` / `other`), `is_replacement` |
| `diary_sensor_pair_failed` | Поиск или тестовое подключение не удались | `reason` (`bluetooth_off` / `no_permission` / `not_found` / `connection_failed`) |
| `diary_sensor_removed` | Пульсометр удалён | `sensor_type` |
| `diary_sensor_disconnected` | Один раз в конце тренировки, если связь рвалась | `disconnects_count` |
| `diary_workout_saved` | Сохранена тренировка — теперь и при завершении live-трекинга | + `has_heart_rate` |
| `profile_heart_rate_saved` | В профиле сохранены изменённые ЧСС (Android и web) | `has_max_heart_rate`, `has_resting_heart_rate` |

Значения пульса, адрес и серийный номер датчика в параметры не передаются.

## Ограничения и что не вошло

- Этапы 2–4 спеки: утренний тест восстановления (RR-интервалы, RMSSD), другие датчики (шагомер, велокаденс/мощность, Polar BLE SDK), пульс на соревнованиях с согласием участника.
- RR-интервалы разбираются, но в тренировку не пишутся.
- Отзыв согласия отдельной кнопкой не сделан: можно удалить пульсометр, тренировки с пульсом или аккаунт.
- В вебе нет подключения к датчику и ручного ввода пульса.

## История

- 29.11.2026 — этап 1: `:core:sensors`, «Мой пульсометр», запись и разбор пульса на Android, синк с eSport, разбор и ЧСС профиля в вебе.
- 02.12.2026 — живой пульс сохранённого пульсометра на экране «Мой пульсометр» (Android).
