package com.sleekydz86.aibackoffice.agent.infrastructure.persistence

import com.sleekydz86.aibackoffice.agent.application.ConversationStore
import com.sleekydz86.aibackoffice.agent.application.LlmUsage
import com.sleekydz86.aibackoffice.agent.application.StoredInvocation
import com.sleekydz86.aibackoffice.agent.domain.ChatMessage
import com.sleekydz86.aibackoffice.agent.domain.Conversation
import com.sleekydz86.aibackoffice.agent.domain.MessageRole
import com.sleekydz86.aibackoffice.agent.domain.ToolInvocationRecord
import com.sleekydz86.aibackoffice.common.Zones
import java.time.Clock
import java.time.LocalDateTime
import org.springframework.stereotype.Component

@Component
class MybatisConversationStore(
    private val mapper: ConversationMapper,
    private val clock: Clock = Zones.SEOUL_CLOCK,
) : ConversationStore {

    override fun insert(conversation: Conversation) {
        mapper.insert(conversation)
    }

    override fun find(id: String): Conversation? = mapper.selectById(id)

    override fun listByUser(userId: String, limit: Int): List<Conversation> = mapper.selectByUser(userId, limit)

    override fun insertMessage(conversationId: String, role: MessageRole, content: String, usage: LlmUsage?): Long {
        val key = GeneratedKey()
        mapper.insertMessage(
            conversationId,
            role,
            content,
            usage?.inputTokens,
            usage?.outputTokens,
            usage?.model?.take(MAX_MODEL),
            LocalDateTime.now(clock),
            key,
        )
        return key.id ?: throw IllegalStateException("메시지 번호를 받지 못했습니다.")
    }

    override fun messages(conversationId: String): List<ChatMessage> = mapper.selectMessages(conversationId)

    override fun recentMessages(conversationId: String, limit: Int): List<ChatMessage> =
        mapper.selectRecentMessages(conversationId, limit).reversed()

    override fun insertInvocation(record: ToolInvocationRecord) {
        mapper.insertInvocation(record, LocalDateTime.now(clock))
    }

    override fun invocations(messageIds: Collection<Long>): List<StoredInvocation> {
        if (messageIds.isEmpty()) return emptyList()
        return mapper.selectInvocations(messageIds)
    }

    companion object {
        private const val MAX_MODEL = 100
    }
}
