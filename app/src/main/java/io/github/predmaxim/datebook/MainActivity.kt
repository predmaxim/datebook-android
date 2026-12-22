package io.github.predmaxim.datebook

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

/** Настройки: доступ к календарю и какие календари показывать. */
class MainActivity : Activity() {
    private val store by lazy { CalendarStore(this) }
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(24))
        }
        setContentView(ScrollView(this).apply { fitsSystemWindows = true; addView(list) })
        // После setContentView: раньше у окна нет DecorView. Без этого в светлой теме значки строки состояния белые на светлом.
        val light = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
        window.insetsController?.setSystemBarsAppearance(if (light) APPEARANCE_LIGHT_STATUS_BARS else 0, APPEARANCE_LIGHT_STATUS_BARS)
    }

    // Доступ и календари могли измениться, пока экран был закрыт.
    override fun onResume() {
        super.onResume()
        show()
        Updates.enqueue(this)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        val denied = grantResults.firstOrNull() == PackageManager.PERMISSION_DENIED
        // После второго отказа Android больше не показывает вопрос: остаются системные настройки.
        if (denied && !shouldShowRequestPermissionRationale(Manifest.permission.READ_CALENDAR)) {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
        }
    }

    private fun show() {
        list.removeAllViews()
        if (!store.allowed()) {
            text("Виджетам нужен доступ к календарю телефона. Приложение только читает события и не выходит в интернет.")
            add(Button(this).apply {
                text = "Разрешить доступ"
                setOnClickListener { requestPermissions(arrayOf(Manifest.permission.READ_CALENDAR), 0) }
            }, WRAP_CONTENT)
            return
        }
        val calendars = try {
            store.calendars()
        } catch (_: Exception) {
            return text("Не удалось прочитать календари телефона.")
        }
        text(
            if (calendars.isEmpty()) "На телефоне нет календарей. Подключи учётную запись в настройках телефона."
            else "Какие календари показывать в виджетах",
        )
        for ((account, group) in calendars.groupBy { it.account }) {
            text(account, small = true)
            group.forEach(::row)
        }
    }

    private fun row(cal: Cal) = add(Switch(this).apply {
        text = cal.name
        textSize = 16f
        minHeight = dp(48)
        isChecked = cal.shown
        compoundDrawablePadding = dp(12)
        setCompoundDrawablesRelativeWithIntrinsicBounds(GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(cal.color)
            setSize(dp(12), dp(12))
        }, null, null, null)
        setOnCheckedChangeListener { _, on ->
            store.setShown(cal.id, on)
            Updates.enqueue(this@MainActivity)
        }
    })

    private fun text(value: String, small: Boolean = false) = add(TextView(this).apply {
        text = value
        textSize = if (small) 13f else 16f
        alpha = if (small) 0.7f else 1f
        setPadding(0, dp(if (small) 16 else 8), 0, dp(4))
    })

    private fun add(view: View, width: Int = MATCH_PARENT) = list.addView(view, LinearLayout.LayoutParams(width, WRAP_CONTENT))

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
