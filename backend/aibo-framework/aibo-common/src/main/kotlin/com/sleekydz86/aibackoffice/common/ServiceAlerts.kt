package com.sleekydz86.aibackoffice.common

enum class AlertLevel { INFO, WARN, ERROR }

data class ServiceAlert(
    val key: String,
    val level: AlertLevel,
    val title: String,
    val lines: List<String> = emptyList(),
)

fun interface ServiceAlerts {
    fun send(alert: ServiceAlert)

    companion object {
        val NONE: ServiceAlerts = ServiceAlerts { }

        fun maskEmail(email: String): String {
            val at = email.indexOf('@')
            if (at <= 0) return "***"
            val name = email.substring(0, at)
            return name.take(2) + "***" + email.substring(at)
        }
    }
}
