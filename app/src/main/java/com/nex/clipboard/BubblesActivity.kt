package com.nex.clipboard

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.Toast

class BubblesActivity : Activity() {

    override fun onResume() {
        super.onResume()
        build()
    }

    private fun build() {
        val c = Ui.screen(this, "Bubble Teks", true)
        val list = Store.bubbles(this)
        Ui.add(c, Ui.btn(this, "+ Tambah Bubble", Ui.PRIMARY) { edit(null) }, 4)
        if (list.isEmpty()) Ui.add(c, Ui.text(this, "Belum ada bubble.", 14f, Ui.SUB), 16)
        for ((i, b) in list.withIndex()) {
            val card = Ui.card(this, c)
            val head = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
            val dot = BubbleView(this, b.color, (i + 1).toString(), false)
            head.addView(dot, LinearLayout.LayoutParams(Ui.dp(this, 44), Ui.dp(this, 44)).apply { rightMargin = Ui.dp(this@BubblesActivity, 10) })
            val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            col.addView(Ui.text(this, b.name, 15f, Ui.TEXT, true))
            val t = Ui.text(this, b.text, 13f, Ui.SUB)
            t.maxLines = 2
            t.ellipsize = android.text.TextUtils.TruncateAt.END
            col.addView(t)
            head.addView(col, LinearLayout.LayoutParams(0, Ui.WRAP, 1f))
            fun dim(on: Boolean) {
                val a = if (on) 1f else 0.4f
                dot.alpha = a
                col.alpha = a
            }
            dim(b.enabled)
            val sw = Switch(this)
            sw.isChecked = b.enabled
            sw.setOnCheckedChangeListener { _, on ->
                b.enabled = on
                setEnabled(b.id, on)
                dim(on)
            }
            head.addView(sw)
            card.addView(head)
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(Ui.btn(this, "Ubah", Ui.FIELD, Ui.PRIMARY) { edit(b) }, LinearLayout.LayoutParams(0, Ui.WRAP, 1f))
            row.addView(View(this), LinearLayout.LayoutParams(Ui.dp(this, 10), 1))
            row.addView(Ui.btn(this, "Hapus", 0xFFFDECEC.toInt(), Ui.RED) { remove(b) }, LinearLayout.LayoutParams(0, Ui.WRAP, 1f))
            Ui.add(card, row, 12)
        }
    }

    private fun edit(b: BubbleItem?) {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(Ui.dp(this@BubblesActivity, 20), Ui.dp(this@BubblesActivity, 12), Ui.dp(this@BubblesActivity, 20), 0)
        }
        val name = Ui.input(this, "Nama bubble", b?.name ?: "")
        val text = Ui.input(this, "Teks (boleh panjang)", b?.text ?: "", true)
        Ui.add(box, name, 4)
        Ui.add(box, text, 10)
        Ui.add(box, Ui.text(this, "Warna penanda", 13f, Ui.SUB), 14)
        var chosen = b?.color ?: Store.COLORS[0]
        val dots = ArrayList<View>()
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun refresh() {
            for ((i, d) in dots.withIndex()) d.alpha = if (Store.COLORS[i] == chosen) 1f else 0.35f
        }
        for (col in Store.COLORS) {
            val d = View(this).apply { background = Ui.shape(this@BubblesActivity, col, 16) }
            d.setOnClickListener { chosen = col; refresh() }
            dots.add(d)
            row.addView(d, LinearLayout.LayoutParams(Ui.dp(this, 28), Ui.dp(this, 28)).apply { rightMargin = Ui.dp(this@BubblesActivity, 8) })
        }
        refresh()
        Ui.add(box, row, 8)
        AlertDialog.Builder(this)
            .setTitle(if (b == null) "Bubble baru" else "Ubah bubble")
            .setView(box)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Simpan") { _, _ ->
                val txt = text.text.toString()
                if (txt.isBlank()) { Toast.makeText(this, "Teks tidak boleh kosong", Toast.LENGTH_SHORT).show(); return@setPositiveButton }
                val list = Store.bubbles(this)
                val nm = name.text.toString().ifBlank { "Bubble ${list.size + 1}" }
                if (b == null) list.add(BubbleItem(System.currentTimeMillis(), nm, txt, chosen))
                else list.firstOrNull { it.id == b.id }?.let { it.name = nm; it.text = txt; it.color = chosen }
                Store.saveBubbles(this, list)
                changed()
            }.show()
    }

    private fun remove(b: BubbleItem) {
        AlertDialog.Builder(this)
            .setTitle("Hapus bubble?")
            .setMessage(b.name)
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                val list = Store.bubbles(this)
                list.removeAll { it.id == b.id }
                Store.saveBubbles(this, list)
                changed()
            }.show()
    }

    private fun setEnabled(id: Long, on: Boolean) {
        val list = Store.bubbles(this)
        list.firstOrNull { it.id == id }?.enabled = on
        Store.saveBubbles(this, list)
        refreshOverlay()
    }

    private fun changed() {
        refreshOverlay()
        build()
    }

    private fun refreshOverlay() {
        if (Store.bool(this, "visible", false) && android.provider.Settings.canDrawOverlays(this)) BubbleService.start(this)
    }
}
