package com.custom.dynamicisland

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#111113"))
            setPadding(64, 64, 64, 64)
        }

        val title = TextView(this).apply {
            text = "Realme C67 Dynamic Island\n100% Offline • 90Hz GPU Engine"
            textSize = 20f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, 56)
        }

        val btnAccessibility = Button(this).apply {
            text = "1. Enable Dynamic Island Overlay"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnNotification = Button(this).apply {
            text = "2. Enable Notification & Media Access"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        val btnTest = Button(this).apply {
            text = "3. Test Notification Popup"
            setOnClickListener {
                sendBroadcast(Intent("com.custom.dynamicisland.NEW_NOTIFICATION").apply {
                    setPackage(packageName)
                    putExtra("title", "Realme C67 4G")
                    putExtra("text", "Dynamic Island is running smoothly at 90Hz!")
                })
            }
        }

        layout.addView(title)
        layout.addView(btnAccessibility)
        layout.addView(btnNotification)
        layout.addView(btnTest)
        setContentView(layout)
    }
}
