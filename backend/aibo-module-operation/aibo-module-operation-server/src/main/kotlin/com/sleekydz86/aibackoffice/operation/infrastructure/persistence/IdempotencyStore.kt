package com.sleekydz86.aibackoffice.operation.infrastructure.persistence

import org.springframework.stereotype.Component

data class StoredResponse(val requestHash: String, val status: Int, val body: String?)

@Component
class IdempotencyStore(private val mapper: IdempotencyMapper) {

    fun find(key: String): StoredResponse? = mapper.selectByKey(key)

    fun insert(key: String, requestHash: String, status: Int, body: String) {
        mapper.insert(key, requestHash, status, body)
    }
}
