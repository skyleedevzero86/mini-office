package com.sleekydz86.aibackoffice.auth.application

import com.sleekydz86.aibackoffice.auth.domain.User
import com.sleekydz86.aibackoffice.auth.domain.UserStatus
import com.sleekydz86.aibackoffice.auth.infrastructure.config.AuthProperties
import com.sleekydz86.aibackoffice.auth.infrastructure.persistence.RefreshTokenRepository
import com.sleekydz86.aibackoffice.auth.infrastructure.persistence.TeamRepository
import com.sleekydz86.aibackoffice.auth.infrastructure.persistence.UserRepository
import com.sleekydz86.aibackoffice.common.AlertLevel
import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.ServiceAlert
import com.sleekydz86.aibackoffice.common.ServiceAlerts
import com.sleekydz86.aibackoffice.framework.redis.core.RedisTokenRevocationChecker
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDateTime
import org.slf4j.LoggerFactory
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Schema(description = "회원 가입 신청 요청입니다. 모든 필드가 필요합니다.")
data class SignupCommand(
    @field:Schema(
        description = "로그인에 쓸 이메일입니다. 앞뒤 공백을 지우고 소문자로 바꿔 저장합니다. 형식이 맞아야 하고 200자를 넘을 수 없으며 다른 계정과 겹칠 수 없습니다.",
        example = "newuser@demo.local",
        maxLength = 200,
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val email: String?,
    @field:Schema(
        description = "비밀번호입니다. 8자 이상 72자 이하이고 글자와 숫자가 모두 들어가야 합니다.",
        example = "********",
        minLength = 8,
        maxLength = 72,
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val password: String?,
    @field:Schema(description = "이름입니다. 앞뒤 공백을 지운 뒤 100자를 넘을 수 없습니다.", example = "김편성", maxLength = 100, requiredMode = Schema.RequiredMode.REQUIRED)
    val name: String?,
    @field:Schema(
        description = "사원번호입니다. 앞뒤 공백을 지운 뒤 30자를 넘을 수 없고 다른 계정과 겹칠 수 없습니다.",
        example = "E20261201",
        maxLength = 30,
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val employeeNo: String?,
    @field:Schema(
        description = "연락처입니다. 숫자와 하이픈만 쓸 수 있고 8자 이상 20자 이하입니다.",
        example = "010-1234-5678",
        pattern = "^[0-9-]{8,20}$",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val phone: String?,
    @field:Schema(description = "직급입니다. 앞뒤 공백을 지운 뒤 50자를 넘을 수 없습니다.", example = "선임", maxLength = 50, requiredMode = Schema.RequiredMode.REQUIRED)
    val position: String?,
    @field:Schema(description = "소속 팀 번호입니다. 팀 목록 조회 주소에서 받은 id 를 보냅니다. 없는 팀이면 거절합니다.", example = "2", requiredMode = Schema.RequiredMode.REQUIRED)
    val teamId: Long?,
)

enum class MemberAction { APPROVE, SUSPEND, REACTIVATE, WITHDRAW }

@Service
class MemberService(
    private val users: UserRepository,
    private val teams: TeamRepository,
    private val refreshTokens: RefreshTokenRepository,
    private val passwordEncoder: PasswordEncoder,
    private val revocation: RedisTokenRevocationChecker,
    private val properties: AuthProperties,
    private val alerts: ServiceAlerts = ServiceAlerts.NONE,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    @Transactional(readOnly = true)
    fun teams(): List<TeamView> = teams.findAll().sortedBy { it.id }.map { TeamView(it.id ?: 0, it.name) }

    @Transactional(readOnly = true)
    fun directory(): List<DirectoryEntry> =
        users.findByStatusOrderByNameAsc(UserStatus.ACTIVE).map { DirectoryEntry(it.requireId(), it.name, it.team?.name, it.position) }

    @Transactional
    fun signup(command: SignupCommand): SignupView {
        val email = command.email?.trim()?.lowercase().orEmpty()
        if (!EMAIL.matches(email) || email.length > 200) throw invalid("이메일 형식이 올바르지 않습니다.")
        val password = command.password.orEmpty()
        if (password.length !in MIN_PASSWORD..MAX_PASSWORD) {
            throw invalid("비밀번호는 ${MIN_PASSWORD}자 이상 ${MAX_PASSWORD}자 이하로 적어 주세요.")
        }
        if (!password.any { it.isLetter() } || !password.any { it.isDigit() }) throw invalid("비밀번호에는 글자와 숫자를 함께 넣어 주세요.")
        val name = text(command.name, "이름", 100)
        val employeeNo = text(command.employeeNo, "사원번호", 30)
        val phone = text(command.phone, "연락처", 20)
        if (!PHONE.matches(phone)) throw invalid("연락처는 숫자와 - 만 쓸 수 있습니다.")
        val position = text(command.position, "직급", 50)
        val teamId = command.teamId ?: throw invalid("팀을 골라 주세요.")
        val team = teams.findById(teamId).orElse(null) ?: throw invalid("없는 팀입니다.")
        if (users.existsByEmail(email)) throw BusinessException(ErrorCode.CONFLICT, "이미 가입한 이메일입니다.")
        if (users.existsByEmployeeNo(employeeNo)) throw BusinessException(ErrorCode.CONFLICT, "이미 가입한 사원번호입니다.")
        val user = User(email, name, passwordEncoder.encode(password) ?: "", team).apply {
            this.employeeNo = employeeNo
            this.phone = phone
            this.position = position
            status = UserStatus.PENDING
        }
        val saved = try {
            users.saveAndFlush(user)
        } catch (exception: DataIntegrityViolationException) {
            throw BusinessException(ErrorCode.CONFLICT, "이미 가입한 이메일이나 사원번호입니다.")
        }
        log.info("회원 가입 신청을 받았습니다. 사용자={} 팀={}", saved.id, team.name)
        alerts.send(
            ServiceAlert(
                key = "auth.signup:${saved.requireId()}",
                level = AlertLevel.INFO,
                title = "회원 가입 신청이 들어왔습니다",
                lines = listOf(
                    "계정 번호: ${saved.requireId()}",
                    "이메일: ${ServiceAlerts.maskEmail(email)}",
                    "팀: ${team.name}",
                    "백오피스 회원 관리 메뉴에서 승인하거나 탈퇴 처리하세요.",
                ),
            ),
        )
        return SignupView(saved.requireId(), saved.email, saved.name, saved.status.name)
    }

    @Transactional
    fun change(admin: LoginUser, userId: Long, action: MemberAction): UserView {
        val user = users.findById(userId).orElse(null) ?: throw BusinessException(ErrorCode.NOT_FOUND, "사용자를 찾을 수 없습니다.")
        if (admin.effectiveUserId == userId.toString() && action != MemberAction.APPROVE) {
            throw BusinessException(ErrorCode.INVALID_STATE, "자기 계정은 회원 관리에서 정지하거나 탈퇴 처리할 수 없습니다.")
        }
        val now = LocalDateTime.now()
        when (action) {
            MemberAction.APPROVE -> user.approve(now)
            MemberAction.SUSPEND -> user.suspend()
            MemberAction.REACTIVATE -> user.reactivate()
            MemberAction.WITHDRAW -> user.withdraw(now)
        }
        if (action == MemberAction.SUSPEND || action == MemberAction.WITHDRAW) signOutEverywhere(user, now)
        log.info("회원 상태를 바꿨습니다. 사용자={} 작업={} 관리자={}", userId, action, admin.effectiveUserId)
        return UserView.from(user)
    }

    @Transactional
    fun withdrawSelf(loginUser: LoginUser, password: String?) {
        val user = loginUser.userId.toLongOrNull()?.let { users.findById(it).orElse(null) }
            ?: throw BusinessException(ErrorCode.NOT_FOUND, "사용자를 찾을 수 없습니다.")
        if (password.isNullOrEmpty() || !passwordEncoder.matches(password, user.passwordHash)) {
            throw BusinessException(ErrorCode.BAD_CREDENTIALS, "비밀번호가 맞지 않습니다.")
        }
        val now = LocalDateTime.now()
        user.withdraw(now)
        signOutEverywhere(user, now)
        loginUser.tokenId?.let { revocation.revoke(it, properties.accessTokenTtl) }
        log.info("회원이 스스로 탈퇴했습니다. 사용자={}", user.id)
    }

    private fun signOutEverywhere(user: User, now: LocalDateTime) {
        refreshTokens.revokeAllByUserId(user.requireId(), now)
        revocation.bumpPermissionVersion(user.requireId().toString())
    }

    private fun text(value: String?, label: String, max: Int): String {
        val trimmed = value?.trim().orEmpty()
        if (trimmed.isEmpty()) throw invalid("$label 을 적어 주세요.")
        if (trimmed.length > max) throw invalid("$label 은 ${max}자를 넘을 수 없습니다.")
        return trimmed
    }

    private fun invalid(message: String) = BusinessException(ErrorCode.VALIDATION_FAILED, message)

    companion object {
        private val EMAIL = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")
        private val PHONE = Regex("^[0-9-]{8,20}$")
        private const val MIN_PASSWORD = 8
        private const val MAX_PASSWORD = 72
    }
}
