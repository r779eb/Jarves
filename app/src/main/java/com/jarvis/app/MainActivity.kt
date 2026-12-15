package com.jarvis.app

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = getSharedPreferences("jarvis_prefs", Context.MODE_PRIVATE)

        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 48, 40, 48)
        }

        val title = TextView(this).apply {
            text = "JARVIS BOSHQARUVI"
            textSize = 22f
            setPadding(0, 0, 0, 24)
        }

        val btnPerm = Button(this).apply {
            text = "1. Ruxsatlarni berish"
            setOnClickListener {
                val perms = mutableListOf(
                    Manifest.permission.RECORD_AUDIO,
                    Manifest.permission.READ_CONTACTS,
                    Manifest.permission.CALL_PHONE,
                    Manifest.permission.CAMERA
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    perms.add(Manifest.permission.BLUETOOTH_CONNECT)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    requestPermissions(perms.toTypedArray(), 101)
                }
            }
        }

        val btnAccess = Button(this).apply {
            text = "2. Accessibility (ekran boshqaruvi)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
        }

        val btnNotif = Button(this).apply {
            text = "3. Bildirishnomalar ruxsati"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        val btnStart = Button(this).apply {
            text = "4. Jarvisni ishga tushirish"
            setOnClickListener {
                val intent = Intent(this@MainActivity, ListenService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    startForegroundService(intent)
                } else {
                    startService(intent)
                }
                Toast.makeText(this@MainActivity, "Jarvis ishga tushdi", Toast.LENGTH_SHORT).show()
            }
        }

        val micLabel = TextView(this).apply {
            val current = prefs.getInt("mic_threshold", 1400)
            text = "\nMikrofon sezgirligi: $current (past = sezgirroq)"
        }

        val micRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val btnSensitive = Button(this).apply {
            text = "Sezgir (900)"
            setOnClickListener {
                prefs.edit().putInt("mic_threshold", 900).apply()
                micLabel.text = "\nMikrofon sezgirligi: 900 (sezgir)"
            }
        }

        val btnNormal = Button(this).apply {
            text = "O'rtacha (1400)"
            setOnClickListener {
                prefs.edit().putInt("mic_threshold", 1400).apply()
                micLabel.text = "\nMikrofon sezgirligi: 1400 (o'rtacha)"
            }
        }

        val btnLoud = Button(this).apply {
            text = "Shovqinli (2200)"
            setOnClickListener {
                prefs.edit().putInt("mic_threshold", 2200).apply()
                micLabel.text = "\nMikrofon sezgirligi: 2200 (shovqinli joy)"
            }
        }

        micRow.addView(btnSensitive)
        micRow.addView(btnNormal)
        micRow.addView(btnLoud)

        val apiLabel = TextView(this).apply {
            text = "\nAI API kaliti (Groq gsk_... yoki Gemini AIza...):"
        }

        val apiInput = EditText(this).apply {
            hint = "gsk_... yoki AIza..."
            setText(AiAssistant.getApiKey(this@MainActivity))
        }

        val btnSaveKey = Button(this).apply {
            text = "API kalitni saqlash"
            setOnClickListener {
                AiAssistant.saveApiKey(this@MainActivity, apiInput.text.toString())
                Toast.makeText(this@MainActivity, "API kalit saqlandi", Toast.LENGTH_SHORT).show()
            }
        }

        root.addView(title)
        root.addView(btnPerm)
        root.addView(btnAccess)
        root.addView(btnNotif)
        root.addView(btnStart)
        root.addView(micLabel)
        root.addView(micRow)
        root.addView(apiLabel)
        root.addView(apiInput)
        root.addView(btnSaveKey)

        scroll.addView(root)
        setContentView(scroll)
    }
}
