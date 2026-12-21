# CHECKPOINT — проект «Контур» (на 2026-12-20, обновлён после 2-го этапа)

Состояние: собирается, APK есть, всё закоммичено (рабочее дерево чистое).

- Репо: main, коммиты:
  0d5d446 MVP → 35c945c Exodus-трекеры → c0d3a62 фиксы компиляции → 6353f31 CHECKPOINT →
  532f2f5 fix: foreground-сервис ProtectionMonitorService + HIGH-канал уведомлений →
  fb43d0d feat: оверлей-предупреждение, сетка Радара с NEW, оффлайн-сканер трекеров.
- APK: app/build/outputs/apk/debug/app-debug.apk (com.kontur.privacy 0.1.0, minSdk 26, targetSdk 35).
- Стек: Kotlin 2.1.21 / AGP 8.10.1 / Gradle 8.11.1 / Compose BOM 2025.05.01 / Hilt 2.56.2 / Room 2.7.1 / Retrofit 2.11.0 + kotlinx-serialization.

Что реализовано:
1) Перехват установок: статический PackageAddedReceiver (exported, scheme=package, пропуск PACKAGE_ADDED+EXTRA_REPLACING) +
   ProtectionMonitorService (foreground, specialUse, тихое уведомление «Контур: защита от слежки активна», динамический
   registerReceiver внутри). Переключатель «Защита от слежки» на экране Светофор (ProtectionPrefs, SharedPreferences, по умолчанию вкл).
   Новое уведомление: канал new_app_installs_high (IMPORTANCE_HIGH, старый new_app_installs удаляется), PRIORITY_HIGH.
2) Оверлей: SYSTEM_ALERT_WINDOW, диалог запроса при запуске MainActivity, RiskAlertActivity (Theme.Kontur.Alert,
   прозрачный диалог: иконка, название, плашка 🔴/🟡, до 5 причин, «Открыть досье»/«Понятно»; LOW → пуш и finish).
   Receiver при canDrawOverlays запускает RiskAlertActivity, иначе пуш. MainActivity.EXTRA_OPEN_PACKAGE открывает досье сразу.
3) Радар: LazyVerticalGrid 2 колонки, карточки (иконка 48dp, название, точка риска, NEW за <=7 дней, первая причина),
   сортировка внутри категорий по firstInstallTime desc (поле AppRiskReport.installedAt).
4) Трекеры: assets/trackers_signatures.json (40 сигнатур SDK), LocalTrackerScanner сканирует classes*.dex APK оффлайн;
   fetchTrackers: без токена — локальный скан, с токеном — Exodus, при ошибке/401/пустом ответе — локальный скан без показа ошибок.
   Досье спрашивает трекеры всегда (не только без вердикта).

Воспроизвести сборку в WSL (sudo не нужен, прокси отключить):
```bash
export JAVA_HOME=~/opt/jdk-17.0.21.1+2
export ANDROID_HOME=~/android-sdk
export PATH="$JAVA_HOME/bin:$HOME/opt/gradle-8.11.1/bin:$PATH"
unset http_proxy https_proxy HTTP_PROXY HTTPS_PROXY ALL_PROXY
cd /mnt/f/hermes/01-PROJECTS/projects/kontur-privacy
./gradlew assembleDebug --offline
```
Тулчейн: ~/opt/jdk-17.0.21.1+2, ~/opt/gradle-8.11.1, ~/android-sdk (android-35, build-tools 35.0.0).
local.properties: sdk.dir=/home/aleksandr/android-sdk (gitignored).

Статус на 2026-12-21 (после теста на Xiaomi):
- Проверено владельцем на Xiaomi: перехват ДО установки и сценарий «Второго пространства» работают.
- Перехват ДО установки: в database.json у всех 117 записей появилось поле name
  (ВКонтакте, MAX, ТамТам, Яндекс Мессенджер и т.д.); RiskEntryDto/VerdictEntity + Room v2.
  PreInstallAccessibilityService кэширует названия (длина >= 3, точное совпадение без учёта
  регистра) + packageName; оверлей показывается только когда на экране есть и название из
  базы, и кнопка «Установить/Install/Обновить/Update»; кэш перечитывается раз в 10 мин.
- ProtectionMonitorService теперь стартует всегда при включённой защите (в т.ч. при активной
  службе доступности) и поднимается в KonturApp.onCreate при любом старте процесса.
- Xiaomi «Второе пространство»: в досье пошаговая карточка «Как перенести [Название]» с
  кнопками «Открыть Второе пространство» (диалог остаётся открытым) и «Удалить с основного
  телефона» (Intent.ACTION_DELETE).

Статус на 2026-12-20: онбординг + автообновление базы рисков готовы, сборка --offline зелёная.

Что сделано в этой сессии:
- Онбординг при первом запуске (OnboardingScreen, OnboardingPrefs): 3 экрана без жаргона,
  одна кнопка «Включить защиту» — последовательно открывает настройки «поверх других окон»
  и «доступность» (защита до установки), возврат по ON_RESUME; «Настроить позже» пропускает.
  Старый AlertDialog про overlay показывается только после онбординга.
- Автообновление базы рисков: RiskApi.fetchDatabase(@Url) + список источников
  (GitHub Raw kontur-privacy/verdicts, зеркало dostupnety.website/kontur/database.json);
  KonturApp запускает refreshFromRemote раз в 24ч в фоне (RiskDbPrefs.last_sync_ms);
  любая ошибка сети тихо игнорируется, локальные вердикты не затираются.

Открытые пункты / дальше:
- На живом устройстве НЕ проверены: онбординг и цепочка выдачи двух разрешений, фоновое
  обновление базы при реальной сети/без сети, оверлей-диалог, Сейф, локальный скан трекеров.
- Зеркало https://dostupnety.website/kontur/database.json нужно реально выложить (сейчас
  лишь кандидат №2, при отсутствии — тихий fallback на GitHub/встроенную базу).
