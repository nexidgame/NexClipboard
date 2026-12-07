package com.nex.clipboard

import android.app.Activity
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

object Ui {
    val PRIMARY = 0xFF2979E8.toInt()
    val BG = 0xFFF3F7FD.toInt()
    val TEXT = 0xFF14213D.toInt()
    val SUB = 0xFF6B7A99.toInt()
    val FIELD = 0xFFEAF1FC.toInt()
    val BUBBLE = 0xFF2A9DF4.toInt()
    val PURPLE = 0xFF8E4DF0.toInt()
    val GREEN = 0xFF1FB57A.toInt()
    val RED = 0xFFE5484D.toInt()
    const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    fun dp(c: Context, v: Int) = (v * c.resources.displayMetrics.density + 0.5f).toInt()

    fun shape(c: Context, color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(c, radiusDp).toFloat()
    }

    /** Layar dasar: judul + area scroll. Mengembalikan container konten. */
    fun screen(a: Activity, title: String, back: Boolean): LinearLayout {
        val root = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
            setOnApplyWindowInsetsListener { v, ins ->
                val b = ins.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
                v.setPadding(b.left, b.top, b.right, b.bottom)
                WindowInsets.CONSUMED
            }
        }
        val bar = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(a, 16), dp(a, 14), dp(a, 16), dp(a, 6))
        }
        if (back) {
            val b = text(a, "‹", 30f, PRIMARY, true)
            b.setPadding(0, 0, dp(a, 14), dp(a, 4))
            b.setOnClickListener { a.finish() }
            bar.addView(b)
        }
        bar.addView(text(a, title, 22f, TEXT, true))
        root.addView(bar)
        val content = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(a, 16), dp(a, 4), dp(a, 16), dp(a, 24))
        }
        val sv = ScrollView(a).apply { isFillViewport = false; addView(content) }
        root.addView(sv, LinearLayout.LayoutParams(MATCH, 0, 1f))
        a.setContentView(root)
        return content
    }

    fun add(p: LinearLayout, v: View, topDp: Int = 8): View {
        val lp = LinearLayout.LayoutParams(MATCH, WRAP)
        lp.topMargin = dp(p.context, topDp)
        p.addView(v, lp)
        return v
    }

    fun text(c: Context, s: String, sp: Float, color: Int, bold: Boolean = false) = TextView(c).apply {
        text = s
        textSize = sp
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    fun btn(c: Context, s: String, bg: Int, fg: Int = Color.WHITE, onClick: () -> Unit) = TextView(c).apply {
        text = s
        textSize = 15f
        setTextColor(fg)
        setTypeface(typeface, Typeface.BOLD)
        gravity = Gravity.CENTER
        background = shape(c, bg, 14)
        setPadding(dp(c, 16), dp(c, 13), dp(c, 16), dp(c, 13))
        setOnClickListener { onClick() }
    }

    fun card(c: Context, parent: LinearLayout, color: Int = Color.WHITE): LinearLayout {
        val l = LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(c, color, 20)
            elevation = dp(c, 2).toFloat()
            setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14))
        }
        add(parent, l, 12)
        return l
    }

    fun input(c: Context, hint: String, value: String, multi: Boolean = false, type: Int = InputType.TYPE_CLASS_TEXT) =
        EditText(c).apply {
            this.hint = hint
            setText(value)
            textSize = 15f
            setTextColor(TEXT)
            setHintTextColor(SUB)
            background = shape(c, FIELD, 12)
            setPadding(dp(c, 14), dp(c, 12), dp(c, 14), dp(c, 12))
            inputType = if (multi) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE else type
            if (multi) { minLines = 4; gravity = Gravity.TOP }
        }
}
