# CHECKPOINT — проект «Контур» (на 2026-12-20)

Состояние: собирается, APK есть.

- Репо: main, коммиты 0d5d446 (MVP) → 35c945c (Exodus-трекеры) → c0d3a62 (фиксы компиляции + gradle wrapper).
- APK: app/build/outputs/apk/debug/app-debug.apk (com.kontur.privacy 0.1.0, minSdk 26, targetSdk 35).
- Стек: Kotlin 2.1.21 / AGP 8.10.1 / Gradle 8.11.1 / Compose BOM 2025.05.01 / Hilt 2.56.2 / Room 2.7.1 / Retrofit 2.11.0 + kotlinx-serialization.

Воспроизвести сборку в WSL (sudo не нужен, прокси отключить):
```bash
export JAVA_HOME=~/opt/jdk-17.0.21.1+2
export ANDROID_HOME=~/android-sdk
export PATH="$JAVA_HOME/bin:$HOME/opt/gradle-8.11.1/bin:$PATH"
unset http_proxy https_proxy HTTP_PROXY HTTPS_PROXY ALL_PROXY
cd /mnt/f/hermes/01-PROJECTS/projects/kontur-privacy
./gradlew assembleDebug
```
Тулчейн: ~/opt/jdk-17.0.21.1+2, ~/opt/gradle-8.11.1, ~/android-sdk (cmdline-tools 13114758, platform-tools, android-35, build-tools 35.0.0). local.properties: sdk.dir=/home/aleksandr/android-sdk (gitignored).

Открытые пункты:
- Exodus API требует токен: EXODUS_API_TOKEN=*** в local.properties (без него блок трекеров пишет «Не удалось получить данные Exodus Privacy»).
- Не проверено на живом устройстве/эмуляторе: уведомления PACKAGE_ADDED, запрос POST_NOTIFICATIONS, переход в настройки разрешений.
- Иконки launcher нет (используется системная заглушка).
