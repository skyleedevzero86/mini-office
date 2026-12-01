package com.sleekydz86.aibackoffice.auth.application

import com.sleekydz86.aibackoffice.auth.domain.User
import com.sleekydz86.aibackoffice.common.Zones
import java.time.LocalDateTime
import java.time.OffsetDateTime

data class UserView(
    val id: Long,
    val email: String,
    val name: String,
    val team: String?,
    val status: String,
    val roles: List<String>,
    val perms: List<String>,
    val scopes: List<String>,
    val employeeNo: String? = null,
    val phone: String? = null,
    val position: String? = null,
    val createdAt: OffsetDateTime? = null,
    val approvedAt: OffsetDateTime? = null,
    val withdrawnAt: OffsetDateTime? = null,
) {
    companion object {
        private fun seoul(value: LocalDateTime): OffsetDateTime = value.atZone(Zones.SEOUL).toOffsetDateTime()

        fun from(user: User) = UserView(
            id = user.requireId(),
            email = user.email,
            name = user.name,
            team = user.team?.name,
            status = user.status.name,
            roles = user.roleCodes().toList(),
            perms = user.permissionCodes().toList(),
            scopes = user.channelCodes().toList(),
            employeeNo = user.employeeNo,
            phone = user.phone,
            position = user.position,
            createdAt = seoul(user.createdAt),
            approvedAt = user.approvedAt?.let(::seoul),
            withdrawnAt = user.withdrawnAt?.let(::seoul),
        )
    }
}

data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val expiresIn: Long,
    val user: UserView,
)

data class RoleView(val code: String, val name: String, val permissions: List<String>)

data class TeamView(val id: Long, val name: String)

data class DirectoryEntry(val id: Long, val name: String, val team: String?, val position: String?)

data class SignupView(val id: Long, val email: String, val name: String, val status: String)
