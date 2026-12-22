# CHECKPOINT — проект «Контур»

Обновлено: 2026-12-22 (релиз v1.0.0 завершён, каналы распространения зафиксированы).
Рабочее дерево чистое, всё запушено в https://github.com/kort0881/kontur-privacy (ветка main).

## РАСПРОСТРАНЕНИЕ (основной канал — GitHub Releases)

- **IzzyOnDroid: заявка ОТКЛОНЕНА.** Причина — жёсткая AI-политика Codeberg
  (правило «Substantial LLM assistance»): проект не проходит по критериям хостинга
  на Codeberg. В основной F-Droid MR не подавать, пока политика Codeberg не изменится.
- **Основной канал распространения и автообновлений:** GitHub Releases
  (https://github.com/kort0881/kontur-privacy/releases) + **Obtainium** для
  продвинутых пользователей (автообновление ставится из релизов GitHub по тегу).
  Новые версии публиковать там же: тег → APK в ассетах релиза.
- **Массовая аудитория:** сайт https://dostupnety.website (страница «Контур» со ссылкой
  на последний релиз) и Telegram-канал https://t.me/kibersosnew (@kibersosnew).
- Fastlane-метаданные в репозитории оставлены (не вредят, пригодятся, если появится
  другой каталог или политика Codeberg смягчится).

## ТЕКУЩИЙ СТАТУС: v1.0.0 ВЫПУЩЕН

- Дата релиза: 21.12.2026, тег `v1.0.0`, versionCode 1, versionName 1.0.0
  (com.kontur.privacy, minSdk 26, targetSdk/compileSdk 35).
- Релизный APK: `Kontur-v1.0.0-release.apk` (1 558 984 байт), прикреплён к GitHub Release:
  https://github.com/kort0881/kontur-privacy/releases/tag/v1.0.0
- SHA-256 APK: `dec67bacf636ea0a38186d842911262f27b6d546d69579ff5d0badaf1e8c853a`
- VirusTotal: 0/65 — https://www.virustotal.com/gui/file/dec67bacf636ea0a38186d842911262f27b6d546d69579ff5d0badaf1e8c853a
- Подпись: APK Signature Scheme v2, signer CN=Kontur Release, OU=DOSTUPNETY,
  O=Kontur contributors; сертификат SHA-256:
  `0380b9bf5ab5ad7a7ea56889e4038da41812dbcf63544b2725c8a5ee21f39fef`
- Каталоги: Fastlane-метаданные добавлены (`fastlane/metadata/android/{ru-RU,en-US}`:
  title, short_description, full_description, changelogs/1.txt, images/icon.png 512x512).
  Заявка в IzzyOnDroid (codeberg.org/IzzyOnDroid/repodata, issues, шаблон
  «App Inclusion Request») **отклонена**: жёсткая AI-политика Codeberg
  (Substantial LLM assistance). В F-Droid MR не подан — канал закрыт по той же причине.
- Копия релиза на Рабочем столе Windows: `C:\Users\aleksandr\Desktop\Kontur-Release-v1.0.0\`
  (APK, Kontur-v1.0.0-SHA256.txt, database.json, PRIVATE_KEY_BACKUP/).

## РЕЛИЗНЫЙ КЛЮЧ — НЕ ПОТЕРЯТЬ

- Keystore: `~/keys/kontur-release.jks` (PKCS12, RSA 4096, alias `kontur-release`,
  срок 10000 дней). Пароли/алиас — `~/keys/KEY_BACKUP_INFO.txt` (chmod 600, в git НЕ коммитить).
- Бэкап у пользователя: `C:\Users\aleksandr\Desktop\Kontur-Release-v1.0.0\PRIVATE_KEY_BACKUP\`
  (kontur-release.jks, KEY_BACKUP_INFO.txt, README «НЕ ПУБЛИКОВАТЬ»).
- Для будущих обновлений подписывать ТОЛЬКО ЭТИМ ключом (иначе Android не даст обновить
  установленное приложение). Параметры в `local.properties` (gitignored):
  RELEASE_STORE_FILE / RELEASE_STORE_PASSWORD / RELEASE_KEY_ALIAS / RELEASE_KEY_PASSWORD.
- Если ключа/паролей нет на машине — сборка не падает, падает на debug-подпись (fallback
  в app/build.gradle.kts). Для релиза это НЕ годится: проверить, что подписан release-ключом.

## ROADMAP v1.1.0 (план на следующую сессию)

1. Скриншоты для каталогов: добавить реальные скриншоты экрана приложения в
   `fastlane/metadata/android/ru-RU/images/phoneScreenshots/` и `en-US/images/phoneScreenshots/`
   (нужны для IzzyOnDroid и для будущего MR в основной F-Droid; 1080x1920 или 1080x2400,
   минимум 2–3: Светофор, Досье, Сейф/онбординг).
2. Автоматизация обновления базы (`database.json`): Python-скрипт и/или GitHub Action для
   регулярного пополнения базы новыми мессенджерами/сервисами из реестров ОРИ и трекеров;
   выкладывать результат в `app/src/main/assets/default_database.json` и в зеркало
   `https://dostupnety.website/kontur/database.json`.
   (Зеркало на dostupnety.website пока НЕ выложено — при отсутствии тихий fallback на GitHub
   Raw и встроенную базу. Файл для заливки: `Kontur-Release-v1.0.0/database.json`.)
3. Улучшения v1.1.0 по фидбеку пользователей: оптимизация UX перехвата (меньше ложных
   срабатываний оверлея, скорость), опциональный локальный сетевой фильтр (DNS/VPN-фильтр
   для устройств без основного VPN), новые категории проверки.

## СБОРКА В WSL

```bash
export JAVA_HOME=~/opt/jdk-17.0.21.1+2
export ANDROID_HOME=~/android-sdk
export PATH="$JAVA_HOME/bin:$HOME/opt/gradle-8.11.1/bin:$PATH"
unset http_proxy https_proxy HTTP_PROXY HTTPS_PROXY ALL_PROXY
cd /mnt/f/hermes/01-PROJECTS/projects/kontur-privacy

./gradlew assembleRelease --offline    # релиз (R8 + isShrinkResources)
./gradlew assembleDebug --offline      # отладка

KEYSTORE_PASS=... # см. ~/keys/KEY_BACKUP_INFO.txt
$ANDROID_HOME/build-tools/35.0.0/apksigner verify --verbose --print-certs \
  app/build/outputs/apk/release/app-release.apk
sha256sum app/build/outputs/apk/release/app-release.apk
```

- Тулчейн: `~/opt/jdk-17.0.21.1+2`, `~/opt/gradle-8.11.1`, `~/android-sdk`
  (android-35, build-tools 35.0.0). Gradle wrapper 8.11.1, AGP 8.10.1.
- `local.properties` (gitignored): `sdk.dir=/home/aleksandr/android-sdk` + ключи подписи
  (+ опционально EXODUS_API_TOKEN).
- В release: `isMinifyEnabled = true`, `isShrinkResources = true`, правила в
  `app/proguard-rules.pro` (keep DTO RiskDatabaseDto/RiskEntryDto/Exodus*Dto, Room,
  Retrofit-интерфейсы). `lint { checkReleaseBuilds = false }` — иначе `--offline` падает:
  lint-gradle 31.10.1 нет в офлайн-кэше.
- После сборки ОБЯЗАТЕЛЬНО проверить `apksigner verify` и что DTO/сериализаторы остались
  в dex (`dexdump classes.dex | grep kontur`).

## СОСТАВ ПРОЕКТА (что уже реализовано)

Стек: Kotlin 2.1.21, Compose BOM 2025.05.01, Hilt 2.56.2, Room 2.7.1 (v2),
Retrofit 2.11.0 + kotlinx-serialization, DataStore.

- Перехват установок: PackageAddedReceiver (PACKAGE_ADDED/PACKAGE_REPLACED) +
  ProtectionMonitorService (foreground, specialUse, тихое уведомление). Переключатель
  «Защита от слежки» на Светофоре (ProtectionPrefs, по умолчанию вкл).
- Оверлей: SYSTEM_ALERT_WINDOW, RiskAlertActivity (прозрачный диалог: иконка, название,
  🔴/🟡, до 5 причин, «Открыть досье»/«Понятно»; LOW → пуш). При canDrawOverlays —
  активити, иначе пуш. MainActivity.EXTRA_OPEN_PACKAGE открывает досье сразу.
- Радар: LazyVerticalGrid 2 колонки, карточки (иконка 48dp, название, точка риска, NEW ≤7 дней,
  первая причина), сортировка по firstInstallTime desc.
- Трекеры: assets/trackers_signatures.json (40 сигнатур SDK), LocalTrackerScanner сканирует
  classes*.dex APK оффлайн; с токеном — Exodus API, при ошибке/401 — тихий локальный скан.
- База: assets/default_database.json — 117 записей (packageName, name, riskLevel, reasons,
  recommendation); Room-кэш VerdictEntity; автообновление раз в 24ч (RiskApi.fetchDatabase(@Url),
  GitHub Raw + зеркало dostupnety.website/kontur/database.json, ошибки сети игнорируются).
- Онбординг: OnboardingScreen/OnboardingPrefs — 3 экрана, кнопка «Включить защиту»
  (поверх окон → доступность), «Настроить позже».
- Перехват ДО установки: PreInstallAccessibilityService кэширует названия (≥3 символов, точное
  совпадение без учёта регистра) + packageName; оверлей только когда на экране есть и название
  из базы, и кнопка «Установить/Install/Обновить/Update»; кэш перечитывается раз в 10 мин.
  Проверено владельцем на Xiaomi.
- Сейф: SafeProfileManager (Managed Profile), SafeAdminReceiver, SafeInstallActivity,
  SafePermissionAudit («Лайт-Сейф»); Xiaomi «Второе пространство» (пошаговая карточка
  «Как перенести [Название]» + «Удалить с основного телефона»), Samsung Secure Folder.
- AboutDialog (RadarScreen.kt): версия, Политика конфиденциальности, Дисклеймер, GPLv3,
  ссылки на сайт/Telegram; текст прокручиваемый. Тот же текст — в PRIVACY.md и README.md.

## ИСТОРИЯ КОММИТОВ (main, новые сверху)

baa119b chore(fdroid): add Fastlane metadata and store icons for IzzyOnDroid/F-Droid
52cb633 chore(release): finalize v1.0.0 docs and VirusTotal report link
e775a06 docs(checkpoint): confirm Xiaomi on-device verification
c55e6f0 fix(preinstall): match store app names before install; Xiaomi second-space guide
9a4df60 feat(onboarding): first-run onboarding and background risk DB auto-update
c88e791 feat(release-prep): smart OEM safe routing and DOSTUPNETY dark theme
827c653 feat(db): populate default_database.json with 100+ real apps
fb43d0d feat: overlay warning, Radar grid with NEW, offline tracker scanner
532f2f5 fix: foreground ProtectionMonitorService + HIGH notification channel
6353f31 docs: CHECKPOINT → c0d3a62 fix: compile fixes → 35c945c feat: Exodus trackers
→ 0d5d446 MVP

## ОТКРЫТЫЕ ПУНКТЫ

- На живом устройстве НЕ проверены: онбординг и цепочка выдачи разрешений, фоновое
  обновление базы при реальной сети/без сети, Сейф (кроме Xiaomi Второго пространства),
  локальный скан трекеров. Проверено владельцем на Xiaomi: перехват до установки
  и «Второе пространство».
- Зеркало https://dostupnety.website/kontur/database.json нужно выложить.
- Каталоги (IzzyOnDroid/F-Droid) закрыты: отказ из-за AI-политики Codeberg. Распространение —
  GitHub Releases (+ Obtainium), сайт dostupnety.website, Telegram @kibersosnew. Если политика
  Codeberg смягчится — можно вернуться к заявке (Fastlane-метаданные уже готовы).
- Видео/скриншоты и featureGraphic для каталогов (см. Roadmap п.1).

## ЗАВЕРШЕНИЕ СЕССИИ

Работа остановлена по команде владельца. Следующая сессия: начать с этого файла,
затем Roadmap v1.1.0. Ничего в прод-узлах/серверах проект не затрагивает.
