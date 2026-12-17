package com.jarvis.app
import android.content.Context
object JarvisCommandCenter {
  fun buildSystemStatus(context: Context): String {
    val memCount = DigitalMemory.getAll(context).size
    val incognito = if (DigitalMemory.isIncognito(context)) "YONIQ" else "OCHIQ"
    val openTasks = LifeManagerStore.getAll(context).count { !it.done }
    val rulesCount = AutomationEngine.getRules(context).count { it.enabled }
    val projectsCount = DigitalTwinWorkspace.getProjects(context).size
    val finance = PersonalFinancialIntelligence.buildReport(context)
    val quality = SelfImprovementFeedbackLoop.buildQualityReport(context)
    return "JARVIS HOLATI: Xotira=$memCount (incognito=$incognito), Vazifalar=$openTasks, Faol qoidalar=$rulesCount, Loyihalar=$projectsCount. $finance $quality"
  }
}
