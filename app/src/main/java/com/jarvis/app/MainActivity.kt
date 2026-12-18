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

        val btnStart = Button(this).apply {
            text = "3. Jarvisni ishga tushirish"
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

        val btnNotif = Button(this).apply {
            text = "4. Bildirishnomalarni o'qishga ruxsat"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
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

        val emProfile = EmergencyAssistant.getProfile(this)
        val emLabel = TextView(this).apply {
            text = "\nFavqulodda kontakt (ovozda: \"favqulodda\" yoki \"favqulodda qo'ng'iroq\"):"
        }
        val emName = EditText(this).apply {
            hint = "Ism (masalan: Ona)"
            setText(emProfile.contactName)
        }
        val emPhone = EditText(this).apply {
            hint = "Telefon raqami"
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            setText(emProfile.contactPhone)
        }
        val emNote = EditText(this).apply {
            hint = "Qo'shimcha ma'lumot (ixtiyoriy)"
            setText(emProfile.emergencyNote)
        }
        val btnEmergency = Button(this).apply {
            text = "Favqulodda kontaktni saqlash"
            setOnClickListener {
                EmergencyAssistant.saveProfile(
                    this@MainActivity,
                    emName.text.toString(),
                    emPhone.text.toString(),
                    emNote.text.toString()
                )
                Toast.makeText(this@MainActivity, "Favqulodda kontakt saqlandi", Toast.LENGTH_SHORT).show()
            }
        }

        root.addView(title)
        root.addView(btnPerm)
        root.addView(btnAccess)
        root.addView(btnStart)
        root.addView(btnNotif)
        root.addView(micLabel)
        root.addView(micRow)
        root.addView(apiLabel)
        root.addView(apiInput)
        root.addView(btnSaveKey)
        root.addView(emLabel)
        root.addView(emName)
        root.addView(emPhone)
        root.addView(emNote)
        root.addView(btnEmergency)

        val memHeader = TextView(this).apply {
            text = "\n--- DIGITAL MEMORY (XOTIRA) ---"
        }

        val incognitoStatus = TextView(this).apply {
            val inc = DigitalMemory.isIncognito(this@MainActivity)
            text = if (inc) "Rejim: Vaqtincha eslab qolmaslik YONIQ" else "Rejim: Oddiy (eslab qolish faol)"
        }

        val btnToggleIncognito = Button(this).apply {
            text = if (DigitalMemory.isIncognito(this@MainActivity)) {
                "Eslab qolishni yoqish"
            } else {
                "Vaqtincha eslab qolmaslikni yoqish"
            }
            setOnClickListener {
                val next = !DigitalMemory.isIncognito(this@MainActivity)
                DigitalMemory.setIncognito(this@MainActivity, next)
                incognitoStatus.text = if (next) {
                    "Rejim: Vaqtincha eslab qolmaslik YONIQ"
                } else {
                    "Rejim: Oddiy (eslab qolish faol)"
                }
                text = if (next) "Eslab qolishni yoqish" else "Vaqtincha eslab qolmaslikni yoqish"
                Toast.makeText(
                    this@MainActivity,
                    if (next) "Vaqtincha eslab qolmaslik yoqildi" else "Eslab qolish yoqildi",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val memTitleInput = EditText(this).apply {
            hint = "Xotira sarlavhasi (masalan: Loyiha)"
        }

        val memContentInput = EditText(this).apply {
            hint = "Eslab qolish kerak bo'lgan ma'lumot..."
        }

        val memListView = TextView(this).apply {
            text = formatMemoriesText(DigitalMemory.getAll(this@MainActivity))
        }

        val btnAddMem = Button(this).apply {
            text = "Xotiraga saqlash"
            setOnClickListener {
                if (DigitalMemory.isIncognito(this@MainActivity)) {
                    Toast.makeText(this@MainActivity, "Vaqtincha eslab qolmaslik rejimi yoqilgan", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val saved = DigitalMemory.addMemory(
                    this@MainActivity,
                    memTitleInput.text.toString(),
                    memContentInput.text.toString()
                )
                if (saved) {
                    memTitleInput.setText("")
                    memContentInput.setText("")
                    memListView.text = formatMemoriesText(DigitalMemory.getAll(this@MainActivity))
                    Toast.makeText(this@MainActivity, "Xotiraga saqlandi", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@MainActivity, "Ma'lumot kiriting", Toast.LENGTH_SHORT).show()
                }
            }
        }

        val btnExportMem = Button(this).apply {
            text = "Xotirani eksport qilish (JSON)"
            setOnClickListener {
                val jsonText = DigitalMemory.exportAsJson(this@MainActivity)
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/json"
                    putExtra(Intent.EXTRA_TEXT, jsonText)
                }
                startActivity(Intent.createChooser(shareIntent, "Xotira JSON eksport"))
            }
        }

        val btnDeleteLastMem = Button(this).apply {
            text = "Oxirgi xotirani o'chirish"
            setOnClickListener {
                val first = DigitalMemory.getAll(this@MainActivity).firstOrNull()
                if (first != null) {
                    DigitalMemory.deleteMemory(this@MainActivity, first.id)
                    memListView.text = formatMemoriesText(DigitalMemory.getAll(this@MainActivity))
                    Toast.makeText(this@MainActivity, "O'chirildi: ${first.title}", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@MainActivity, "Xotira bo'sh", Toast.LENGTH_SHORT).show()
                }
            }
        }

        root.addView(memHeader)
        root.addView(incognitoStatus)
        root.addView(btnToggleIncognito)
        root.addView(memTitleInput)
        root.addView(memContentInput)
        root.addView(btnAddMem)
        root.addView(btnDeleteLastMem)
        root.addView(btnExportMem)
        root.addView(memListView)

        scroll.addView(root)
        setContentView(scroll)
    }

    private fun formatMemoriesText(items: List<MemoryItem>): String {
        if (items.isEmpty()) return "\nSaqlangan xotiralar yo'q."
        val sb = StringBuilder("\nSaqlangan xotiralar (${items.size}):\n")
        for (item in items.take(10)) {
            sb.append("• ${item.title}: ${item.content}\n")
        }
        return sb.toString()
    }

    private fun formatTasksAndTips(context: Context): String {
        val tasks = LifeManagerStore.getAll(context)
        val tips = LifeManagerStore.getPredictions(context)
        val sb = StringBuilder()
        sb.append("\nTavsiya/Ogohlantirish: ").append(tips.firstOrNull().orEmpty()).append("\n")
        if (tasks.isEmpty()) {
            sb.append("Vazifalar yo'q.\n")
        } else {
            sb.append("Vazifalar (${tasks.size}):\n")
            for (t in tasks.take(8)) {
                val mark = if (t.done) "[x]" else "[ ]"
                sb.append("$mark ${t.title} (${t.category})\n")
            }
        }
        return sb.toString()
    }

    private fun formatRulesText(rules: List<AutomationRule>): String {
        if (rules.isEmpty()) return "\nAvtomatlashtirish qoidalari yo'q."
        val sb = StringBuilder("\nQoidalar (${rules.size}):\n")
        for (r in rules.take(8)) {
            val state = if (r.enabled) "ON" else "OFF"
            sb.append("[$state] ${r.triggerKeyword} -> ${r.actionSummary}\n")
        }
        return sb.toString()
    }

    private fun formatProjectsText(context: Context): String {
        val projects = DigitalTwinWorkspace.getProjects(context)
        val report = DigitalTwinWorkspace.buildSummaryReport(context)
        val sb = StringBuilder("\n$report\n")
        for (p in projects.take(6)) {
            sb.append("• [${p.status}] ${p.name} -> ${p.nextStep}\n")
        }
        return sb.toString()
    }

    private fun formatAgentAndFeedbackText(context: Context): String {
        val pending = UniversalActionAgent.getPending(context)
        val pLine = if (pending != null) "Kutilayotgan amal: ${pending.target}" else "Kutilayotgan amal yo'q."
        val lastLog = UniversalActionAgent.getAuditLog(context).firstOrNull()
        val lLine = if (lastLog != null) "Oxirgi amal: [${lastLog.status}] ${lastLog.target}" else "Amal jurnali bo'sh."
        val qLine = SelfImprovementFeedbackLoop.buildQualityReport(context)
        return "\n$pLine\n$lLine\n$qLine\n"
    }
}
