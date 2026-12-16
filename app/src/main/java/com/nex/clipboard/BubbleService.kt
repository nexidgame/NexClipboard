package com.nex.clipboard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.widget.Toast
import kotlin.math.hypot

class BubbleService : Service() {
    companion object {
        const val ACT_STOP = "com.nex.clipboard.STOP"
        @Volatile var instance: BubbleService? = null
        fun start(c: Context) {
            c.startForegroundService(Intent(c, BubbleService::class.java))
        }
    }

    private lateinit var wm: WindowManager
    private val views = ArrayList<View>()
    private var sendView: View? = null
    private var sendLp: WindowManager.LayoutParams? = null

    /** Matikan/hidupkan sentuhan bubble Kirim sementara agar gestur tap tembus ke bawahnya. */
    fun setTouchable(t: Boolean) {
        val v = sendView ?: return
        val lp = sendLp ?: return
        lp.flags = if (t) lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        else lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
    }

    private fun saveCenter(v: View) {
        val loc = IntArray(2)
        v.getLocationOnScreen(loc)
        Store.put(this, "send_cx" to loc[0] + v.width / 2f, "send_cy" to loc[1] + v.height / 2f)
    }

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        instance = this
    }

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        startFg()
        if (i?.action == ACT_STOP || !Settings.canDrawOverlays(this)) {
            Store.put(this, "visible" to false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        rebuild()
        return START_STICKY
    }

    override fun onDestroy() {
        instance = null
        clear()
        super.onDestroy()
    }

    private fun startFg() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("nex_bubble", "Bubble", NotificationManager.IMPORTANCE_MIN))
        val stop = PendingIntent.getService(
            this, 0, Intent(this, BubbleService::class.java).setAction(ACT_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val open = PendingIntent.getActivity(
            this, 1, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val n = Notification.Builder(this, "nex_bubble")
            .setSmallIcon(R.drawable.ic_notif)
            .setContentTitle("Nex Clipboard")
            .setContentText("Bubble aktif")
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_notif), "Sembunyikan", stop).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
    }

    private fun clear() {
        for (v in views) try { wm.removeView(v) } catch (_: Exception) {}
        views.clear()
    }

    private fun rebuild() {
        clear()
        val list = Store.bubbles(this)
        var slot = 0
        for ((i, b) in list.withIndex()) {
            if (!b.enabled) continue   // nomor tetap mengikuti urutan di Kelola Bubble
            val v = BubbleView(this, b.color, (i + 1).toString(), false)
            addBubble(v, "p${b.id}", Ui.dp(this, 12), Ui.dp(this, 140 + slot++ * 58)) {
                val s = NexAccessibilityService.instance
                if (s == null) toast("Aktifkan izin aksesibilitas dulu")
                else if (!s.pasteText(b.text)) toast("Tidak ada kolom teks yang aktif")
            }
        }
        val sv = BubbleView(this, Ui.PURPLE, "", true)
        val maxX = resources.displayMetrics.widthPixels
        addBubble(sv, "send", maxX - Ui.dp(this, 64), Ui.dp(this, 140)) {
            saveCenter(sv)
            val s = NexAccessibilityService.instance
            if (s == null) toast("Aktifkan izin aksesibilitas dulu")
            else s.clickSend { ok -> if (!ok) toast("Gagal menekan. Geser bubble ungu tepat di atas tombol kirim") }
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun addBubble(v: BubbleView, key: String, dx: Int, dy: Int, onTap: () -> Unit) {
        val size = Ui.dp(this, 52)
        val lp = WindowManager.LayoutParams(
            size, size, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        lp.x = dx
        lp.y = dy
        val saved = Store.str(this, "pos_$key", "").split(",")
        if (saved.size == 2) {
            lp.x = saved[0].toIntOrNull() ?: dx
            lp.y = saved[1].toIntOrNull() ?: dy
        }
        val dm = resources.displayMetrics
        val maxX = dm.widthPixels - size
        val maxY = dm.heightPixels - size
        lp.x = lp.x.coerceIn(0, maxX)
        lp.y = lp.y.coerceIn(0, maxY)

        var sx = 0f; var sy = 0f; var ox = 0; var oy = 0; var moved = false
        val slop = ViewConfiguration.get(this).scaledTouchSlop
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    sx = e.rawX; sy = e.rawY; ox = lp.x; oy = lp.y; moved = false
                    v.animate().scaleX(0.9f).scaleY(0.9f).setDuration(80).start()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val mx = e.rawX - sx
                    val my = e.rawY - sy
                    if (!moved && hypot(mx, my) > slop) moved = true
                    if (moved) {
                        lp.x = (ox + mx).toInt().coerceIn(0, maxX)
                        lp.y = (oy + my).toInt().coerceIn(0, maxY)
                        try { wm.updateViewLayout(v, lp) } catch (_: Exception) {}
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.animate().scaleX(1f).scaleY(1f).setDuration(80).start()
                    if (moved) { Store.put(this, "pos_$key" to "${lp.x},${lp.y}"); if (key == "send") saveCenter(v) }
                    else if (e.action == MotionEvent.ACTION_UP) {
                        v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        onTap()
                    }
                    true
                }
                else -> false
            }
        }
        wm.addView(v, lp)
        views.add(v)
        if (key == "send") {
            sendView = v
            sendLp = lp
            v.post { saveCenter(v) }
        }
    }
}
