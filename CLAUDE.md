# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Build Commands

The app has a `store` flavor dimension with three flavors — `gplay`, `rustore`, `huawei` — so build tasks are per-flavor (e.g. `assembleGplayDebug`, `assembleRustoreRelease`). Bare `assembleDebug` builds all flavors.

```bash
./gradlew assembleGplayDebug       # Build debug APK for a store (gplay/rustore/huawei)
./gradlew assembleGplayRelease     # Build release APK for a store
./gradlew assembleDebug            # Build debug APK for ALL flavors
./gradlew build                    # Full build (all modules, all flavors)
./gradlew clean build              # Clean + full build

./gradlew test                     # Unit tests (all modules)
./gradlew :feature:center:test     # Unit tests for a specific module
./gradlew connectedAndroidTest     # Instrumented tests (requires device/emulator)
./gradlew lint                     # Static analysis
./gradlew detekt                   # Kotlin style; locally wraps lines >120 chars first, on CI only checks
./gradlew detektFormat             # Only wrap long lines (rules: detekt-format.yml)
```

### Сборка для других людей

**Один `versionCode` — одна сборка, ушедшая другим людям** (организаторам или в магазин). Такие сборки делаем только этой командой, а не `assemble…` и не из Android Studio:

```bash
scripts/release-build.sh                          # отладочная gplay → releases/competra-1.0-3.apk
scripts/release-build.sh --name 1.1               # новый релиз: заодно меняет versionName
scripts/release-build.sh --release gplay rustore  # релизные APK для магазинов, номер один на все
```

Скрипт сам поднимает `versionCode`, прогоняет тесты, собирает APK, делает коммит и ставит тег `build-<versionCode>`; не пушит. Правила для Claude:
- Запускай его, только когда пользователь просит собрать версию для организаторов или магазина. Чтобы проверить код, собирай обычным `assembleGplayDebug`.
- `versionCode` и `versionName` в `app/build.gradle.kts` вручную не меняй.
- Если сервер должен отличать сборки с новой фичей от старых, запиши в документ фичи, с какого `versionCode` она есть. Подробнее — [`docs/features/app-version/README.md`](docs/features/app-version/README.md).

`applicationId` is `com.competra` (debug builds get a `.debug` suffix). AppMetrica keys are read from `local.properties` (`APPMETRICA_API_KEY_DEBUG` / `APPMETRICA_API_KEY_RELEASE`) and are not committed.

## Architecture

**Clean Architecture + MVVM + Multi-module**. Layer dependency direction: `:feature` → `:domain` ← `:data`. Features never depend on each other.

### Module Map

| Module | Role |
|---|---|
| `:app` | Entry point, DI wiring, bottom navigation, NFC dispatch |
| `:domain` | Pure Kotlin: models, repository interfaces, use cases |
| `:data:local` | Room database (DAOs, entities, type converters) |
| `:data:remote` | Retrofit services, data sources, OkHttp interceptors |
| `:data:navigation` | Navigation state/contracts |
| `:feature:center` | Competition creation, participants, draw, chip distribution, results |
| `:feature:events` | Events/competitions list and detail views |
| `:feature:profile` | User profile |
| `:core:designsystem` | Material 3 theme, colors, typography |
| `:core:nfchelper` | NFC read/write abstraction (MifareClassic, MifareUltralight, ParticipantCard, MasterCard) |
| `:core:ui` | Shared composables |
| `:core:resources` | Strings, drawables |
| `:core:sync` | Offline-first sync: `SyncOrchestrator`, `ConflictResolver`, `NetworkAvailabilityObserver`, WorkManager `SyncCenterWorker` (см. `docs/skills/offline-first-sync.md`) |
| `:core:analytics` | Analytics wrapper (`AnalyticsTracker` / `AppMetricaAnalyticsTracker`, `NavTracking`) — AppMetrica + Firebase Analytics |
| `:core:eventdetails` | Event detail feature: details / live_results / results / participant_group screens, own nav graph |
| `:utils` | Kotlin extension functions |

### Feature Module Structure

Each feature module follows this pattern:
```
feature/<name>/
  data/
    State.kt          # UI state data class
    Action.kt         # User action sealed class
    Interactor*.kt    # Business logic helpers
  presentation/
    *Screen.kt        # Composable screens
    *ViewModel.kt     # ViewModel with StateFlow<State>
```

### Dependency Injection

Koin is used throughout. All modules are registered in `SportApp.onCreate()` in `:app`. Each module has its own `*Module.kt` file. When adding a new dependency, wire it via a Koin module — no manual instantiation.

### Navigation

Type-safe Compose Navigation. Each feature exposes a navigation graph extension function (e.g., `centerGraph(...)`, `eventsGraph(...)`). The `NavHost` in `:app` composes all graphs.

### State Management

Features use a unidirectional State/Action pattern:
- ViewModel exposes `StateFlow<State>`
- UI sends `Action` objects to the ViewModel
- ViewModel mutates state via `_state.update { ... }`

## Key Technologies

- **Kotlin 2.3 / JDK 17** — use `jvmToolchain(17)`
- **Jetpack Compose + Material 3** — all UI is Compose, no XML layouts
- **Koin 4.1** — DI
- **Room 2.8 + KSP** — local persistence; KSP processes annotations at build time
- **Retrofit 3 + OkHttp 5** — networking; Chucker interceptor available in debug builds
- **Coroutines + Flow/StateFlow** — all async work
- **WorkManager** — background sync (`:core:sync`, `SyncCenterWorker`)
- **DataStore + Security Crypto** — for sensitive key-value storage
- **AppMetrica + Firebase** — analytics (AppMetrica primary, via `:core:analytics`), plus Firebase Crashlytics / Analytics / Messaging

## Code Conventions (from AGENTS.md)

- Do not delete commented-out lines
- Add KDoc to public declarations
- Follow existing package/module boundaries — do not add Android dependencies to `:domain`
- Use `EncryptedSharedPreferences` or `SQLCipher` for sensitive data (never plain SharedPreferences for secrets)
- Prefer official Jetpack/AndroidX libraries; for images use Coil or Glide

## NFC

The app uses NFC to read/write participant chips for orienteering competitions. `core:nfchelper` abstracts tag types. NFC dispatch is handled in `MainActivity` (`onResume`/`onPause` reader mode, `onNewIntent` for tag discovery). The manifest declares `TECH_DISCOVERED` intent filter for NFC.

## SDK Targets

- `minSdk 26` / `targetSdk 34` / `compileSdk 36`
- Distributed to three stores via flavors: `gplay` (Google Play), `rustore` (RuStore), `huawei` (AppGallery)
- Physical NFC device required for NFC features; emulator cannot emulate NFC hardware

## Workflows и skills

Дополнительная документация для Claude лежит в `docs/workflows/` (императивные процессы — «когда X, делай Y») и `docs/skills/` (справочники / конвенции). Сами файлы в контекст автоматически НЕ загружаются — читай нужный по Read, когда сработал триггер ниже.

### Триггеры

- **Создаёшь новый экран** (новый `*Screen.kt` или новая запись в navigation-graph) → прочитай `docs/workflows/analytics.md` ДО написания кода.
- **Добавляешь новое пользовательское действие или фичу** (новый `Action`, новая кнопка, новый бизнес-сценарий) → прочитай `docs/workflows/analytics.md` и спроси пользователя про аналитику ДО написания кода.
- **Пишешь имя нового аналитического события или экрана** → сверься с `docs/skills/analytics-events.md`.
- **Реализуешь новую фичу или меняешь поведение существующей** (в любом из репо экосистемы) → в том же изменении создай/обнови `docs/features/<feature-name>/README.md` по шаблону из [`docs/features/README.md`](docs/features/README.md) и добавь фичу в список там же. Документация одна на Android и web, лежит в этом репо. Фича не считается готовой без документации.

Индексы доступных файлов: [`docs/workflows/README.md`](docs/workflows/README.md), [`docs/skills/README.md`](docs/skills/README.md), [`docs/features/README.md`](docs/features/README.md) (документация реализованных фич).

## Commands
- Always use rtk for commands (rtk grep, rtk find, rtk git, and etc.)

## Межпроектные связи

Этот репозиторий — часть рабочего пространства `~/projects/competra/` вместе с веб-клиентом (`../competra-web-ts`), бэкендом eSport (`../competra-server/eSport`) и редактором карт (`../mapper`). Состав экосистемы, контракт API, цепочка IOF XML и общие правила («спроси про web», «спроси про бэкенд», фичевая документация) — в `../CLAUDE.md`, он подгружается автоматически.

### Android-специфичное

**NFC-фичи** (`:core:nfchelper`, чтение/запись чипов участников) — уникальны для Android, в Web аналога нет, спрашивать не нужно.

**Импорт IOF XML** в мастере создания разбирается локально — `IofCourseXmlParser` (`:domain`, `models/orienteering/`), порт серверного `IOFXmlParser.kt` из eSport; серверный эндпоинт `import/courses` Android не использует. Меняешь правила разбора — синхронно поправь парсер в eSport (веб грузит файл туда).