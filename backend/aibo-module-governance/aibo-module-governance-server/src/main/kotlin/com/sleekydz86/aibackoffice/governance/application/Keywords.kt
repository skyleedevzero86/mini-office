package com.sleekydz86.aibackoffice.governance.application

object Keywords {
    private const val MAX_LENGTH = 100

    fun likePattern(raw: String?): String? {
        val keyword = raw?.trim()?.take(MAX_LENGTH)?.takeIf { it.isNotEmpty() } ?: return null
        return "%" + keyword.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
    }
}
