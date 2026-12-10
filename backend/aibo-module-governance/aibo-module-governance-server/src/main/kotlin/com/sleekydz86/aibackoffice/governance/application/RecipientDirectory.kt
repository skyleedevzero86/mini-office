package com.sleekydz86.aibackoffice.governance.application

fun interface RecipientDirectory {
    fun requireActive(userId: String)

    companion object {
        val ANY: RecipientDirectory = RecipientDirectory { }
    }
}
