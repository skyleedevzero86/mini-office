package com.sleekydz86.aibackoffice.operation.infrastructure.persistence

import com.sleekydz86.aibackoffice.operation.domain.ContentExposure
import org.springframework.stereotype.Component

@Component
class ContentExposureStore(private val mapper: ContentExposureMapper) {

    fun isHidden(contentId: Long): Boolean = find(contentId)?.exposed == false

    fun find(contentId: Long): ContentExposure? = mapper.selectByContentId(contentId)

    fun findForUpdate(contentId: Long): ContentExposure? = mapper.selectByContentIdForUpdate(contentId)

    fun list(exposed: Boolean?, offset: Int, limit: Int, sortColumn: String, ascending: Boolean): List<ContentExposure> {
        val column = if (sortColumn in SORT_COLUMNS) sortColumn else DEFAULT_SORT
        return mapper.selectList(exposed, column, ascending, offset, limit)
    }

    fun count(exposed: Boolean?): Long = mapper.count(exposed)

    fun insert(exposure: ContentExposure) {
        mapper.insert(exposure)
    }

    fun update(exposure: ContentExposure, expectedVersion: Int): Boolean = mapper.update(exposure, expectedVersion) == 1

    companion object {
        private const val DEFAULT_SORT = "updatedAt"
        private val SORT_COLUMNS = setOf("updatedAt", "contentId")
    }
}
