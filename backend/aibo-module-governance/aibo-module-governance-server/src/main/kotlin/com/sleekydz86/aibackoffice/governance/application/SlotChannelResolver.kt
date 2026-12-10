package com.sleekydz86.aibackoffice.governance.application

import com.sleekydz86.aibackoffice.framework.security.core.LoginUser

fun interface SlotChannelResolver {
    fun channelOf(user: LoginUser, slotId: Long): String?

    companion object {
        val NONE: SlotChannelResolver = SlotChannelResolver { _, _ -> null }
    }
}
