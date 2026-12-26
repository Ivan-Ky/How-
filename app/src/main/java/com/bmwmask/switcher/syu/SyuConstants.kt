package com.bmwmask.switcher.syu

/**
 * Константы IPC-протокола com.syu.ms (FYT / Teyes).
 *
 * ВАЖНО:
 * В проиндексированных открытых источниках подтверждены:
 * - Сервис: ComponentName("com.syu.ms", "app.ToolkitService")
 * - Модули: 0 (Main), 4 (Sound), 7 (Canbus)
 * - Команда переключения активного источника/экрана MCU: C_APP_ID
 *
 * Если ваша прошивка Teyes Lux One использует специфические индексы транзакций
 * IBinder или иной числовой код C_APP_ID, подставьте точные значения из файла
 * SyuRadioBridge.kt (репозиторий FytRadio) или декомпилированного com.syu.ms.
 */
object SyuConstants {
    const val SYU_MS_PACKAGE = "com.syu.ms"
    const val TOOLKIT_SERVICE_CLASS = "app.ToolkitService"

    // Идентификаторы модулей IRemoteToolkit -> getRemoteModule(moduleId)
    const val MODULE_MAIN = 0
    const val MODULE_SOUND = 4
    const val MODULE_CANBUS = 7

    // =========================================================================
    // ЗАГЛУШКА ПОД ТОЧНЫЕ КОНСТАНТЫ ИЗ SyuRadioBridge.kt / com.syu.ms
    // =========================================================================

    /**
     * Дескрипторы AIDL-интерфейсов com.syu.ms.
     * Проверьте точные имена пакетов/интерфейсов в SyuRadioBridge.kt.
     */
    const val DESCRIPTOR_REMOTE_TOOLKIT = "com.syu.ipc.IRemoteToolkit"
    const val DESCRIPTOR_REMOTE_MODULE = "com.syu.ipc.IRemoteModule"

    /**
     * Код транзакции IBinder для IRemoteToolkit.getRemoteModule(int moduleId).
     * В стандартном AIDL первый метод интерфейса имеет индекс FIRST_CALL_TRANSACTION (1).
     */
    const val TX_GET_REMOTE_MODULE = android.os.IBinder.FIRST_CALL_TRANSACTION + 0

    /**
     * Код транзакции IBinder для IRemoteModule.cmd(int cmdCode, int[] ints, float[] flts, String[] strs).
     * Проверьте порядковый номер метода cmd(...) в IRemoteModule.aidl / SyuRadioBridge.kt.
     */
    const val TX_MODULE_CMD = android.os.IBinder.FIRST_CALL_TRANSACTION + 0

    /**
     * Числовой код команды C_APP_ID в модуле Main (0).
     * Замените на точное значение C_APP_ID из SyuRadioBridge.kt (если отличается).
     */
    const val DEFAULT_CMD_C_APP_ID = 0

    /**
     * Известный из источников пример APP_ID для радио = 1.
     * Для BMW M-ASK / Original car mode рабочий APP_ID подбирается на экране диагностики.
     */
    const val DEFAULT_TEST_APP_ID = 1
}
