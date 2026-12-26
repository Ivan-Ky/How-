package com.bmwmask.switcher

import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.bmwmask.switcher.databinding.ActivityMainBinding
import com.bmwmask.switcher.diag.DiscoveredActivity
import com.bmwmask.switcher.diag.PackageScanner
import com.bmwmask.switcher.prefs.SwitchMode
import com.bmwmask.switcher.prefs.SwitcherPrefs
import com.bmwmask.switcher.syu.SyuConstants
import com.bmwmask.switcher.syu.SyuToolkitBridge
import com.google.android.material.button.MaterialButton
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: SwitcherPrefs
    private lateinit var syuBridge: SyuToolkitBridge

    private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = SwitcherPrefs(this)
        syuBridge = SyuToolkitBridge(
            context = this,
            onStatusChanged = { status, text ->
                runOnUiThread { updateToolkitStatus(status, text) }
            },
            onLog = { msg ->
                runOnUiThread { appendLog(msg) }
            }
        )

        setupUi()
        restorePrefsToUi()
        syuBridge.bind()
    }

    override fun onDestroy() {
        syuBridge.unbind()
        super.onDestroy()
    }

    private fun setupUi() {
        binding.btnTabSwitcher.setOnClickListener { showTab(isSwitcher = true) }
        binding.btnTabDiagnostics.setOnClickListener { showTab(isSwitcher = false) }

        binding.btnSwitchMask.setOnClickListener { executeSwitchToMask() }

        binding.btnBindToolkit.setOnClickListener { syuBridge.bind() }
        binding.btnTestMainModule.setOnClickListener {
            val binder = syuBridge.getRemoteModule(SyuConstants.MODULE_MAIN)
            appendLog("Тест Module 0 (Main): ${if (binder != null) "OK" else "FAIL"}")
        }

        binding.btnMinusAppId.setOnClickListener { adjustAppId(-1) }
        binding.btnPlusAppId.setOnClickListener { adjustAppId(+1) }

        binding.btnSendAppId.setOnClickListener {
            val cmdCode = binding.etCmdCode.text.toString().toIntOrNull()
                ?: SyuConstants.DEFAULT_CMD_C_APP_ID
            val appId = binding.etAppId.text.toString().toIntOrNull()
                ?: SyuConstants.DEFAULT_TEST_APP_ID
            val ok = syuBridge.sendAppId(appId = appId, cmdCode = cmdCode)
            appendLog("Отправка APP_ID=$appId (cmd=$cmdCode): ${if (ok) "отправлено" else "ошибка"}")
        }

        binding.btnSaveAppId.setOnClickListener {
            val cmdCode = binding.etCmdCode.text.toString().toIntOrNull()
                ?: SyuConstants.DEFAULT_CMD_C_APP_ID
            val appId = binding.etAppId.text.toString().toIntOrNull()
                ?: SyuConstants.DEFAULT_TEST_APP_ID
            prefs.cmdCAppId = cmdCode
            prefs.targetAppId = appId
            prefs.switchMode = SwitchMode.SYU_APP_ID
            updateActiveConfigText()
            appendLog("Сохранено для главной кнопки: SYU_APP_ID=$appId (cmd=$cmdCode)")
        }

        binding.btnClearLog.setOnClickListener { binding.tvLog.text = "" }

        binding.btnScanPackages.setOnClickListener { scanAndDisplayPackages() }
    }

    private fun showTab(isSwitcher: Boolean) {
        binding.layoutSwitcher.visibility = if (isSwitcher) View.VISIBLE else View.GONE
        binding.layoutDiagnostics.visibility = if (isSwitcher) View.GONE else View.VISIBLE

        if (!isSwitcher && binding.containerActivities.childCount == 0) {
            scanAndDisplayPackages()
        }
    }

    private fun restorePrefsToUi() {
        binding.etCmdCode.setText(prefs.cmdCAppId.toString())
        binding.etAppId.setText(prefs.targetAppId.toString())
        updateActiveConfigText()
    }

    private fun updateActiveConfigText() {
        val text = when (prefs.switchMode) {
            SwitchMode.ACTIVITY -> {
                if (prefs.hasSavedActivity()) {
                    "Режим: запуск Activity\n${prefs.targetPackage} / ${prefs.targetActivity}"
                } else {
                    "Режим не выбран. Откройте «Диагностика» и выберите Original car mode или рабочий APP_ID."
                }
            }
            SwitchMode.SYU_APP_ID -> {
                "Режим: SYU ToolkitService\nCMD=${prefs.cmdCAppId}, APP_ID=${prefs.targetAppId}"
            }
        }
        binding.tvActiveConfig.text = text
    }

    private fun executeSwitchToMask() {
        when (prefs.switchMode) {
            SwitchMode.ACTIVITY -> {
                if (!prefs.hasSavedActivity()) {
                    binding.tvLastSwitchResult.text = "Сначала выберите Activity или APP_ID в Диагностике"
                    showTab(isSwitcher = false)
                    return
                }
                val res = PackageScanner.launchActivity(
                    this,
                    prefs.targetPackage,
                    prefs.targetActivity
                )
                res.onSuccess {
                    binding.tvLastSwitchResult.text = "Запущено: ${prefs.targetActivity}"
                    appendLog("Запуск сохранённой Activity: OK")
                }.onFailure { err ->
                    binding.tvLastSwitchResult.text = "Ошибка запуска: ${err.message}"
                    appendLog("Ошибка запуска Activity: ${err.message}")
                }
            }
            SwitchMode.SYU_APP_ID -> {
                if (!syuBridge.isConnected()) {
                    syuBridge.bind()
                }
                val ok = syuBridge.sendAppId(appId = prefs.targetAppId, cmdCode = prefs.cmdCAppId)
                binding.tvLastSwitchResult.text = if (ok) {
                    "Команда APP_ID=${prefs.targetAppId} отправлена в MCU"
                } else {
                    "Не удалось отправить команду (проверьте статус ToolkitService)"
                }
            }
        }
    }

    private fun adjustAppId(delta: Int) {
        val current = binding.etAppId.text.toString().toIntOrNull() ?: 0
        val next = (current + delta).coerceAtLeast(0)
        binding.etAppId.setText(next.toString())
    }

    private fun scanAndDisplayPackages() {
        binding.containerActivities.removeAllViews()
        val items = PackageScanner.scanTeyesPackages(this)
        appendLog("Сканирование пакетов: найдено ${items.size} Activity")

        if (items.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = "Системные пакеты Teyes/SYU не найдены (возможно, запуск на эмуляторе/обычном телефоне)."
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
                textSize = 13f
                setPadding(8, 12, 8, 12)
            }
            binding.containerActivities.addView(emptyTv)
            return
        }

        for (item in items) {
            binding.containerActivities.addView(createActivityRow(item))
        }
    }

    private fun createActivityRow(item: DiscoveredActivity): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(8, 8, 8, 8)
            setBackgroundColor(ContextCompat.getColor(context, R.color.bg_dark))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 6 }
        }

        val info = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val title = TextView(this).apply {
            text = "${item.appLabel} (${item.packageName})"
            setTextColor(ContextCompat.getColor(context, R.color.text_primary))
            textSize = 13f
        }

        val sub = TextView(this).apply {
            text = item.activityName
            setTextColor(ContextCompat.getColor(context, R.color.text_secondary))
            textSize = 11f
        }

        info.addView(title)
        info.addView(sub)

        val btnTest = MaterialButton(this).apply {
            text = "Тест"
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = 6 }
            setOnClickListener {
                val res = PackageScanner.launchActivity(this@MainActivity, item.packageName, item.activityName)
                res.onSuccess {
                    appendLog("Тест запуска OK: ${item.packageName}/${item.activityName}")
                }.onFailure { err ->
                    appendLog("Тест запуска FAIL: ${err.message}")
                }
            }
        }

        val btnSelect = MaterialButton(
            this,
            null,
            com.google.android.material.R.attr.materialButtonOutlinedStyle
        ).apply {
            text = "Выбрать"
            isAllCaps = false
            setOnClickListener {
                prefs.targetPackage = item.packageName
                prefs.targetActivity = item.activityName
                prefs.switchMode = SwitchMode.ACTIVITY
                updateActiveConfigText()
                appendLog("Сохранена Activity для M-ASK: ${item.packageName}/${item.activityName}")
            }
        }

        row.addView(info)
        row.addView(btnTest)
        row.addView(btnSelect)
        return row
    }

    private fun updateToolkitStatus(status: SyuToolkitBridge.Status, text: String) {
        binding.tvToolkitStatus.text = "com.syu.ms/app.ToolkitService: $text"
        val colorRes = when (status) {
            SyuToolkitBridge.Status.CONNECTED -> R.color.status_ok
            SyuToolkitBridge.Status.BINDING, SyuToolkitBridge.Status.DISCONNECTED -> R.color.status_warn
            SyuToolkitBridge.Status.NOT_FOUND, SyuToolkitBridge.Status.ERROR -> R.color.status_err
        }
        binding.tvToolkitStatus.setTextColor(ContextCompat.getColor(this, colorRes))
    }

    private fun appendLog(message: String) {
        val ts = timeFormat.format(Date())
        binding.tvLog.append("[$ts] $message\n")
        binding.scrollLog.post { binding.scrollLog.fullScroll(View.FOCUS_DOWN) }
    }
}
