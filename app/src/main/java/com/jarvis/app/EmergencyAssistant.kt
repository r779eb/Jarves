package com.jarvis.app

import android.content.Context
import org.json.JSONObject

data class EmergencyProfile(
    val contactName: String,
    val contactPhone: String,
    val emergencyNote: String
)

object EmergencyAssistant {

    private const val PREFS_NAME = "jarvis_prefs"
    private const val KEY_CONTACT_NAME = "emergency_contact_name"
    private const val KEY_CONTACT_PHONE = "emergency_contact_phone"
    private const val KEY_NOTE = "emergency_note"

    fun saveProfile(context: Context, name: String, phone: String, note: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CONTACT_NAME, name.trim())
            .putString(KEY_CONTACT_PHONE, phone.trim())
            .putString(KEY_NOTE, note.trim())
            .apply()
    }

    fun getProfile(context: Context): EmergencyProfile {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return EmergencyProfile(
            contactName = prefs.getString(KEY_CONTACT_NAME, "")?.trim().orEmpty(),
            contactPhone = prefs.getString(KEY_CONTACT_PHONE, "")?.trim().orEmpty(),
            emergencyNote = prefs.getString(KEY_NOTE, "")?.trim().orEmpty()
        )
    }

    fun buildOfflineSummary(context: Context): String {
        val p = getProfile(context)
        val contactPart = if (p.contactName.isNotEmpty() || p.contactPhone.isNotEmpty()) {
            "Favqulodda kontakt: ${p.contactName.ifEmpty { "Ko'rsatilmagan" }} (${p.contactPhone.ifEmpty { "raqam yo'q" }})."
        } else {
            "Favqulodda kontakt hali saqlanmagan."
        }
        val notePart = if (p.emergencyNote.isNotEmpty()) {
            "Eslatma: ${p.emergencyNote}."
        } else {
            "Qo'shimcha favqulodda ma'lumot saqlanmagan."
        }
        val servicesPart = "Tez yordam xizmatlari: 103 (Tibbiy), 102 (IIO), 101 (FVV)."
        return "$contactPart $notePart $servicesPart (Eslatma: tibbiy tashxis qo'yilmaydi va avtomatik qo'ng'iroq qilindi deb hisoblanmaydi.)"
    }

    fun exportJson(context: Context): String {
        val p = getProfile(context)
        return JSONObject().apply {
            put("contactName", p.contactName)
            put("contactPhone", p.contactPhone)
            put("emergencyNote", p.emergencyNote)
        }.toString()
    }
}
