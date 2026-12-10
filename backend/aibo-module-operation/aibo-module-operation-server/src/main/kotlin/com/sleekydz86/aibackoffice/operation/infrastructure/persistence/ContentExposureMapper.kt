package com.sleekydz86.aibackoffice.operation.infrastructure.persistence

import com.sleekydz86.aibackoffice.operation.domain.ContentExposure
import org.apache.ibatis.annotations.Mapper
import org.apache.ibatis.annotations.Param

@Mapper
interface ContentExposureMapper {

    fun selectByContentId(@Param("contentId") contentId: Long): ContentExposure?

    fun selectByContentIdForUpdate(@Param("contentId") contentId: Long): ContentExposure?

    fun selectList(
        @Param("exposed") exposed: Boolean?,
        @Param("sortColumn") sortColumn: String,
        @Param("ascending") ascending: Boolean,
        @Param("offset") offset: Int,
        @Param("limit") limit: Int,
    ): List<ContentExposure>

    fun count(@Param("exposed") exposed: Boolean?): Long

    fun insert(@Param("row") exposure: ContentExposure): Int

    fun update(@Param("row") exposure: ContentExposure, @Param("expectedVersion") expectedVersion: Int): Int
}
