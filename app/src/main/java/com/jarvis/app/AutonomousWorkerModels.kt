package com.jarvis.app
enum class TaskCategory { FULL_AUTO, AI_ASSISTED, HUMAN_REQUIRED }
enum class WorkerStatus { NEW, PENDING, IN_PROGRESS, WAITING_APPROVAL, COMPLETED, FAILED }
data class ConnectedPlatform(val id: String, val name: String, val type: String, val baseUrl: String, val authType: String, val connected: Boolean)
data class WorkerTask(val id: String, val title: String, val platformId: String, val deadline: String, val category: TaskCategory, val status: WorkerStatus, val requirements: String, val outputFormat: String, val outputFilePath: String, val lastError: String, val updatedAt: Long)
data class WorkerAuditRecord(val timestamp: Long, val taskId: String, val action: String, val detail: String, val success: Boolean)
