package com.jarvis.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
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
        info.text = "1. Mikrofon ruxsatini bering\n2. Maxsus imkoniyatlarda Jarvis'ni yoqing\n3. Jarvis'ni ishga tushiring"
        info.textSize = 18f
        layout.addView(info)

        try {
            val micButton = Button(this)
            micButton.text = "1. Mikrofon ruxsati"
            micButton.setOnClickListener {
                val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    perms.add(Manifest.permission.POST_NOTIFICATIONS)
                }
                ActivityCompat.requestPermissions(this, perms.toTypedArray(), 1)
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
                val granted = ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    val intent = Intent(this, ListenService::class.java)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        startForegroundService(intent)
                    } else {
                        startService(intent)
                    }
                    info.text = "Jarvis ishlayapti. 'Jarvis' deb ayting."
                } else {
                    info.text = "Avval mikrofon ruxsatini bering."
                }
            }
            layout.addView(startButton)
        } catch (e: Throwable) {
            info.text = "Xato: ${e.javaClass.simpleName}: ${e.message}"
        }

        setContentView(layout)
    }
}
