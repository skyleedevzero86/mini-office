package com.sleekydz86.aibackoffice.agent.support

import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface AgentTestMapper {

    fun deleteToolInvocations(): Int

    fun deleteMessages(): Int

    fun deleteConversations(): Int

    fun selectMessageRows(@Param("conversationId") conversationId: String): List<Map<String, Any?>>

    fun selectInvocationRows(@Param("conversationId") conversationId: String): List<Map<String, Any?>>

    fun selectDistinctTraceIds(): List<String>
}
