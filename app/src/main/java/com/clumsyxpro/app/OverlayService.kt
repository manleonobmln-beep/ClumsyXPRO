package com.clumsyxpro.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import org.json.JSONObject
import kotlin.math.roundToInt

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private val views = mutableListOf<View>()
    private val channelId = "clumsyxpro_overlay"

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification: Notification = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, channelId).setContentTitle("ClumsyXPRO активен").setContentText("Плавающие кнопки включены").setSmallIcon(android.R.drawable.ic_menu_view).setContentIntent(open).setOngoing(true).build() else Notification.Builder(this).setContentTitle("ClumsyXPRO активен").setSmallIcon(android.R.drawable.ic_menu_view).build()
        startForeground(7, notification)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        val prefs = getSharedPreferences("clumsyxpro", MODE_PRIVATE)
        val cfg = runCatching { JSONObject(prefs.getString("cfg", "{}") ?: "{}") }.getOrDefault(JSONObject())
        val a = cfg.optJSONObject("button1") ?: JSONObject()
        val b = cfg.optJSONObject("button2") ?: JSONObject()
        addButton(prefs.getString("labelA", a.optString("label", "Кнопка 1")) ?: "Кнопка 1", a, 80, 220)
        addButton(prefs.getString("labelB", b.optString("label", "Кнопка 2")) ?: "Кнопка 2", b, 80, 300)
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel(channelId, "Плавающие кнопки", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun addButton(label: String, cfg: JSONObject, x: Int, y: Int) {
        val size = cfg.optInt("size", 56).coerceIn(44, 100)
        val color = runCatching { Color.parseColor(cfg.optString("color", "#2563EB")) }.getOrDefault(Color.BLUE)
        val opacity = cfg.optDouble("opacity", 0.9).toFloat().coerceIn(0.2f, 1f)
        val button = TextView(this).apply {
            text = label.take(18); textSize = 12f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            alpha = opacity
            background = GradientDrawable().apply { setColor(color); cornerRadius = size / 2f }
            elevation = 10f
        }
        val type = if (Build.VERSION.SDK_INT >= 26) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(size, size, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.START; this.x = x; this.y = y }
        button.setOnTouchListener(object : View.OnTouchListener {
            var downX = 0f; var downY = 0f; var startX = 0; var startY = 0
            override fun onTouch(v: View, event: MotionEvent): Boolean {
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> { downX = event.rawX; downY = event.rawY; startX = params.x; startY = params.y; return true }
                    MotionEvent.ACTION_MOVE -> { params.x = startX + (event.rawX - downX).roundToInt(); params.y = startY + (event.rawY - downY).roundToInt(); wm.updateViewLayout(v, params); return true }
                    MotionEvent.ACTION_UP -> return true
                }
                return false
            }
        })
        wm.addView(button, params); views.add(button)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onDestroy() { views.forEach { runCatching { wm.removeView(it) } }; views.clear(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null
}
