package com.jarvis.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.util.Locale

/**
 * Xotira, vazifalar, favqulodda, moliya va ekranni o'qish modullarini ovozli buyruqqa ulaydi.
 * Har bir javob haqiqatan bajarilgan ishni aytadi; bajarilmagan ish "bajarildi" deb aytilmaydi.
 */
object VoiceModules {

    private const val CONFIRM_TTL_MS = 60_000L
    private const val ACT_CLEAR_MEMORY = "xotirani tozalash"
    private const val ACT_EMERGENCY_CALL = "favqulodda qo'ng'iroq"

    /** Buyruq shu modullarga tegishli bo'lsa javob matnini, bo'lmasa null qaytaradi. */
    fun handle(context: Context, text: String): String? {
        val pending = UniversalActionAgent.getPending(context)
        val intent = VoiceIntents.parse(text, pending != null) ?: return null
        return execute(context, intent, pending)
    }

    private fun execute(context: Context, intent: VoiceIntent, pending: ActionAuditEntry?): String {
        return when (intent) {
            is VoiceIntent.ScreenRead -> ScreenReader.readCurrentScreen()
            is VoiceIntent.MemoryAdd -> memoryAdd(context, intent.content)
            is VoiceIntent.MemoryList -> memoryList(context)
            is VoiceIntent.MemoryClear -> memoryClear(context)
            is VoiceIntent.Incognito -> {
                DigitalMemory.setIncognito(context, intent.on)
                if (intent.on) "Eslab qolmaslik rejimi yoqildi" else "Eslab qolish yoqildi"
            }
            is VoiceIntent.TaskAdd -> taskAdd(context, intent.title)
            is VoiceIntent.TaskList -> taskList(context)
            is VoiceIntent.TaskDone -> taskDone(context, intent.query)
            is VoiceIntent.Predictions -> LifeManagerStore.getPredictions(context).joinToString(" ")
            is VoiceIntent.EmergencyInfo -> EmergencyAssistant.buildOfflineSummary(context)
            is VoiceIntent.EmergencyCall -> emergencyCall(context)
            is VoiceIntent.Expense -> addMoney(context, intent.amount, intent.title, false)
            is VoiceIntent.Income -> addMoney(context, intent.amount, intent.title, true)
            is VoiceIntent.FinanceReport -> PersonalFinancialIntelligence.buildReport(context)
            is VoiceIntent.Status -> status(context, pending)
            is VoiceIntent.Confirm -> confirm(context, pending)
            is VoiceIntent.Cancel -> UniversalActionAgent.cancelPending(context)
        }
    }

    private fun memoryAdd(context: Context, content: String): String {
        if (content.isBlank()) {
            return "Nimani eslab qolay? Masalan: eslab qol, onamning tug'ilgan kuni 5 mart"
        }
        if (DigitalMemory.isIncognito(context)) {
            return "Eslab qolmaslik rejimi yoniq, saqlamadim. Yoqish uchun: eslab qolishni yoq"
        }
        return if (DigitalMemory.addMemory(context, content.take(36), content)) {
            "Eslab qoldim"
        } else {
            "Saqlab bo'lmadi"
        }
    }

    private fun memoryList(context: Context): String {
        val items = DigitalMemory.getAll(context)
        if (items.isEmpty()) return "Xotira bo'sh"
        val sb = StringBuilder("Xotirada ${items.size} ta yozuv. ")
        items.take(3).forEachIndexed { i, m ->
            sb.append(i + 1).append(": ").append(m.content.ifBlank { m.title }.take(100)).append(". ")
        }
        return sb.toString().trim()
    }

    private fun memoryClear(context: Context): String {
        val n = DigitalMemory.getAll(context).size
        if (n == 0) return "Xotira allaqachon bo'sh"
        return UniversalActionAgent.requestConfirmation(
            context, ACT_CLEAR_MEMORY, "$n ta yozuv", "Xotiradagi barcha yozuvlar o'chiriladi"
        )
    }

    private fun taskAdd(context: Context, title: String): String {
        if (title.isBlank()) return "Qanday vazifa? Masalan: vazifa qo'sh, kechqurun dori olish"
        return if (LifeManagerStore.addTask(context, title)) "Vazifa qo'shildi: $title" else "Vazifani saqlab bo'lmadi"
    }

    private fun taskList(context: Context): String {
        val open = LifeManagerStore.getAll(context).filter { !it.done }
        if (open.isEmpty()) return "Ochiq vazifa yo'q"
        val sb = StringBuilder("${open.size} ta ochiq vazifa. ")
        open.take(5).forEachIndexed { i, t -> sb.append(i + 1).append(": ").append(t.title).append(". ") }
        return sb.toString().trim()
    }

    private fun taskDone(context: Context, query: String): String {
        val open = LifeManagerStore.getAll(context).filter { !it.done }
        if (open.isEmpty()) return "Ochiq vazifa yo'q"
        val words = query.lowercase(Locale.ROOT).split(" ").filter { it.length >= 3 }
        val target = if (words.isEmpty()) {
            if (open.size == 1) open[0] else return "Qaysi vazifa bajarildi? Nomini ayting"
        } else {
            open.map { t -> words.count { t.title.lowercase(Locale.ROOT).contains(it) } to t }
                .filter { it.first > 0 }
                .maxByOrNull { it.first }?.second
                ?: return "Bunday vazifa topilmadi"
        }
        LifeManagerStore.toggleDone(context, target.id)
        return "Bajarildi deb belgiladim: ${target.title}"
    }

    private fun emergencyCall(context: Context): String {
        val p = EmergencyAssistant.getProfile(context)
        if (p.contactPhone.isBlank()) {
            return "Favqulodda kontakt saqlanmagan. Ilovada favqulodda kontaktni kiriting"
        }
        return UniversalActionAgent.requestConfirmation(
            context, ACT_EMERGENCY_CALL, p.contactName.ifBlank { "kontakt" },
            "Terish oynasi ochiladi, qo'ng'iroq tugmasini o'zingiz bosasiz"
        )
    }

    private fun addMoney(context: Context, amount: Long?, title: String, income: Boolean): String {
        if (amount == null) return "Summani ayting, masalan: xarajat 50 ming non"
        val label = title.ifBlank { if (income) "daromad" else "xarajat" }
        val ok = PersonalFinancialIntelligence.addEntry(context, label, amount, income)
        if (!ok) return "Yozib bo'lmadi"
        val kind = if (income) "Daromad" else "Xarajat"
        return "$kind yozildi: $amount so'm, $label"
    }

    private fun status(context: Context, pending: ActionAuditEntry?): String {
        val memories = DigitalMemory.getAll(context).size
        val open = LifeManagerStore.getAll(context).count { !it.done }
        val base = "Xotirada $memories ta yozuv. Ochiq vazifa: $open."
        return if (pending != null) "$base Tasdiq kutayotgan amal: ${pending.actionType}." else base
    }

    private fun confirm(context: Context, pending: ActionAuditEntry?): String {
        if (pending == null) return "Tasdiqlanadigan amal yo'q"
        if (System.currentTimeMillis() - pending.timestamp > CONFIRM_TTL_MS) {
            UniversalActionAgent.cancelPending(context)
            return "Tasdiq muddati o'tib ketgan, amalni bekor qildim. Buyruqni qaytadan ayting"
        }
        return when (pending.actionType) {
            ACT_CLEAR_MEMORY -> {
                val all = DigitalMemory.getAll(context)
                all.forEach { DigitalMemory.deleteMemory(context, it.id) }
                UniversalActionAgent.confirmPending(context)
                "Xotira tozalandi: ${all.size} ta yozuv o'chirildi"
            }
            ACT_EMERGENCY_CALL -> {
                val phone = EmergencyAssistant.getProfile(context).contactPhone
                val dial = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", phone, null))
                if (phone.isNotBlank() && CommandRunner.startIntentSafely(context, dial)) {
                    UniversalActionAgent.confirmPending(context)
                    "Terish oynasini ochdim. Qo'ng'iroq tugmasini bosing"
                } else {
                    UniversalActionAgent.recordFailure(context, pending.actionType, pending.target, "Terish oynasi ochilmadi")
                    UniversalActionAgent.cancelPending(context)
                    "Terish oynasini ochib bo'lmadi"
                }
            }
            else -> {
                UniversalActionAgent.cancelPending(context)
                "Noma'lum amal, bekor qilindi"
            }
        }
    }
}
