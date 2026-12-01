package com.sleekydz86.aibackoffice.agent.infrastructure.persistence

import com.sleekydz86.aibackoffice.agent.application.PromptStore
import com.sleekydz86.aibackoffice.agent.domain.PromptTemplate
import org.springframework.stereotype.Component

@Component
class MybatisPromptStore(private val mapper: PromptMapper) : PromptStore {

    override fun active(name: String): PromptTemplate? = mapper.selectActive(name)

    override fun find(id: Long): PromptTemplate? = mapper.selectById(id)
}
