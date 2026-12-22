# Контур

Open-source Android-приложение для аудита приватности установленных программ: показывает
список приложений в виде «светофора» (красные / жёлтые / зелёные), объясняет риски
человеческим языком и подсказывает, какие разрешения отозвать.

Часть экосистемы **DOSTUPNETY**: [dostupnety.website](https://dostupnety.website) ·
Telegram [@kibersosnew](https://t.me/kibersosnew). В шапке и разделе «О приложении»
используется подпись «Контур • DOSTUPNETY».

Лицензия: **GNU General Public License v3.0** (см. `LICENSE`).

Проект идеологически и технически совместим с компонентами
[Shelter](https://github.com/PeterCxy/Shelter) (изоляция приложений) и
[Exodus Privacy](https://exodus-privacy.eu.org/) (база трекеров и разрешений):
формат вердиктов и модель разрешений не конфликтуют с ними, данные можно объединять.

## Где скачать и обновления

- **GitHub Releases** (основной канал и автообновления):
  https://github.com/kort0881/kontur-privacy/releases — APK прикрепляется к каждому релизу.
- **Obtainium** (для продвинутых пользователей): добавьте URL репозитория
  `https://github.com/kort0881/kontur-privacy` — приложение будет само ставить новые
  версии из GitHub Releases.
- **Массовая аудитория:** сайт https://dostupnety.website и Telegram-канал
  [@kibersosnew](https://t.me/kibersosnew) — анонсы версий и ссылка на скачивание.

Каталоги приложений (IzzyOnDroid/F-Droid) не используются: заявка отклонена из-за
AI-политики Codeberg (Substantial LLM assistance).

## Возможности

- Список пользовательских приложений (системные исключены) через `PackageManager`.
- Разбор запрошенных разрешений и поиск опасных комбинаций: контакты + геолокация + микрофон,
  SMS + интернет, фоновая геолокация, специальные доступы.
- Вердикты из удалённой `database.json` с локальным кэшем в Room и fallback-базой
  `assets/default_database.json` (117 реальных приложений РФ/СНГ и мира, без дублей).
  Фоновое автообновление раз в сутки с GitHub Raw / зеркала DOSTUPNETY, при отсутствии
  сети — тихий fallback на встроенную базу.
- Онбординг при первом запуске (3 экрана): как работает «Контур» и одна кнопка
  «Включить защиту», которая последовательно запрашивает показ поверх окон и
  службу доступности (защита до установки).
- Для приложений, которых нет в нашей базе, — запрос в Exodus Privacy
  (`/api/search/{package}/details`): блок «Обнаруженные трекеры» в досье с количеством
  и человеческим описанием (Firebase Analytics, AppMetrica, AppsFlyer, MyTracker и др.).
- `BroadcastReceiver` на `PACKAGE_ADDED` / `PACKAGE_REPLACED` → локальное уведомление
  о новой установке и полноэкранное предупреждение о риске (RiskAlertActivity).
- Экран «Светофор» (группировка по уровню риска) и экран «Досье» (причины, рекомендация,
  кнопка перехода в системные настройки разрешений).
- «Контур Сейф» — изоляция опасных приложений через Android Managed Profile:
  установка в профиль, усыпление, список приложений Сейфа.
- «Лайт-Сейф» — живой аудит выданных опасных прав конкретного приложения
  (Контакты, Геолокация, Микрофон, Фон, SMS) с переходом в карточку разрешений.
- Прошивочные фолбэки без тупиков:
  - **Xiaomi / Redmi / POCO (MIUI, HyperOS)** — мастер рабочего профиля никогда не
    запускается; предлагаются «Второе пространство Xiaomi»
    (`com.miui.securitycore/...PrivateSpaceMainActivity` с fallback в настройки) и «Лайт-Сейф».
  - **Samsung** — при недоступном рабочем профиле предлагается «Защищённая папка»
    (Secure Folder) или «Лайт-Сейф».
  - **Остальные устройства** — штатный Managed Profile; при неудаче — «Частное пространство»
    Android 15+ (только API 35+ и не Xiaomi) или «Лайт-Сейф».
- Фирменная тёмная тема DOSTUPNETY (по умолчанию): фон `#0B0F17`, карточки `#131A26`
  с обводкой 1 dp `#1E293B` и скруглением 16 dp, акцент `#38BDF8`, светофор рисков
  `#FF4D6D / #FFB703 / #10B981` с подложками alpha 0.14.
- Адаптивная иконка `ic_launcher`: тёмный фон и светящийся щит-дверь с замком в градиенте
  `#38BDF8 → #00E5FF`.
- Jetpack Compose (Material 3), тёмная тема включена по умолчанию.

## Стек

| Слой | Технологии |
|---|---|
| Язык | Kotlin 2.1.21 |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Архитектура | MVVM + Clean Architecture (`data`, `domain`, `ui`), UDF, Coroutines + Flow |
| DI | Hilt (KSP) |
| Сеть | Retrofit + OkHttp + Kotlinx Serialization |
| Кэш | Room (+ DataStore в зависимостях) |
| Сборка | AGP 8.10.1, Gradle 8.11.1, version catalog |
| SDK | minSdk 26 (Android 8.0), targetSdk/compileSdk 35 (Android 15) |

## Структура

```
app/src/main/java/com/kontur/privacy/
├── core/
│   ├── scanner/      InstalledAppsScanner, DangerousCombinationAnalyzer
│   ├── receiver/     PackageAddedReceiver (PACKAGE_ADDED / PACKAGE_REPLACED)
│   ├── notify/       NewAppNotifier, ProtectionPrefs
│   └── safe/         SafeProfileManager, SafePermissionAudit, SafeAdminReceiver, SafeInstallActivity
├── data/
│   ├── remote/       RiskApi, RiskDatabaseDto, RiskEntryDto
│   ├── local/        Room: VerdictEntity, VerdictDao, KonturDatabase, DefaultDatabaseSource
│   └── repository/   RiskRepositoryImpl (объединяет JSON-вердикты и список приложений)
├── domain/
│   ├── model/        RiskLevel, RiskVerdict, AppRiskReport
│   └── repository/   RiskRepository
├── di/               AppModule, RepositoryModule (Hilt)
└── ui/
    ├── alert/        RiskAlertActivity (предупреждение о риске)
    ├── radar/        экран «Светофор» + ViewModel
    ├── dossier/      экран «Досье» + ViewModel
    ├── navigation/   Routes, KonturNavHost
    └── theme/        Material 3 темы, палитра DOSTUPNETY, Brand.kt
```

## Сборка

Требуется JDK 17 и Android SDK с платформой 35.

```bash
./gradlew :app:assembleDebug        # debug APK
./gradlew :app:installDebug         # на подключённое устройство/эмулятор
```

Если в репозитории нет `gradle-wrapper.jar`, сгенерируйте wrapper командой `gradle wrapper`
или просто откройте проект в Android Studio — она подставит свой Gradle.

## Ключ Exodus Privacy API

API Exodus требует токен (`Authorization: Token ...`). Токен берётся из `local.properties`
(файл в `.gitignore`) или переменной окружения:

```properties
# local.properties
EXODUS_API_TOKEN=ваш_токен_с_reports.exodus-privacy.eu.org
```

Без токена приложение собирается и работает, но блок трекеров покажет
«Не удалось получить данные Exodus Privacy».

## Политика конфиденциальности и дисклеймер

- Приложение работает **полностью локально на устройстве**. Никакие списки установленных
  программ, текст экранов из службы доступности или персональные данные не отправляются
  на серверы разработчика.
- Сетевые запросы используются исключительно для загрузки публичного справочника
  `database.json` и (при наличии токена) проверки трекеров через API Exodus Privacy.
- Оценки рисков носят **информационно-справочный характер** и основаны на публичных
  реестрах и анализе запрашиваемых разрешений ОС; они не являются аудитом безопасности.
- Лицензия: **GNU GPLv3**, исходный код открыт (`kort0881`).

Полный текст: [`PRIVACY.md`](PRIVACY.md). Он же встроен в раздел «О приложении» (AboutDialog).

## Релиз 1.0.0

- APK: `Kontur-v1.0.0-release.apk` (com.kontur.privacy, versionCode 1, versionName 1.0.0)
- SHA-256: `dec67bacf636ea0a38186d842911262f27b6d546d69579ff5d0badaf1e8c853a`
- VirusTotal (чистый отчёт, 0/65): https://www.virustotal.com/gui/file/dec67bacf636ea0a38186d842911262f27b6d546d69579ff5d0badaf1e8c853a
- Подпись: APK Signature Scheme v2, сертификат SHA-256 `0380b9bf5ab5ad7a7ea56889e4038da41812dbcf63544b2725c8a5ee21f39fef`
- Публичный справочник для зеркала: `app/src/main/assets/default_database.json` (117 записей)
  → выкладывается как `https://dostupnety.website/kontur/database.json`.

## Сборка release

```bash
./gradlew assembleRelease --offline
```

Release подписывается ключом из `local.properties` (файл в `.gitignore`):

```properties
RELEASE_STORE_FILE=/home/aleksandr/keys/kontur-release.jks
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=kontur-release
RELEASE_KEY_PASSWORD=...
```

Если ключа на машине нет, сборка не падает: используется отладочная подпись (fallback).
В release включены R8 (`isMinifyEnabled = true`) и `isShrinkResources = true`, правила —
`app/proguard-rules.pro` (keep для DTO, Room, Retrofit).

## Разрешения приложения

- `QUERY_ALL_PACKAGES` — список установленных приложений.
- `POST_NOTIFICATIONS` — уведомление о новой установке.
- `INTERNET` — загрузка удалённой базы вердиктов.

Приложение не отправляет на сервер список ваших приложений и не содержит аналитики.

## Лицензия

GNU General Public License v3.0. Любое распространение производных работ — на условиях GPLv3
с доступным исходным кодом. Проект совместим с компонентами Shelter и Exodus Privacy.
