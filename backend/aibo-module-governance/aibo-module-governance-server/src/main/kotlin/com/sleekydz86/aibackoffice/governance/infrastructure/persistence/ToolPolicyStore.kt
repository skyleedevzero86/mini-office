package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.governance.domain.ToolPolicy
import org.springframework.stereotype.Component

@Component
class ToolPolicyStore(private val mapper: ToolPolicyMapper) {

    fun findAll(): List<ToolPolicy> = mapper.selectAll()

    fun find(toolName: String): ToolPolicy? = mapper.selectByName(toolName)

    fun findForUpdate(toolName: String): ToolPolicy? = mapper.selectByNameForUpdate(toolName)

    fun update(policy: ToolPolicy) {
        mapper.update(policy)
    }
}
