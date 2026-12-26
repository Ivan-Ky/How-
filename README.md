# BMW M-ASK Switcher (для Teyes Lux One / BMW X3 E83)

Android-приложение (Kotlin, minSdk 26) для переключения на штатный интерфейс BMW и диагностики системных компонентов Teyes / FYT (`com.syu.ms`, `com.syu.canbus`, `Original car mode`).

## Что внутри
1. **Главный экран («Переключатель»)** — крупная кнопка запуска штатного режима M-ASK (поддерживает 2 режима: запуск системной `Activity` или отправку `APP_ID` в MCU через `com.syu.ms/app.ToolkitService`).
2. **Экран «Диагностика»**:
   - Привязка к `ComponentName("com.syu.ms", "app.ToolkitService")` и проверка доступа к модулю `0` (Main).
   - Сканер системных пакетов Teyes/FYT (`Original car mode`, `com.syu.ms`, `com.syu.canbus` и др.) с кнопками **«Тест»** (пробный запуск) и **«Выбрать»** (привязка к главной кнопке).
   - Переборщик `CMD` / `APP_ID` с логом ответов `IBinder` и сохранением рабочего `APP_ID`.

## Важно про константы `SyuConstants.kt`
В файле `app/src/main/java/com/bmwmask/switcher/syu/SyuConstants.kt` выделен блок-заглушка для точных констант IPC-протокола (`DESCRIPTOR_REMOTE_TOOLKIT`, `DESCRIPTOR_REMOTE_MODULE`, `TX_GET_REMOTE_MODULE`, `TX_MODULE_CMD`, `DEFAULT_CMD_C_APP_ID`).
Перед финальной сборкой (или если команда `APP_ID` возвращает ошибку в логе) сверьте их с файлом `SyuRadioBridge.kt` из репозитория **FytRadio** или декомпилированным `com.syu.ms`.

## Как собрать APK

### Способ 1: Через GitHub Actions (без установки Android Studio)
1. Создайте пустой репозиторий на GitHub и загрузите туда содержимое этой папки (включая скрытую папку `.github/workflows/build.yml`).
2. Откройте вкладку **Actions** в репозитории → выберите workflow **Build Debug APK** → нажмите **Run workflow** (или просто сделайте `git push` в ветку `main`).
3. После завершения сборки скачайте готовый `app-debug.apk` из раздела **Artifacts**.

### Способ 2: Через Android Studio
1. Откройте папку `BmwMaskSwitcher` в **Android Studio**.
2. Дождитесь синхронизации Gradle.
3. В меню выберите **Build → Build Bundle(s) / APK(s) → Build APK(s)**.

## Как настроить на магнитоле Teyes Lux One
1. Установите `app-debug.apk` на магнитолу и откройте вкладку **Диагностика**.
2. В правой колонке нажмите **Сканировать**, найдите `Original car mode` (или нужную системную Activity) и нажмите **Тест** — если экран переключился на штатный интерфейс, вернитесь и нажмите **Выбрать**.
3. Либо в левой колонке проверьте статус `ToolkitService` (`Подключено`), подберите рабочий `APP_ID` кнопками `+` / `-` и **Отправить APP_ID**, затем нажмите **Сохранить для M-ASK**.
