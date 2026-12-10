package com.sleekydz86.aibackoffice.auth.application

import com.sleekydz86.aibackoffice.auth.domain.User
import com.sleekydz86.aibackoffice.common.Zones
import io.swagger.v3.oas.annotations.media.ArraySchema
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDateTime
import java.time.OffsetDateTime

@Schema(description = "사용자 한 명의 계정 정보와 역할, 권한, 담당 채널입니다.")
data class UserView(
    @field:Schema(description = "사용자 번호입니다.", example = "1")
    val id: Long,
    @field:Schema(description = "로그인 이메일입니다.", example = "admin@demo.local")
    val email: String,
    @field:Schema(description = "이름입니다.", example = "관리자")
    val name: String,
    @field:Schema(description = "소속 팀 이름입니다. 팀이 없으면 null 입니다.", example = "서비스운영팀", nullable = true)
    val team: String?,
    @field:Schema(
        description = "계정 상태입니다. PENDING 가입 승인 대기, ACTIVE 사용 중, SUSPENDED 정지, LOCKED 잠김, WITHDRAWN 탈퇴입니다. ACTIVE 일 때만 로그인할 수 있습니다.",
        allowableValues = ["PENDING", "ACTIVE", "SUSPENDED", "LOCKED", "WITHDRAWN"],
        example = "ACTIVE",
    )
    val status: String,
    @field:ArraySchema(
        arraySchema = Schema(description = "가진 역할 코드 목록입니다. 알파벳 순서로 정렬합니다.", example = "[\"ADMIN\"]"),
        schema = Schema(
            description = "역할 코드입니다. VIEWER 조회, CONTENT_OPERATOR 콘텐츠 운영, SCHEDULER 편성, ISSUE_MANAGER 이슈 대응, APPROVER 승인, ADMIN 관리자입니다.",
            allowableValues = ["VIEWER", "CONTENT_OPERATOR", "SCHEDULER", "ISSUE_MANAGER", "APPROVER", "ADMIN"],
        ),
    )
    val roles: List<String>,
    @field:ArraySchema(
        arraySchema = Schema(description = "가진 역할들의 권한 코드를 합친 목록입니다. 알파벳 순서로 정렬합니다.", example = "[\"content:read\", \"policy:write\"]"),
        schema = Schema(
            description = "권한 코드입니다.",
            allowableValues = [
                "content:read", "content:write", "schedule:read", "schedule:draft", "schedule:publish",
                "issue:read", "issue:write", "exposure:write", "approval:decide", "audit:read", "policy:write",
            ],
        ),
    )
    val perms: List<String>,
    @field:ArraySchema(
        arraySchema = Schema(description = "담당 채널 코드 목록입니다. 알파벳 순서로 정렬합니다.", example = "[\"OCN\", \"TVN\"]"),
        schema = Schema(description = "채널 코드입니다. 기본 데이터에는 TVN, OCN, JTBC, MNET 이 있습니다.", example = "TVN"),
    )
    val scopes: List<String>,
    @field:Schema(description = "사원번호입니다. 회원 가입으로 만든 계정에만 있고 기본 데모 계정은 null 입니다.", example = "E20261201", nullable = true)
    val employeeNo: String? = null,
    @field:Schema(description = "연락처입니다. 없으면 null 입니다.", example = "010-1234-5678", nullable = true)
    val phone: String? = null,
    @field:Schema(description = "직급입니다. 없으면 null 입니다.", example = "선임", nullable = true)
    val position: String? = null,
    @field:Schema(description = "계정을 만든 시각입니다. 서울 시간대 기준입니다.", example = "2026-12-02T15:00:00+09:00")
    val createdAt: OffsetDateTime? = null,
    @field:Schema(description = "가입 승인 시각입니다. 승인 절차를 거치지 않은 계정이면 null 입니다.", example = "2026-12-02T16:30:00+09:00", nullable = true)
    val approvedAt: OffsetDateTime? = null,
    @field:Schema(description = "탈퇴 시각입니다. 탈퇴하지 않았으면 null 입니다.", example = "2026-12-20T09:00:00+09:00", nullable = true)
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

@Schema(description = "로그인이나 재발급으로 받은 토큰과 사용자 정보입니다.")
data class TokenResponse(
    @field:Schema(
        description = "액세스 토큰입니다. 다른 주소를 부를 때 Authorization 머리글에 Bearer 뒤에 붙여 보냅니다. 기본 30분 동안 쓸 수 있습니다.",
        example = "********",
    )
    val accessToken: String,
    @field:Schema(description = "리프레시 토큰입니다. 토큰 재발급 주소에 보내 새 토큰을 받습니다. 기본 7일 동안 쓸 수 있고 한 번 쓰면 폐기됩니다.", example = "********")
    val refreshToken: String,
    @field:Schema(description = "액세스 토큰이 끝나기까지 남은 초입니다.", example = "1800")
    val expiresIn: Long,
    @field:Schema(description = "로그인한 사용자 정보입니다.")
    val user: UserView,
)

@Schema(description = "역할 하나와 그 역할이 가진 권한입니다.")
data class RoleView(
    @field:Schema(
        description = "역할 코드입니다. VIEWER 조회, CONTENT_OPERATOR 콘텐츠 운영, SCHEDULER 편성, ISSUE_MANAGER 이슈 대응, APPROVER 승인, ADMIN 관리자입니다.",
        allowableValues = ["VIEWER", "CONTENT_OPERATOR", "SCHEDULER", "ISSUE_MANAGER", "APPROVER", "ADMIN"],
        example = "SCHEDULER",
    )
    val code: String,
    @field:Schema(description = "역할 이름입니다.", example = "편성")
    val name: String,
    @field:ArraySchema(
        arraySchema = Schema(description = "이 역할이 가진 권한 코드 목록입니다. 알파벳 순서로 정렬합니다.", example = "[\"content:read\", \"issue:read\", \"schedule:draft\", \"schedule:publish\", \"schedule:read\"]"),
        schema = Schema(
            description = "권한 코드입니다.",
            allowableValues = [
                "content:read", "content:write", "schedule:read", "schedule:draft", "schedule:publish",
                "issue:read", "issue:write", "exposure:write", "approval:decide", "audit:read", "policy:write",
            ],
        ),
    )
    val permissions: List<String>,
)

@Schema(description = "팀 하나입니다.")
data class TeamView(
    @field:Schema(description = "팀 번호입니다. 회원 가입 때 teamId 로 보냅니다.", example = "2")
    val id: Long,
    @field:Schema(description = "팀 이름입니다. 기본 데이터에는 콘텐츠운영팀, 편성팀, 서비스운영팀이 있습니다.", example = "편성팀")
    val name: String,
)

@Schema(description = "사내 사용자 명부의 한 줄입니다. 이메일과 연락처는 담지 않습니다.")
data class DirectoryEntry(
    @field:Schema(description = "사용자 번호입니다.", example = "2")
    val id: Long,
    @field:Schema(description = "이름입니다.", example = "편성 담당")
    val name: String,
    @field:Schema(description = "소속 팀 이름입니다. 팀이 없으면 null 입니다.", example = "편성팀", nullable = true)
    val team: String?,
    @field:Schema(description = "직급입니다. 없으면 null 입니다.", example = "선임", nullable = true)
    val position: String?,
)

@Schema(description = "회원 가입 신청 결과입니다.")
data class SignupView(
    @field:Schema(description = "만든 사용자 번호입니다.", example = "8")
    val id: Long,
    @field:Schema(description = "가입한 이메일입니다. 소문자로 바꾼 값입니다.", example = "newuser@demo.local")
    val email: String,
    @field:Schema(description = "이름입니다.", example = "김편성")
    val name: String,
    @field:Schema(description = "계정 상태입니다. 가입 직후에는 언제나 PENDING 승인 대기입니다.", allowableValues = ["PENDING"], example = "PENDING")
    val status: String,
)
