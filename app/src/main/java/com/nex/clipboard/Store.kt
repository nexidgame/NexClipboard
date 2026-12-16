package com.nex.clipboard

import android.content.Context
import android.provider.Settings
import org.json.JSONArray
import org.json.JSONObject

data class BubbleItem(val id: Long, var name: String, var text: String, var color: Int, var enabled: Boolean = true)

object Store {
    val COLORS = intArrayOf(
        0xFF2A9DF4.toInt(), 0xFF1FB57A.toInt(), 0xFFF5A524.toInt(), 0xFFE5484D.toInt(),
        0xFFEC4899.toInt(), 0xFF14B8A6.toInt(), 0xFF64748B.toInt(), 0xFF0EA5E9.toInt()
    )

    private fun p(c: Context) = c.getSharedPreferences("nex", Context.MODE_PRIVATE)

    fun str(c: Context, k: String, d: String) = p(c).getString(k, d) ?: d
    fun int(c: Context, k: String, d: Int) = p(c).getInt(k, d)
    fun flt(c: Context, k: String, d: Float) = p(c).getFloat(k, d)
    fun lng(c: Context, k: String, d: Long) = p(c).getLong(k, d)
    fun bool(c: Context, k: String, d: Boolean) = p(c).getBoolean(k, d)

    fun put(c: Context, vararg kv: Pair<String, Any>) {
        val e = p(c).edit()
        for ((k, v) in kv) when (v) {
            is String -> e.putString(k, v)
            is Int -> e.putInt(k, v)
            is Float -> e.putFloat(k, v)
            is Long -> e.putLong(k, v)
            is Boolean -> e.putBoolean(k, v)
        }
        e.apply()
    }

    fun bubbles(c: Context): MutableList<BubbleItem> {
        val list = mutableListOf<BubbleItem>()
        val s = p(c).getString("bubbles", null)
        if (s == null) {
            list.add(BubbleItem(1L, "Komentar 1", "Halo semuanya! 👋", COLORS[0]))
            saveBubbles(c, list)
            return list
        }
        val a = JSONArray(s)
        for (i in 0 until a.length()) {
            val o = a.getJSONObject(i)
            list.add(BubbleItem(o.getLong("id"), o.getString("name"), o.getString("text"), o.getInt("color"), o.optBoolean("enabled", true)))
        }
        return list
    }

    fun saveBubbles(c: Context, l: List<BubbleItem>) {
        val a = JSONArray()
        for (b in l) a.put(JSONObject().put("id", b.id).put("name", b.name).put("text", b.text).put("color", b.color).put("enabled", b.enabled))
        p(c).edit().putString("bubbles", a.toString()).apply()
    }

    /** Hanya bubble yang diaktifkan pengguna. */
    fun activeBubbles(c: Context): List<BubbleItem> = bubbles(c).filter { it.enabled }

    fun selected(c: Context): MutableSet<Long> =
        str(c, "sel", "").split(",").filter { it.isNotBlank() }.map { it.toLong() }.toMutableSet()
}

object Perm {
    fun accEnabled(c: Context): Boolean {
        val s = Settings.Secure.getString(c.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
        return s.split(':').any { it.contains(c.packageName) && it.contains("NexAccessibilityService") }
    }
}
