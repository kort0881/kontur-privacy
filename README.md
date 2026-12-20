# Контур

Open-source Android-приложение для аудита приватности установленных программ: показывает
список приложений в виде «светофора» (красные / жёлтые / зелёные), объясняет риски
человеческим языком и подсказывает, какие разрешения отозвать.

Лицензия: **GNU General Public License v3.0** (см. `LICENSE`).

Проект идеологически и технически совместим с компонентами
[Shelter](https://github.com/PeterCxy/Shelter) (изоляция приложений) и
[Exodus Privacy](https://exodus-privacy.eu.org/) (база трекеров и разрешений):
формат вердиктов и модель разрешений не конфликтуют с ними, данные можно объединять.

## Возможности

- Список пользовательских приложений (системные исключены) через `PackageManager`.
- Разбор запрошенных разрешений и поиск опасных комбинаций: контакты + геолокация + микрофон,
  SMS + интернет, фоновая геолокация, специальные доступы.
- Вердикты из удалённой `database.json` с локальным кэшем в Room и fallback-базой
  `assets/default_database.json`.
- Для приложений, которых нет в нашей базе, — запрос в Exodus Privacy
  (`/api/search/{package}/details`): блок «Обнаруженные трекеры» в досье с количеством
  и человеческим описанием (Firebase Analytics, AppMetrica, AppsFlyer, MyTracker и др.).
- `BroadcastReceiver` на `PACKAGE_ADDED` / `PACKAGE_REPLACED` → локальное уведомление
  о новой установке.
- Экран «Светофор» (группировка по уровню риска) и экран «Досье» (причины, рекомендация,
  кнопка перехода в системные настройки разрешений).
- Jetpack Compose (Material 3), светлая и тёмная темы.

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
│   └── notify/       NewAppNotifier
├── data/
│   ├── remote/       RiskApi, RiskDatabaseDto, RiskEntryDto
│   ├── local/        Room: VerdictEntity, VerdictDao, KonturDatabase, DefaultDatabaseSource
│   └── repository/   RiskRepositoryImpl (объединяет JSON-вердикты и список приложений)
├── domain/
│   ├── model/        RiskLevel, RiskVerdict, AppRiskReport
│   └── repository/   RiskRepository
├── di/               AppModule, RepositoryModule (Hilt)
└── ui/
    ├── radar/        экран «Светофор» + ViewModel
    ├── dossier/      экран «Досье» + ViewModel
    ├── navigation/   Routes, KonturNavHost
    └── theme/        Material 3 темы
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

## Разрешения приложения

- `QUERY_ALL_PACKAGES` — список установленных приложений.
- `POST_NOTIFICATIONS` — уведомление о новой установке.
- `INTERNET` — загрузка удалённой базы вердиктов.

Приложение не отправляет на сервер список ваших приложений и не содержит аналитики.

## Лицензия

GNU General Public License v3.0. Любое распространение производных работ — на условиях GPLv3
с доступным исходным кодом. Проект совместим с компонентами Shelter и Exodus Privacy.
