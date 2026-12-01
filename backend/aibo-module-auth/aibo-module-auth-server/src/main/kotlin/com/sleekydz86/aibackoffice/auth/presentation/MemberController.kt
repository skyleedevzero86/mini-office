package com.sleekydz86.aibackoffice.auth.presentation

import com.sleekydz86.aibackoffice.auth.application.DirectoryEntry
import com.sleekydz86.aibackoffice.auth.application.MemberAction
import com.sleekydz86.aibackoffice.auth.application.MemberService
import com.sleekydz86.aibackoffice.auth.application.SignupCommand
import com.sleekydz86.aibackoffice.auth.application.SignupView
import com.sleekydz86.aibackoffice.auth.application.TeamView
import com.sleekydz86.aibackoffice.auth.application.UserView
import com.sleekydz86.aibackoffice.framework.security.core.SecurityFrameworkUtils
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.access.prepost.PreAuthorize
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.ResponseStatus
import org.springframework.web.bind.annotation.RestController

data class WithdrawRequest(val password: String?)

@RestController
@RequestMapping("/api/auth")
class MemberController(private val memberService: MemberService) {

    @PostMapping("/signup")
    @ResponseStatus(HttpStatus.CREATED)
    fun signup(@RequestBody command: SignupCommand): SignupView = memberService.signup(command)

    @GetMapping("/teams")
    fun teams(): List<TeamView> = memberService.teams()

    @GetMapping("/directory")
    fun directory(): List<DirectoryEntry> = memberService.directory()

    @PostMapping("/me/withdraw")
    fun withdrawSelf(@RequestBody request: WithdrawRequest): ResponseEntity<Void> {
        memberService.withdrawSelf(SecurityFrameworkUtils.loginUser(), request.password)
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/users/{userId}/approve")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun approve(@PathVariable userId: Long): UserView = change(userId, MemberAction.APPROVE)

    @PostMapping("/users/{userId}/suspend")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun suspend(@PathVariable userId: Long): UserView = change(userId, MemberAction.SUSPEND)

    @PostMapping("/users/{userId}/reactivate")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun reactivate(@PathVariable userId: Long): UserView = change(userId, MemberAction.REACTIVATE)

    @PostMapping("/users/{userId}/withdraw")
    @PreAuthorize("@ss.hasPermission('policy:write')")
    fun withdraw(@PathVariable userId: Long): UserView = change(userId, MemberAction.WITHDRAW)

    private fun change(userId: Long, action: MemberAction): UserView =
        memberService.change(SecurityFrameworkUtils.loginUser(), userId, action)
}
