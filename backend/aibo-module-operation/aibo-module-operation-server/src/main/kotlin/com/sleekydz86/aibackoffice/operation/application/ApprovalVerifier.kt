package com.sleekydz86.aibackoffice.operation.application

import com.sleekydz86.aibackoffice.framework.security.core.LoginUser

data class ApprovalExpectation(
    val tools: Set<String>,
    val targetName: String? = null,
    val targetId: Long? = null,
    val targetTools: Set<String> = tools,
)

fun interface ApprovalVerifier {
    fun verify(user: LoginUser, approvalId: Long, expectation: ApprovalExpectation)

    companion object {
        val TRUSTING: ApprovalVerifier = ApprovalVerifier { _, _, _ -> }

        val URGENT_DRAFT = ApprovalExpectation(setOf("schedule_create_urgent_draft"))
        val PUBLISH = ApprovalExpectation(setOf("schedule_publish_slot"))
        val CANCEL = ApprovalExpectation(setOf("schedule_cancel_slot"))
        val UNPUBLISH = ApprovalExpectation(setOf("revert_change"))
        val HIDE = ApprovalExpectation(setOf("exposure_hide_content"))
        val RESTORE = ApprovalExpectation(setOf("exposure_restore_content", "revert_change"), targetTools = setOf("exposure_restore_content"))
    }
}
