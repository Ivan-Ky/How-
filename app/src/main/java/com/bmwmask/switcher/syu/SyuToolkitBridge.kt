package com.bmwmask.switcher.syu

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.os.Parcel

/**
 * IPC-мост для привязки к системному сервису com.syu.ms/app.ToolkitService
 * и отправки команд в MCU магнитолы Teyes Lux One без root-прав.
 */
class SyuToolkitBridge(
    private val context: Context,
    private val onStatusChanged: (Status, String) -> Unit,
    private val onLog: (String) -> Unit
) {

    enum class Status {
        DISCONNECTED,
        BINDING,
        CONNECTED,
        NOT_FOUND,
        ERROR
    }

    private var toolkitBinder: IBinder? = null
    private var isBound = false

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            toolkitBinder = service
            if (service != null) {
                val desc = runCatching { service.interfaceDescriptor }.getOrNull()
                onLog("ToolkitService подключён. Descriptor: ${desc ?: "unknown"}")
                onStatusChanged(Status.CONNECTED, "Подключено к com.syu.ms")
            } else {
                onLog("ToolkitService вернул null IBinder")
                onStatusChanged(Status.ERROR, "Ошибка: пустой IBinder")
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            toolkitBinder = null
            onLog("ToolkitService отключён системой")
            onStatusChanged(Status.DISCONNECTED, "Отключено")
        }
    }

    fun bind() {
        if (isBound && toolkitBinder != null) {
            onLog("Уже подключено к ToolkitService")
            return
        }
        val intent = Intent().apply {
            component = ComponentName(
                SyuConstants.SYU_MS_PACKAGE,
                SyuConstants.TOOLKIT_SERVICE_CLASS
            )
        }
        onStatusChanged(Status.BINDING, "Подключение к com.syu.ms...")
        onLog("Вызов bindService(${SyuConstants.SYU_MS_PACKAGE}/${SyuConstants.TOOLKIT_SERVICE_CLASS})")

        try {
            val ok = context.bindService(intent, connection, Context.BIND_AUTO_CREATE)
            isBound = ok
            if (!ok) {
                onStatusChanged(Status.NOT_FOUND, "Сервис com.syu.ms не найден или недоступен")
                onLog("bindService вернул false — возможно, прошивка не FYT или нет прав/сервиса")
            }
        } catch (e: SecurityException) {
            onStatusChanged(Status.ERROR, "Нет доступа (SecurityException)")
            onLog("SecurityException при bindService: ${e.message}")
        } catch (e: Exception) {
            onStatusChanged(Status.ERROR, "Ошибка: ${e.message}")
            onLog("Ошибка при bindService: ${e.message}")
        }
    }

    fun unbind() {
        if (isBound) {
            runCatching { context.unbindService(connection) }
            isBound = false
        }
        toolkitBinder = null
        onStatusChanged(Status.DISCONNECTED, "Отключено")
    }

    fun isConnected(): Boolean = toolkitBinder?.isBinderAlive == true

    /**
     * Получает IBinder нужного модуля (0 = Main, 4 = Sound, 7 = Canbus)
     * через IRemoteToolkit.getRemoteModule(moduleId).
     */
    fun getRemoteModule(
        moduleId: Int,
        toolkitDescriptor: String = SyuConstants.DESCRIPTOR_REMOTE_TOOLKIT,
        txCode: Int = SyuConstants.TX_GET_REMOTE_MODULE
    ): IBinder? {
        val toolkit = toolkitBinder
        if (toolkit == null) {
            onLog("Невозможно получить модуль $moduleId: ToolkitService не подключён")
            return null
        }

        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(toolkitDescriptor)
            data.writeInt(moduleId)
            val success = toolkit.transact(txCode, data, reply, 0)
            reply.readException()
            val moduleBinder = reply.readStrongBinder()
            val modDesc = runCatching { moduleBinder?.interfaceDescriptor }.getOrNull()
            onLog("getRemoteModule($moduleId): success=$success, binder=${moduleBinder != null}, desc=${modDesc ?: "unknown"}")
            moduleBinder
        } catch (e: Exception) {
            onLog("Ошибка getRemoteModule($moduleId): ${e.javaClass.simpleName}: ${e.message}")
            null
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    /**
     * Отправляет команду cmd(cmdCode, ints, flts, strs) в выбранный модуль.
     * Использует параметры из SyuConstants (подлежат сверке с SyuRadioBridge.kt).
     */
    fun sendCommand(
        moduleId: Int,
        cmdCode: Int,
        ints: IntArray? = null,
        floats: FloatArray? = null,
        strings: Array<String>? = null,
        moduleDescriptor: String = SyuConstants.DESCRIPTOR_REMOTE_MODULE,
        txCmdCode: Int = SyuConstants.TX_MODULE_CMD
    ): Boolean {
        val moduleBinder = getRemoteModule(moduleId) ?: return false

        val data = Parcel.obtain()
        val reply = Parcel.obtain()
        return try {
            data.writeInterfaceToken(moduleDescriptor)
            data.writeInt(cmdCode)
            data.writeIntArray(ints)
            data.writeFloatArray(floats)
            data.writeStringArray(strings)

            val success = moduleBinder.transact(txCmdCode, data, reply, 0)
            reply.readException()
            onLog(
                "sendCommand(module=$moduleId, cmd=$cmdCode, ints=${ints?.contentToString()}): success=$success"
            )
            success
        } catch (e: Exception) {
            onLog("Ошибка sendCommand(cmd=$cmdCode): ${e.javaClass.simpleName}: ${e.message}")
            false
        } finally {
            data.recycle()
            reply.recycle()
        }
    }

    /**
     * Отправка команды переключения активного источника/экрана MCU (C_APP_ID).
     */
    fun sendAppId(appId: Int, cmdCode: Int = SyuConstants.DEFAULT_CMD_C_APP_ID): Boolean {
        return sendCommand(
            moduleId = SyuConstants.MODULE_MAIN,
            cmdCode = cmdCode,
            ints = intArrayOf(appId)
        )
    }
}
