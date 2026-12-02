package com.clumsyxpro.app

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var labelA: EditText
    private lateinit var labelB: EditText
    private val prefs by lazy { getSharedPreferences("clumsyxpro", MODE_PRIVATE) }
    private val importCfg = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) readCfg(uri) }
    private val exportCfg = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if (uri != null) writeCfg(uri) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(24, 28, 24, 24) }
        root.addView(TextView(this).apply { text = "ClumsyXPRO"; textSize = 26f })
        root.addView(TextView(this).apply { text = "Две настраиваемые плавающие кнопки поверх приложений. Работают как обычные пользовательские ярлыки."; textSize = 15f; setPadding(0, 12, 0, 20) })
        labelA = EditText(this).apply { hint = "Название кнопки 1"; setText(prefs.getString("labelA", "Кнопка 1")) }
        labelB = EditText(this).apply { hint = "Название кнопки 2"; setText(prefs.getString("labelB", "Кнопка 2")) }
        root.addView(labelA, params())
        root.addView(labelB, params())
        root.addView(action("Сохранить настройки") { saveSettings(); toast("Настройки сохранены") })
        root.addView(action("Показать плавающие кнопки") { saveSettings(); startOverlay() })
        root.addView(action("Скрыть плавающие кнопки") { stopService(Intent(this, OverlayService::class.java)) })
        root.addView(action("Импортировать CFG (JSON)") { importCfg.launch(arrayOf("application/json", "text/*")) })
        root.addView(action("Экспортировать CFG (JSON)") { exportCfg.launch("clumsyxpro-profile.json") })
        root.addView(TextView(this).apply { text = "CFG хранит подписи, размеры, цвета и прозрачность кнопок. Приложение не вмешивается в работу игр и не изменяет их данные."; textSize = 13f; setPadding(0, 18, 0, 0) })
        setContentView(root)
    }

    private fun params() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { bottomMargin = 10 }
    private fun action(title: String, run: () -> Unit) = Button(this).apply { text = title; setOnClickListener { run() }; layoutParams = params() }
    private fun toast(message: String) = Toast.makeText(this, message, Toast.LENGTH_SHORT).show()

    private fun saveSettings() {
        prefs.edit().putString("labelA", labelA.text.toString().ifBlank { "Кнопка 1" }).putString("labelB", labelB.text.toString().ifBlank { "Кнопка 2" }).apply()
    }

    private fun startOverlay() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            toast("Разреши отображение поверх других приложений, затем нажми кнопку ещё раз")
            return
        }
        val intent = Intent(this, OverlayService::class.java)
        startForegroundService(intent)
    }

    private fun currentCfg() = JSONObject().put("version", 1).put("button1", JSONObject().put("label", prefs.getString("labelA", "Кнопка 1")).put("size", 56).put("color", "#2563EB").put("opacity", 0.9)).put("button2", JSONObject().put("label", prefs.getString("labelB", "Кнопка 2")).put("size", 56).put("color", "#16A34A").put("opacity", 0.9))

    private fun readCfg(uri: Uri) {
        try {
            val json = contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() } ?: error("Файл пуст")
            require(json.length <= 65536) { "Файл больше 64 КБ" }
            val obj = JSONObject(json)
            val a = obj.getJSONObject("button1"); val b = obj.getJSONObject("button2")
            prefs.edit().putString("labelA", a.optString("label", "Кнопка 1")).putString("labelB", b.optString("label", "Кнопка 2")).putString("cfg", obj.toString()).apply()
            labelA.setText(prefs.getString("labelA", "Кнопка 1")); labelB.setText(prefs.getString("labelB", "Кнопка 2"))
            toast("CFG импортирован")
        } catch (e: Exception) { toast("Не удалось прочитать CFG: ${e.message}") }
    }

    private fun writeCfg(uri: Uri) {
        try { contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(currentCfg().toString(2)) }; toast("CFG экспортирован") }
        catch (e: Exception) { toast("Ошибка экспорта: ${e.message}") }
    }
}
