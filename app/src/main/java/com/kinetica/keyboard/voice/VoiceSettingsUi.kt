package com.kinetica.keyboard.voice

import android.app.Activity
import android.graphics.Typeface
import android.view.View
import android.widget.*

/** Small shared layout helpers keep voice setup and cleanup controls consistently spaced. */
class VoiceSettingsUi(private val activity: Activity) {
    fun dp(value: Int) = (value * activity.resources.displayMetrics.density).toInt()
    val root = column().apply { setPadding(dp(20), dp(8), dp(20), dp(20)) }
    fun install() { activity.setContentView(ScrollView(activity).apply { addView(root) }) }
    fun column(parent: LinearLayout? = null) = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        parent?.addView(this, LinearLayout.LayoutParams(-1, -2))
    }
    fun heading(parent: LinearLayout, title: Int) = TextView(activity).apply {
        setText(title); textSize = 20f; setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(20), 0, dp(8)); parent.addView(this)
        if (android.os.Build.VERSION.SDK_INT >= 28) isAccessibilityHeading = true
    }
    fun label(parent: LinearLayout, title: Int = 0) = TextView(activity).apply {
        if (title != 0) setText(title)
        textSize = 14f; setPadding(0, dp(4), 0, dp(8)); parent.addView(this)
    }
    fun button(parent: LinearLayout, title: Int, action: () -> Unit) = Button(activity).apply {
        setText(title); isAllCaps = false; setOnClickListener { action() }
        parent.addView(this, LinearLayout.LayoutParams(-1, -2))
    }
    fun toggle(parent: LinearLayout, title: Int, checked: Boolean, change: (Boolean) -> Unit) = Switch(activity).apply {
        setText(title); isChecked = checked; setPadding(0, dp(8), 0, dp(8))
        parent.addView(this, LinearLayout.LayoutParams(-1, -2))
        setOnCheckedChangeListener { _, enabled -> change(enabled) }
    }
    fun choices(parent: LinearLayout, entries: List<Pair<String, Int>>, selected: String,
                change: (String) -> Unit) = RadioGroup(activity).apply {
        for ((value, title) in entries) addView(RadioButton(activity).apply {
            id = View.generateViewId(); tag = value; setText(title); isChecked = value == selected
        })
        parent.addView(this)
        setOnCheckedChangeListener { group, id ->
            (group.findViewById<RadioButton>(id)?.tag as? String)?.let(change)
        }
    }
    fun visible(view: View, visible: Boolean) { view.visibility = if (visible) View.VISIBLE else View.GONE }
}
