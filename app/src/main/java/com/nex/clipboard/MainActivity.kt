package com.nex.clipboard

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout

class MainActivity : Activity() {

    override fun onResume() {
        super.onResume()
        build()
    }

    private fun build() {
        val c = Ui.screen(this, "Nex Clipboard", false)
        val visible = Store.bool(this, "visible", false) && Settings.canDrawOverlays(this)

        val hero = Ui.card(this, c, Ui.PRIMARY)
        hero.addView(Ui.text(this, "Auto Floating Clipboard & Commenter", 17f, Color.WHITE, true))
        Ui.add(hero, Ui.text(this, "Tempel & kirim komentar lewat bubble melayang, atau otomatis saat kata kunci muncul.", 13f, 0xFFDCE9FF.toInt()), 4)
        val toggle = Ui.btn(this, if (visible) "Sembunyikan Bubble" else "Tampilkan Bubble", Color.WHITE, Ui.PRIMARY) { toggleBubbles() }
        Ui.add(hero, toggle, 14)

        // Izin
        val perm = Ui.card(this, c)
        perm.addView(Ui.text(this, "Izin yang dibutuhkan", 16f, Ui.TEXT, true))
        permRow(perm, "Tampil di atas aplikasi lain", "Agar bubble muncul di semua aplikasi.", Settings.canDrawOverlays(this), "Atur") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        permRow(perm, "Aksesibilitas", "Untuk menempel teks, menekan Kirim, dan mendeteksi kata kunci.", Perm.accEnabled(this), "Atur") {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        permRow(perm, "Getar", "Diberikan otomatis oleh sistem.", true, "") {}
        if (Build.VERSION.SDK_INT >= 33) {
            val ok = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            permRow(perm, "Notifikasi", "Untuk tombol cepat sembunyikan bubble.", ok, "Izinkan") {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
            }
        }

        // Menu
        val auto = Store.bool(this, "auto_on", false)
        val menu = Ui.card(this, c)
        menu.addView(Ui.btn(this, "Kelola Bubble Teks", Ui.PRIMARY) { startActivity(Intent(this, BubblesActivity::class.java)) })
        Ui.add(menu, Ui.btn(this, "Deteksi Otomatis  •  " + (if (auto) "AKTIF" else "nonaktif"), if (auto) Ui.GREEN else Ui.BUBBLE) {
            startActivity(Intent(this, AutoActivity::class.java))
        }, 10)

        // Panduan
        val g = Ui.card(this, c)
        g.addView(Ui.text(this, "Panduan singkat", 16f, Ui.TEXT, true))
        Ui.add(g, Ui.text(this,
            "1. Beri izin 'Tampil di atas aplikasi lain'.\n" +
            "2. Aktifkan 'Nex Clipboard' di Pengaturan › Aksesibilitas. Jika terblokir (Android 13+): Info Aplikasi › ⋮ › Izinkan pengaturan terbatas.\n" +
            "3. Tekan 'Tampilkan Bubble'. Buka kolom komentar, ketuk bubble biru untuk menempel.\n" +
            "4. Geser bubble ungu (Kirim) tepat ke atas tombol kirim aplikasi tersebut. Saat bubble ungu diketuk, aplikasi menekan titik di bawahnya.\n" +
            "5. Untuk otomatis: isi kata kunci di Deteksi Otomatis lalu aktifkan.", 13f, Ui.SUB), 6)
    }

    private fun permRow(p: LinearLayout, title: String, desc: String, ok: Boolean, action: String, onClick: () -> Unit) {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = android.view.Gravity.CENTER_VERTICAL }
        val dot = View(this).apply { background = Ui.shape(this@MainActivity, if (ok) Ui.GREEN else Ui.RED, 6) }
        row.addView(dot, LinearLayout.LayoutParams(Ui.dp(this, 12), Ui.dp(this, 12)).apply { rightMargin = Ui.dp(this@MainActivity, 12) })
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(Ui.text(this, title, 14f, Ui.TEXT, true))
        col.addView(Ui.text(this, desc, 12f, Ui.SUB))
        row.addView(col, LinearLayout.LayoutParams(0, Ui.WRAP, 1f))
        if (!ok && action.isNotEmpty()) {
            val b = Ui.btn(this, action, Ui.BUBBLE) { onClick() }
            b.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8))
            row.addView(b)
        }
        Ui.add(p, row, 12)
    }

    private fun toggleBubbles() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            return
        }
        if (Store.bool(this, "visible", false)) {
            Store.put(this, "visible" to false)
            stopService(Intent(this, BubbleService::class.java))
        } else {
            Store.put(this, "visible" to true)
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 7)
            BubbleService.start(this)
        }
        build()
    }
}
