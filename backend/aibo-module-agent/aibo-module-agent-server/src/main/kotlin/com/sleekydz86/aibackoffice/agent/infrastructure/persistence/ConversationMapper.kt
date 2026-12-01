package com.sleekydz86.aibackoffice.agent.infrastructure.persistence

import com.sleekydz86.aibackoffice.agent.application.StoredInvocation
import com.sleekydz86.aibackoffice.agent.domain.ChatMessage
import com.sleekydz86.aibackoffice.agent.domain.Conversation
import com.sleekydz86.aibackoffice.agent.domain.MessageRole
import com.sleekydz86.aibackoffice.agent.domain.ToolInvocationRecord
import java.time.LocalDateTime
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface ConversationMapper {

    fun insert(@Param("row") conversation: Conversation): Int

    fun selectById(@Param("id") id: String): Conversation?

    fun selectByUser(@Param("userId") userId: String, @Param("limit") limit: Int): List<Conversation>

    fun insertMessage(
        @Param("conversationId") conversationId: String,
        @Param("role") role: MessageRole,
        @Param("content") content: String,
        @Param("inputTokens") inputTokens: Int?,
        @Param("outputTokens") outputTokens: Int?,
        @Param("model") model: String?,
        @Param("createdAt") createdAt: LocalDateTime,
        @Param("key") key: GeneratedKey,
    ): Int

    fun selectMessages(@Param("conversationId") conversationId: String): List<ChatMessage>

    fun selectRecentMessages(@Param("conversationId") conversationId: String, @Param("limit") limit: Int): List<ChatMessage>

    fun insertInvocation(@Param("row") record: ToolInvocationRecord, @Param("createdAt") createdAt: LocalDateTime): Int

    fun selectInvocations(@Param("messageIds") messageIds: Collection<Long>): List<StoredInvocation>
}
