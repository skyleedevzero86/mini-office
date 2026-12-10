package com.sleekydz86.aibackoffice.mcp.infrastructure.tool

import com.sleekydz86.aibackoffice.mcp.application.tool.ChangeValues
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolCall
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolOutput
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolSchemas
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.DownstreamClients
import org.springframework.stereotype.Component

@Component
class ContentCompareTmdbTool(private val clients: DownstreamClients) : BaseTool(
    "content_compare_tmdb",
    "TMDB 값과 내부 값 견주기",
    "TMDB 가 연결된 작품의 포스터, IMDb 번호, 영어 제목과 줄거리를 지금 값과 TMDB 값으로 견준다. 데이터를 바꾸지 않는다. " +
        "action 이 CHANGE 인 항목만 content_apply_tmdb 로 바뀌고 KEEP 은 운영자 값이라 바뀌지 않는다.",
    ToolSchemas.obj("titleId" to ToolSchemas.integer("작품 번호", 1), required = listOf("titleId")),
) {
    override fun execute(call: ToolCall): ToolOutput {
        val titleId = call.arguments.requireLong("titleId")
        val preview = clients.contentMeta().tmdbApplyPreview(clients.worker(call.user), titleId)
        val changes = ChangeValues.rows(preview, "items").count { it["action"] == "CHANGE" }
        return ToolOutput(data = preview, message = "작품 ${titleId}번을 TMDB 와 견주었습니다. 반영하면 바뀌는 항목은 ${changes}개입니다.")
    }
}

@Component
class ContentGetCoStarsTool(private val clients: DownstreamClients) : BaseTool(
    "content_get_co_stars",
    "함께 출연한 배우",
    "저장해 둔 우리 작품 출연진에서 한 배우와 함께 나온 배우를 함께 나온 작품이 많은 순서로 읽는다. 배우는 TMDB 인물 번호로 고른다.",
    ToolSchemas.obj(
        "tmdbPersonId" to ToolSchemas.integer("TMDB 인물 번호", 1),
        "limit" to ToolSchemas.integer("가져올 배우 수. 기본 20", 1, MAX_LIMIT.toLong()),
        required = listOf("tmdbPersonId"),
    ),
) {
    override fun execute(call: ToolCall): ToolOutput {
        val personId = call.arguments.requireLong("tmdbPersonId")
        val limit = (call.arguments.long("limit") ?: DEFAULT_LIMIT.toLong()).toInt().coerceIn(1, MAX_LIMIT)
        val rows = clients.contentMeta().coStars(personId, limit)
        return ToolOutput(data = rows, message = "TMDB 인물 ${personId}번과 함께 출연한 배우 ${rows.size}명을 읽었습니다.")
    }

    companion object {
        private const val DEFAULT_LIMIT = 20
        private const val MAX_LIMIT = 50
    }
}

@Component
class ContentGetPersonCreditsTool(private val clients: DownstreamClients) : BaseTool(
    "content_get_person_credits",
    "배우 출연작",
    "TMDB 에서 한 사람의 출연작과 제작 참여작을 최근 작품부터 읽는다. 우리 작품과 이어진 작품은 internalTitleId 가 있다. 데이터를 바꾸지 않는다.",
    ToolSchemas.obj("tmdbPersonId" to ToolSchemas.integer("TMDB 인물 번호", 1), required = listOf("tmdbPersonId")),
) {
    override fun execute(call: ToolCall): ToolOutput {
        val personId = call.arguments.requireLong("tmdbPersonId")
        val person = clients.contentMeta().tmdbPerson(personId)
        val cast = ChangeValues.rows(person, "castWorks").take(MAX_WORKS)
        val crew = ChangeValues.rows(person, "crewWorks").take(MAX_WORKS)
        return ToolOutput(
            data = mapOf(
                "tmdbPersonId" to personId,
                "name" to person["name"],
                "knownFor" to person["knownFor"],
                "imdbId" to person["imdbId"],
                "castWorks" to cast,
                "crewWorks" to crew,
            ),
            message = "${person["name"] ?: personId} 의 출연작 ${cast.size}편과 제작 참여작 ${crew.size}편을 읽었습니다.",
        )
    }

    companion object {
        private const val MAX_WORKS = 40
    }
}

@Component
class ContentFindDuplicateTitlesTool(private val clients: DownstreamClients) : BaseTool(
    "content_find_duplicate_titles",
    "작품 중복 찾기",
    "같은 종류이고 띄어쓰기와 대소문자를 빼고 원래 제목이나 한국어 제목이 같으며 공개 연도 차이가 1년 이하인 두 작품을 한 쌍씩 찾는다. " +
        "두 작품에 연결된 TMDB 번호도 함께 준다. 합치거나 지우지 않는다.",
    ToolSchemas.obj("limit" to ToolSchemas.integer("가져올 쌍 수. 기본 20", 1, MAX_LIMIT.toLong())),
) {
    override fun execute(call: ToolCall): ToolOutput {
        val limit = (call.arguments.long("limit") ?: DEFAULT_LIMIT.toLong()).toInt().coerceIn(1, MAX_LIMIT)
        val rows = clients.contentMeta().duplicateTitles(clients.worker(call.user), limit)
        return ToolOutput(data = rows, message = "중복일 수 있는 작품 ${rows.size}쌍을 찾았습니다.")
    }

    companion object {
        private const val DEFAULT_LIMIT = 20
        private const val MAX_LIMIT = 100
    }
}
