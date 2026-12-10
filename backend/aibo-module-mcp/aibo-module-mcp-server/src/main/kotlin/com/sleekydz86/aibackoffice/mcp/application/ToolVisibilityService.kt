package com.sleekydz86.aibackoffice.mcp.application

import com.sleekydz86.aibackoffice.framework.security.core.LoginUser
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolDefinition
import com.sleekydz86.aibackoffice.mcp.domain.AccessDecision
import com.sleekydz86.aibackoffice.mcp.domain.ToolAccess
import io.swagger.v3.oas.annotations.media.Schema
import org.springframework.stereotype.Service

@Schema(description = "로그인한 사용자에게 보이는 툴 하나입니다.")
data class VisibleTool(
    @field:Schema(description = "툴 이름입니다. 에이전트가 툴을 부를 때 쓰는 이름입니다.", example = "content_search_titles")
    val name: String,
    @field:Schema(description = "화면에 보일 툴 제목입니다.", example = "작품 검색")
    val title: String,
    @field:Schema(description = "툴이 하는 일 설명입니다.", example = "content-meta 신규 메타에서 작품을 제목으로 찾는다. 읽기 원천이 NEW 일 때만 열린다.")
    val description: String,
    @field:Schema(
        description = "툴이 속한 업무 영역입니다. content 작품 메타, schedule 편성, issue 이슈와 노출, governance 승인과 감사입니다.",
        allowableValues = ["content", "schedule", "issue", "governance"],
        example = "content",
    )
    val domain: String,
    @field:Schema(
        description = "툴 위험도입니다. READ 읽기만 함, WRITE_LOW 바로 실행되는 쓰기, WRITE_HIGH 승인을 거쳐야 실행되는 쓰기입니다.",
        allowableValues = ["READ", "WRITE_LOW", "WRITE_HIGH"],
        example = "READ",
    )
    val riskLevel: String,
    @field:Schema(
        description = "이 툴을 쓰는 데 필요한 권한 코드입니다. approval:read:self 는 실제 권한이 아니라 누구나 자기 요청을 볼 수 있다는 뜻입니다.",
        allowableValues = [
            "content:read", "content:write", "schedule:read", "schedule:draft", "schedule:publish",
            "issue:read", "issue:write", "exposure:write", "approval:decide", "audit:read", "policy:write", "approval:read:self",
        ],
        example = "content:read",
    )
    val requiredPermission: String,
    @field:Schema(description = "승인을 거쳐야 실행되는지입니다. 위험도가 WRITE_HIGH 이면 true 입니다.", example = "false")
    val needsApproval: Boolean,
    @field:Schema(
        description = "툴 인자 모양을 적은 JSON Schema 객체입니다.",
        example = "{\"type\": \"object\", \"properties\": {\"query\": {\"type\": \"string\", \"description\": \"찾을 제목\", \"maxLength\": 200}}}",
    )
    val inputSchema: Map<String, Any?>,
) {
    fun definition(): ToolDefinition = ToolDefinition(name, title, description, inputSchema)
}

@Service
class ToolVisibilityService(
    private val catalog: ToolCatalog,
    private val policies: ToolPolicySource,
) {

    fun visible(user: LoginUser): List<VisibleTool> {
        if (user.service) return emptyList()
        val policyByName = policies.all().associateBy { it.toolName }
        return catalog.all().mapNotNull { handler ->
            val definition = handler.definition
            val policy = policyByName[definition.name]
            val decision = ToolAccess.decide(user, definition.name, true, policy)
            if (decision != AccessDecision.Allowed || policy == null) return@mapNotNull null
            VisibleTool(
                name = definition.name,
                title = definition.title,
                description = definition.description,
                domain = policy.domain,
                riskLevel = policy.riskLevel.name,
                requiredPermission = policy.requiredPermission,
                needsApproval = policy.needsApproval,
                inputSchema = definition.inputSchema,
            )
        }
    }
}
