package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.governance.domain.Notification
import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface NotificationMapper {

    fun insertAll(@Param("notifications") notifications: List<Notification>): Int

    fun selectList(
        @Param("userId") userId: String,
        @Param("perms") perms: List<String>,
        @Param("scopes") scopes: List<String>,
        @Param("unreadOnly") unreadOnly: Boolean,
        @Param("keyword") keyword: String?,
        @Param("offset") offset: Int,
        @Param("limit") limit: Int,
    ): List<Notification>

    fun count(
        @Param("userId") userId: String,
        @Param("perms") perms: List<String>,
        @Param("scopes") scopes: List<String>,
        @Param("unreadOnly") unreadOnly: Boolean,
        @Param("keyword") keyword: String?,
    ): Long

    fun countVisible(
        @Param("userId") userId: String,
        @Param("perms") perms: List<String>,
        @Param("scopes") scopes: List<String>,
        @Param("id") id: Long,
    ): Long

    fun markRead(
        @Param("userId") userId: String,
        @Param("perms") perms: List<String>,
        @Param("scopes") scopes: List<String>,
        @Param("id") id: Long,
        @Param("at") at: LocalDateTime,
    ): Int

    fun markAllRead(
        @Param("userId") userId: String,
        @Param("perms") perms: List<String>,
        @Param("scopes") scopes: List<String>,
        @Param("at") at: LocalDateTime,
    ): Int
}
