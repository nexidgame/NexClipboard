package com.nex.clipboard

import android.app.Activity
import android.text.InputType
import android.view.View
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class AutoActivity : Activity() {
    private lateinit var kw: android.widget.EditText
    private lateinit var maxE: android.widget.EditText
    private lateinit var delayE: android.widget.EditText
    private lateinit var repE: android.widget.EditText
    private lateinit var toE: android.widget.EditText
    private lateinit var box: LinearLayout
    private lateinit var counter: TextView
    private lateinit var sw: Switch
    private var mode = "same"
    private var order = "seq"
    private var sameId = 0L
    private var selected = mutableSetOf<Long>()
    private var guard = false

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        mode = Store.str(this, "mode", "same")
        order = Store.str(this, "order", "seq")
        sameId = Store.lng(this, "same_id", 0L)
        selected = Store.selected(this)
        val c = Ui.screen(this, "Deteksi Otomatis", true)

        val top = Ui.card(this, c)
        val r = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(Ui.text(this, "Aktifkan deteksi", 16f, Ui.TEXT, true))
        counter = Ui.text(this, "", 12f, Ui.SUB)
        col.addView(counter)
        r.addView(col, LinearLayout.LayoutParams(0, Ui.WRAP, 1f))
        sw = Switch(this)
        r.addView(sw)
        top.addView(r)

        val k = Ui.card(this, c)
        k.addView(Ui.text(this, "Kata kunci pemicu", 14f, Ui.TEXT, true))
        kw = Ui.input(this, "mis. beli, giveaway, join", Store.str(this, "keyword", ""))
        Ui.add(k, kw, 8)

        val m = Ui.card(this, c)
        m.addView(Ui.text(this, "Teks balasan", 14f, Ui.TEXT, true))
        val rg = RadioGroup(this)
        val rb1 = RadioButton(this).apply { text = "Teks Sama (satu bubble)"; id = View.generateViewId() }
        val rb2 = RadioButton(this).apply { text = "Teks Berbeda (beberapa bubble)"; id = View.generateViewId() }
        rg.addView(rb1); rg.addView(rb2)
        rg.check(if (mode == "same") rb1.id else rb2.id)
        rg.setOnCheckedChangeListener { _, id -> mode = if (id == rb1.id) "same" else "diff"; rebuildList() }
        Ui.add(m, rg, 4)
        box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        Ui.add(m, box, 6)
        rebuildList()

        val t = Ui.card(this, c)
        maxE = field(t, "Batas maksimal kirim (0 = tanpa batas)", Store.int(this, "max_send", 0).toString(), false)
        delayE = field(t, "Jeda sebelum kirim (detik)", fmt(Store.flt(this, "send_delay", 1f)), true)
        repE = field(t, "Jeda pengulangan / anti-spam (detik)", fmt(Store.flt(this, "repeat_delay", 5f)), true)
        toE = field(t, "Timeout getar (detik, 0 = mati)", Store.int(this, "timeout", 0).toString(), false)

        Ui.add(c, Ui.btn(this, "Simpan Pengaturan", Ui.PRIMARY) {
            if (save(false)) Toast.makeText(this, "Tersimpan", Toast.LENGTH_SHORT).show()
        }, 14)

        sw.isChecked = Store.bool(this, "auto_on", false)
        sw.setOnCheckedChangeListener { _, on ->
            if (guard) return@setOnCheckedChangeListener
            if (on) {
                if (!save(true)) { guard = true; sw.isChecked = false; guard = false; return@setOnCheckedChangeListener }
                Store.put(this, "auto_on" to true, "sent" to 0, "seq" to 0)
                if (NexAccessibilityService.instance == null)
                    Toast.makeText(this, "Aktifkan izin aksesibilitas agar berjalan", Toast.LENGTH_LONG).show()
            } else Store.put(this, "auto_on" to false)
            NexAccessibilityService.instance?.refreshAuto()
            updateCounter()
        }
    }

    override fun onResume() {
        super.onResume()
        guard = true; sw.isChecked = Store.bool(this, "auto_on", false); guard = false
        updateCounter()
    }

    private fun fmt(f: Float) = if (f == f.toInt().toFloat()) f.toInt().toString() else f.toString()

    private fun updateCounter() {
        val max = Store.int(this, "max_send", 0)
        counter.text = "Terkirim: ${Store.int(this, "sent", 0)}" + if (max > 0) " / $max" else " (tanpa batas)"
    }

    private fun field(p: LinearLayout, label: String, v: String, dec: Boolean): android.widget.EditText {
        p.addView(Ui.text(this, label, 13f, Ui.SUB).apply { setPadding(0, Ui.dp(this@AutoActivity, 8), 0, 0) })
        val e = Ui.input(this, "", v, false,
            if (dec) InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL else InputType.TYPE_CLASS_NUMBER)
        Ui.add(p, e, 4)
        return e
    }

    private fun rebuildList() {
        box.removeAllViews()
        val all = Store.activeBubbles(this)
        if (mode == "same") {
            val g = RadioGroup(this)
            for (b in all) {
                val rb = RadioButton(this).apply { text = b.name; id = View.generateViewId(); tag = b.id }
                g.addView(rb)
                if (b.id == sameId) rb.isChecked = true
            }
            if (all.isNotEmpty() && all.none { it.id == sameId }) { sameId = all[0].id; (g.getChildAt(0) as RadioButton).isChecked = true }
            g.setOnCheckedChangeListener { grp, id -> sameId = grp.findViewById<View>(id).tag as Long }
            box.addView(g)
        } else {
            for (b in all) {
                val cb = CheckBox(this).apply { text = b.name; isChecked = b.id in selected }
                cb.setOnCheckedChangeListener { _, on -> if (on) selected.add(b.id) else selected.remove(b.id) }
                box.addView(cb)
            }
            box.addView(Ui.text(this, "Urutan pengiriman", 13f, Ui.SUB).apply { setPadding(0, Ui.dp(this@AutoActivity, 10), 0, 0) })
            val og = RadioGroup(this)
            val a = RadioButton(this).apply { text = "Berurutan"; id = View.generateViewId() }
            val b = RadioButton(this).apply { text = "Acak"; id = View.generateViewId() }
            og.addView(a); og.addView(b)
            og.check(if (order == "seq") a.id else b.id)
            og.setOnCheckedChangeListener { _, id -> order = if (id == a.id) "seq" else "rand" }
            box.addView(og)
        }
    }

    private fun save(forEnable: Boolean): Boolean {
        val key = kw.text.toString().trim()
        if (forEnable && key.isEmpty()) { toast("Isi kata kunci dulu"); return false }
        if (forEnable && mode == "diff" && Store.activeBubbles(this).none { it.id in selected }) { toast("Pilih minimal satu bubble"); return false }
        if (forEnable && Store.activeBubbles(this).isEmpty()) { toast("Aktifkan atau buat bubble teks dulu"); return false }
        Store.put(this,
            "keyword" to key, "mode" to mode, "order" to order, "same_id" to sameId,
            "sel" to selected.joinToString(","),
            "max_send" to (maxE.text.toString().toIntOrNull() ?: 0).coerceAtLeast(0),
            "send_delay" to (delayE.text.toString().toFloatOrNull() ?: 1f).coerceAtLeast(0f),
            "repeat_delay" to (repE.text.toString().toFloatOrNull() ?: 5f).coerceAtLeast(0.5f),
            "timeout" to (toE.text.toString().toIntOrNull() ?: 0).coerceAtLeast(0)
        )
        NexAccessibilityService.instance?.refreshAuto()
        updateCounter()
        return true
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
