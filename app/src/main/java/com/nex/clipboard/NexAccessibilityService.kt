package com.nex.clipboard

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlin.random.Random

class NexAccessibilityService : AccessibilityService() {
    companion object {
        @Volatile var instance: NexAccessibilityService? = null
    }

    private val h = Handler(Looper.getMainLooper())
    private var busy = false

    override fun onServiceConnected() {
        instance = this
        refreshAuto()
    }

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        h.removeCallbacksAndMessages(null)
        instance = null
        return super.onUnbind(intent)
    }

    // ---------------- Aksi manual (bubble) ----------------

    fun pasteText(t: String): Boolean {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("nex", t))
        val node = findInput() ?: return false
        if (node.performAction(AccessibilityNodeInfo.ACTION_PASTE)) return true
        val base = if (node.isShowingHintText) "" else (node.text?.toString() ?: "")
        val args = Bundle()
        args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, base + t)
        return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    /** Menekan titik tempat bubble Kirim (ungu) diletakkan oleh pengguna. */
    fun clickSend(done: (Boolean) -> Unit = {}) {
        val cx = Store.flt(this, "send_cx", -1f)
        val cy = Store.flt(this, "send_cy", -1f)
        if (cx < 0f || cy < 0f) { done(false); return }
        BubbleService.instance?.setTouchable(false)   // agar tap tembus ke aplikasi di bawah
        h.postDelayed({
            val path = Path().apply { moveTo(cx, cy) }
            val g = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 50)).build()
            val ok = dispatchGesture(g, object : GestureResultCallback() {
                override fun onCompleted(d: GestureDescription?) {
                    BubbleService.instance?.setTouchable(true); done(true)
                }
                override fun onCancelled(d: GestureDescription?) {
                    BubbleService.instance?.setTouchable(true); done(false)
                }
            }, null)
            if (!ok) { BubbleService.instance?.setTouchable(true); done(false) }
        }, 80)
    }

    private fun findInput(): AccessibilityNodeInfo? {
        val root = rootInActiveWindow ?: return null
        root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)?.let { if (it.isEditable) return it }
        var res: AccessibilityNodeInfo? = null
        var count = 0
        fun walk(n: AccessibilityNodeInfo?) {
            if (n == null || res != null || count++ > 3000) return
            if (n.isEditable && n.isVisibleToUser && n.packageName != packageName) { res = n; return }
            for (i in 0 until n.childCount) walk(n.getChild(i))
        }
        walk(root)
        return res
    }

    // ---------------- Deteksi otomatis ----------------

    private val poll = object : Runnable {
        override fun run() {
            if (!Store.bool(this@NexAccessibilityService, "auto_on", false)) return
            if (!busy && keywordVisible()) trigger()
            h.postDelayed(this, 700)
        }
    }

    private val timeoutR = object : Runnable {
        override fun run() {
            if (!Store.bool(this@NexAccessibilityService, "auto_on", false) || busy) return
            vibrateWarn()
            scheduleTimeout()
        }
    }

    fun refreshAuto() {
        h.removeCallbacksAndMessages(null)
        busy = false
        if (Store.bool(this, "auto_on", false)) startWaiting()
    }

    private fun startWaiting() {
        busy = false
        h.removeCallbacks(poll)
        h.postDelayed(poll, 700)
        scheduleTimeout()
    }

    private fun scheduleTimeout() {
        h.removeCallbacks(timeoutR)
        val t = Store.int(this, "timeout", 0)
        if (t > 0) h.postDelayed(timeoutR, t * 1000L)
    }

    private fun keywordVisible(): Boolean {
        val kw = Store.str(this, "keyword", "").trim()
        if (kw.isEmpty()) return false
        val root = rootInActiveWindow ?: return false
        if (root.packageName == packageName) return false
        var count = 0
        fun walk(n: AccessibilityNodeInfo?): Boolean {
            if (n == null || count++ > 3000) return false
            if (!n.isEditable) {
                val t = n.text?.toString()
                val d = n.contentDescription?.toString()
                if ((t != null && t.contains(kw, true)) || (d != null && d.contains(kw, true))) return true
            }
            for (i in 0 until n.childCount) if (walk(n.getChild(i))) return true
            return false
        }
        return walk(root)
    }

    private fun trigger() {
        busy = true
        h.removeCallbacks(timeoutR)
        val delay = (Store.flt(this, "send_delay", 1f) * 1000).toLong()
        h.postDelayed({ doSend() }, delay)
    }

    private fun pickText(): String? {
        val all = Store.activeBubbles(this)
        if (Store.str(this, "mode", "same") == "same") {
            val id = Store.lng(this, "same_id", 0L)
            return (all.firstOrNull { it.id == id } ?: all.firstOrNull())?.text
        }
        val sel = Store.selected(this)
        val pool = all.filter { it.id in sel }
        if (pool.isEmpty()) return null
        if (Store.str(this, "order", "seq") == "rand") return pool[Random.nextInt(pool.size)].text
        val idx = Store.int(this, "seq", 0)
        Store.put(this, "seq" to idx + 1)
        return pool[idx % pool.size].text
    }

    private fun doSend() {
        if (!Store.bool(this, "auto_on", false)) return
        val text = pickText()
        val pasted = text != null && pasteText(text)
        h.postDelayed({
            if (!pasted) { waitThenRestart(); return@postDelayed }
            clickSend { ok ->
                if (ok) {
                    val n = Store.int(this, "sent", 0) + 1
                    Store.put(this, "sent" to n)
                    val max = Store.int(this, "max_send", 0)
                    if (max > 0 && n >= max) {
                        Store.put(this, "auto_on" to false)
                        refreshAuto()
                        return@clickSend
                    }
                }
                waitThenRestart()
            }
        }, 400)
    }

    private fun waitThenRestart() {
        val wait = (Store.flt(this, "repeat_delay", 5f) * 1000).toLong()
        h.postDelayed({ startWaiting() }, wait)
    }

    @Suppress("DEPRECATION")
    private fun vibrateWarn() {
        val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        val attr = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build()
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 400, 150, 400), -1), attr)
    }
}
