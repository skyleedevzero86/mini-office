package com.sleekydz86.aibackoffice.governance.infrastructure.persistence

import com.sleekydz86.aibackoffice.governance.domain.ToolPolicy
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface ToolPolicyMapper {

    fun selectAll(): List<ToolPolicy>

    fun selectByName(@Param("toolName") toolName: String): ToolPolicy?

    fun selectByNameForUpdate(@Param("toolName") toolName: String): ToolPolicy?

    fun update(@Param("row") policy: ToolPolicy): Int
}
