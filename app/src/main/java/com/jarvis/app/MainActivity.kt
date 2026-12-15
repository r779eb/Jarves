package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this)
        layout.orientation = LinearLayout.VERTICAL
        layout.setPadding(48, 96, 48, 48)

        val title = TextView(this)
        title.text = "Jarvis"
        title.textSize = 32f
        layout.addView(title)

        val info = TextView(this)
        info.text = "1. Ruxsatlarni bering (Mikrofon, Kontakt, Qo'ng'iroq)\n2. Maxsus imkoniyatlarda Jarvis'ni yoqing\n3. Jarvis'ni ishga tushiring"
        info.textSize = 18f
        layout.addView(info)

        val micButton = Button(this)
        micButton.text = "1. Ruxsatlarni berish"
        micButton.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val perms = mutableListOf(
                    Manifest.permission.RECORD_AUDIO,
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.CALL_PHONE
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    perms.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                requestPermissions(perms.toTypedArray(), 1)
            }
        }
        layout.addView(micButton)

        val accButton = Button(this)
        accButton.text = "2. Maxsus imkoniyatlar"
        accButton.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        layout.addView(accButton)

        val startButton = Button(this)
        startButton.text = "3. Jarvis'ni ishga tushirish"
        startButton.setOnClickListener {
            val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
            if (granted) {
                val intent = Intent(this, ListenService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
                info.text = "Jarvis ishlayapti. 'Jarvis' deb ayting."
            } else {
                info.text = "Avval ruxsatlarni bering."
            }
        }
        layout.addView(startButton)

        setContentView(layout)
    }
}
