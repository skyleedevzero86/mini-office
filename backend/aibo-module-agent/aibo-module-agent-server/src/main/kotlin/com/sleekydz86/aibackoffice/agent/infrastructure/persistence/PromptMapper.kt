package com.sleekydz86.aibackoffice.agent.infrastructure.persistence

import com.sleekydz86.aibackoffice.agent.domain.PromptTemplate
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface PromptMapper {

    fun selectActive(@Param("name") name: String): PromptTemplate?

    fun selectById(@Param("id") id: Long): PromptTemplate?
}
