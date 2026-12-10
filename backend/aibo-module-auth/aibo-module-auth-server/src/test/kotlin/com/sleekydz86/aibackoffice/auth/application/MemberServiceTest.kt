package com.sleekydz86.aibackoffice.auth.application

import com.sleekydz86.aibackoffice.auth.domain.Team
import com.sleekydz86.aibackoffice.auth.domain.User
import com.sleekydz86.aibackoffice.auth.domain.UserStatus
import com.sleekydz86.aibackoffice.auth.infrastructure.config.AuthProperties
import com.sleekydz86.aibackoffice.auth.infrastructure.persistence.RefreshTokenRepository
import com.sleekydz86.aibackoffice.auth.infrastructure.persistence.TeamRepository
import com.sleekydz86.aibackoffice.auth.infrastructure.persistence.UserRepository
import com.sleekydz86.aibackoffice.common.ActorType
import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.framework.redis.core.RedisTokenRevocationChecker
import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.framework.security.core.TokenType
import java.util.Optional
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder

class MemberServiceTest {

    private val users = mock<UserRepository>()
    private val teams = mock<TeamRepository>()
    private val refreshTokens = mock<RefreshTokenRepository>()
    private val revocation = mock<RedisTokenRevocationChecker>()
    private val encoder = BCryptPasswordEncoder(4)
    private val service = MemberService(users, teams, refreshTokens, encoder, revocation, AuthProperties())
    private val team = Team("편성팀").apply { id = 2 }

    private fun command(
        email: String = "new@demo.local",
        password: String = "pass1234",
        employeeNo: String = "E1001",
        phone: String = "010-1234-5678",
    ) = SignupCommand(email, password, "새 직원", employeeNo, phone, "사원", 2)

    private fun admin(id: String = "1") =
        LoginUser(id, "관리자", null, emptySet(), setOf("policy:write"), emptySet(), 0, "t1", TokenType.USER, null, ActorType.HUMAN, "token")

    private fun member(id: Long, status: UserStatus, password: String = "pass1234") =
        User("m$id@demo.local", "회원 $id", encoder.encode(password) ?: "", team).apply {
            this.id = id
            this.status = status
        }

    @Test
    @DisplayName("가입하면 승인 대기 상태로 저장되고 비밀번호는 바꾼 값만 남는다")
    fun signupIsPending() {
        // given
        whenever(teams.findById(2)).thenReturn(Optional.of(team))
        whenever(users.saveAndFlush(any<User>())).thenAnswer { (it.getArgument(0) as User).apply { id = 50 } }

        // when
        val view = service.signup(command(email = " New@Demo.Local "))

        // then
        assertEquals(UserStatus.PENDING.name, view.status)
        assertEquals("new@demo.local", view.email)
        val saved = argumentCaptor<User>()
        verify(users).saveAndFlush(saved.capture())
        assertEquals("E1001", saved.firstValue.employeeNo)
        assertEquals("010-1234-5678", saved.firstValue.phone)
        assertEquals("사원", saved.firstValue.position)
        assertEquals(true, encoder.matches("pass1234", saved.firstValue.passwordHash))
    }

    @Test
    @DisplayName("이미 쓰는 이메일이나 사원번호로는 가입할 수 없다")
    fun signupRejectsDuplicates() {
        // given
        whenever(teams.findById(2)).thenReturn(Optional.of(team))
        whenever(users.existsByEmail("new@demo.local")).thenReturn(true)
        whenever(users.existsByEmployeeNo("E2002")).thenReturn(true)

        // when
        val email = assertThrows<BusinessException> { service.signup(command()) }
        val employee = assertThrows<BusinessException> { service.signup(command(email = "other@demo.local", employeeNo = "E2002")) }

        // then
        assertEquals(ErrorCode.CONFLICT, email.code)
        assertEquals(ErrorCode.CONFLICT, employee.code)
        verify(users, never()).saveAndFlush(any<User>())
    }

    @Test
    @DisplayName("가입 값이 형식에 맞지 않으면 400 으로 알려 준다")
    fun signupValidates() {
        // when
        val badEmail = assertThrows<BusinessException> { service.signup(command(email = "not-email")) }
        val shortPassword = assertThrows<BusinessException> { service.signup(command(password = "a1")) }
        val letterOnly = assertThrows<BusinessException> { service.signup(command(password = "abcdefgh")) }
        val badPhone = assertThrows<BusinessException> { service.signup(command(phone = "전화번호")) }

        // then
        listOf(badEmail, shortPassword, letterOnly, badPhone).forEach { assertEquals(ErrorCode.VALIDATION_FAILED, it.code) }
    }

    @Test
    @DisplayName("관리자가 승인하면 사용 중이 되고 승인 일시가 남는다")
    fun approve() {
        // given
        val user = member(7, UserStatus.PENDING)
        whenever(users.findById(7)).thenReturn(Optional.of(user))

        // when
        val view = service.change(admin(), 7, MemberAction.APPROVE)

        // then
        assertEquals(UserStatus.ACTIVE.name, view.status)
        assertNotNull(user.approvedAt)
        verify(revocation, never()).bumpPermissionVersion(any())
    }

    @Test
    @DisplayName("정지하면 연장 토큰을 모두 폐기하고 권한 버전을 올려 바로 로그아웃시킨다")
    fun suspendSignsOut() {
        // given
        val user = member(7, UserStatus.ACTIVE)
        whenever(users.findById(7)).thenReturn(Optional.of(user))

        // when
        service.change(admin(), 7, MemberAction.SUSPEND)

        // then
        assertEquals(UserStatus.SUSPENDED, user.status)
        verify(refreshTokens).revokeAllByUserId(eq(7), any())
        verify(revocation).bumpPermissionVersion("7")
    }

    @Test
    @DisplayName("탈퇴 처리하면 역할과 담당 채널을 지우고 바로 로그아웃시킨다")
    fun withdrawClearsAuthority() {
        // given
        val user = member(7, UserStatus.SUSPENDED).apply { replaceChannels(listOf("TVN")) }
        whenever(users.findById(7)).thenReturn(Optional.of(user))

        // when
        service.change(admin(), 7, MemberAction.WITHDRAW)

        // then
        assertEquals(UserStatus.WITHDRAWN, user.status)
        assertEquals(emptySet<String>(), user.channelCodes())
        assertNotNull(user.withdrawnAt)
        verify(revocation).bumpPermissionVersion("7")
    }

    @Test
    @DisplayName("상태에 맞지 않는 작업은 409 로 거절하고 자기 계정은 정지할 수 없다")
    fun invalidTransitions() {
        // given
        whenever(users.findById(7)).thenReturn(Optional.of(member(7, UserStatus.ACTIVE)))
        whenever(users.findById(1)).thenReturn(Optional.of(member(1, UserStatus.ACTIVE)))

        // when
        val approveActive = assertThrows<BusinessException> { service.change(admin(), 7, MemberAction.APPROVE) }
        val reactivateActive = assertThrows<BusinessException> { service.change(admin(), 7, MemberAction.REACTIVATE) }
        val self = assertThrows<BusinessException> { service.change(admin("1"), 1, MemberAction.SUSPEND) }

        // then
        listOf(approveActive, reactivateActive, self).forEach { assertEquals(ErrorCode.INVALID_STATE, it.code) }
    }

    @Test
    @DisplayName("본인 탈퇴는 비밀번호가 맞아야 하고 지금 토큰까지 폐기한다")
    fun withdrawSelf() {
        // given
        val user = member(7, UserStatus.ACTIVE)
        whenever(users.findById(7)).thenReturn(Optional.of(user))
        val me = admin("7")

        // when
        val wrong = assertThrows<BusinessException> { service.withdrawSelf(me, "wrong999") }
        service.withdrawSelf(me, "pass1234")

        // then
        assertEquals(ErrorCode.BAD_CREDENTIALS, wrong.code)
        assertEquals(UserStatus.WITHDRAWN, user.status)
        verify(revocation).revoke(eq("t1"), any())
        verify(refreshTokens).revokeAllByUserId(eq(7), any())
    }
}
