package com.sleekydz86.aibackoffice.governance.application

fun interface ToolPolicyCache {
    fun evict(toolName: String)

    companion object {
        val NONE: ToolPolicyCache = ToolPolicyCache { }
    }
}
