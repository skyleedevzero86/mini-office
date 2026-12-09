package com.sleekydz86.aibackoffice.operation.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.LocalDateTime

enum class NoticeAudience { BACKOFFICE, ALL }

@Entity
@Table(name = "notices")
class Notice(
    @Column(nullable = false, length = 200)
    var title: String,
    @Column(nullable = false, columnDefinition = "text")
    var body: String,
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    var audience: NoticeAudience,
    @Column(name = "author_id", nullable = false, length = 100)
    var authorId: String,
    @Column(name = "author_name", nullable = false, length = 100)
    var authorName: String,
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(nullable = false, columnDefinition = "tinyint(1)")
    var pinned: Boolean = false

    @Column(name = "updated_at", nullable = false)
    var updatedAt: LocalDateTime = createdAt

    @Column(name = "deleted_at")
    var deletedAt: LocalDateTime? = null

    fun requireId(): Long = id ?: throw IllegalStateException("저장되지 않은 공지입니다.")
}
