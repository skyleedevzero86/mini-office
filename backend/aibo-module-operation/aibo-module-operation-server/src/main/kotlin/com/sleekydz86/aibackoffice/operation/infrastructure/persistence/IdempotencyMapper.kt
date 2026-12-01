package com.sleekydz86.aibackoffice.operation.infrastructure.persistence

import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface IdempotencyMapper {

    fun selectByKey(@Param("key") key: String): StoredResponse?

    fun insert(
        @Param("key") key: String,
        @Param("requestHash") requestHash: String,
        @Param("status") status: Int,
        @Param("body") body: String,
    ): Int
}
