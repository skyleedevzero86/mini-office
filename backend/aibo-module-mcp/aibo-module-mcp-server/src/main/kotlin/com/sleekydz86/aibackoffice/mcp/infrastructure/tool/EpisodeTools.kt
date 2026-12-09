package com.sleekydz86.aibackoffice.mcp.infrastructure.tool

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.mcp.application.ChangeRecord
import com.sleekydz86.aibackoffice.mcp.application.tool.ChangeSnapshot
import com.sleekydz86.aibackoffice.mcp.application.tool.ChangeValues
import com.sleekydz86.aibackoffice.mcp.application.tool.RevertibleTool
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolArguments
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolCall
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolOutput
import com.sleekydz86.aibackoffice.mcp.application.tool.ToolSchemas
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.DownstreamClients
import com.sleekydz86.aibackoffice.mcp.infrastructure.client.EpisodeRequest
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

object EpisodeValues {
    const val MAX_SEASON = 999L
    const val MAX_EPISODES = 50

    fun gap(clients: DownstreamClients, call: ToolCall, titleId: Long, seasonNo: Int): EpisodeGap =
        EpisodeGap(clients.contentMeta().episodeGap(clients.worker(call.user), titleId, seasonNo))

    fun episodeNos(arguments: ToolArguments): List<Int> {
        val raw = arguments.values["episodeNos"]
            ?: throw BusinessException(ErrorCode.VALIDATION_FAILED, "넣을 회차 번호 episodeNos 가 필요합니다.")
        val parts: List<Any?> = when (raw) {
            is List<*> -> raw
            is String -> raw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            is Number -> listOf(raw)
            else -> throw BusinessException(ErrorCode.VALIDATION_FAILED, "회차 번호 episodeNos 는 숫자 목록이어야 합니다.")
        }
        val numbers = parts.map { part ->
            when (part) {
                is Number -> part.toInt()
                else -> part?.toString()?.trim()?.toIntOrNull()
                    ?: throw BusinessException(ErrorCode.VALIDATION_FAILED, "회차 번호로 읽을 수 없는 값이 있습니다: $part")
            }
        }.distinct().sorted()
        if (numbers.isEmpty()) throw BusinessException(ErrorCode.VALIDATION_FAILED, "넣을 회차 번호를 하나 이상 적어 주세요.")
        if (numbers.size > MAX_EPISODES) throw BusinessException(ErrorCode.VALIDATION_FAILED, "한 번에 ${MAX_EPISODES}개 회차까지만 넣을 수 있습니다.")
        if (numbers.any { it < 1 }) throw BusinessException(ErrorCode.VALIDATION_FAILED, "회차 번호는 1부터입니다.")
        return numbers
    }

    fun joined(numbers: Collection<Int>): String = numbers.sorted().joinToString(",")

    fun parse(value: Any?): List<Int> =
        value?.toString().orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }
}

class EpisodeGap(private val source: Map<String, Any?>) {
    val tmdbId: Any? get() = source["tmdbId"]
    val seasonName: String? get() = source["seasonName"]?.toString()
    val seasonAirDate: String? get() = source["seasonAirDate"]?.toString()
    val seasonExists: Boolean get() = source["seasonExists"] == true
    val tmdbEpisodes: Int get() = (source["tmdbEpisodes"] as? Number)?.toInt() ?: 0
    val internalEpisodes: Int get() = (source["internalEpisodes"] as? Number)?.toInt() ?: 0
    val extra: Any? get() = source["extra"]
    val missing: List<Map<String, Any?>> get() = ChangeValues.rows(source, "missing")
    val missingNos: List<Int> get() = missing.mapNotNull { (it["episodeNo"] as? Number)?.toInt() }
}

@Component
class ContentFindMissingEpisodesTool(private val clients: DownstreamClients) : BaseTool(
    "content_find_missing_episodes",
    "빠진 회차 찾기",
    "TMDB_TV 가 연결된 시리즈의 한 시즌을 TMDB 회차와 내부 회차로 견주어, TMDB 에는 있는데 내부에 없는 회차 초안을 돌려준다. " +
        "회차 제목은 TMDB 글이다. 넣으려면 돌려받은 missingNos 중에서 골라 content_add_missing_episodes 로 승인을 요청한다.",
    ToolSchemas.obj(
        "titleId" to ToolSchemas.integer("작품 번호", 1),
        "seasonNo" to ToolSchemas.integer("시즌 번호. 0은 스페셜", 0, EpisodeValues.MAX_SEASON),
        required = listOf("titleId", "seasonNo"),
    ),
) {
    override fun execute(call: ToolCall): ToolOutput {
        val titleId = call.arguments.requireLong("titleId")
        val seasonNo = call.arguments.requireLong("seasonNo").toInt()
        val gap = EpisodeValues.gap(clients, call, titleId, seasonNo)
        val missingNos = gap.missingNos
        return ToolOutput(
            data = mapOf(
                "titleId" to titleId,
                "tmdbId" to gap.tmdbId,
                "seasonNo" to seasonNo,
                "seasonExists" to gap.seasonExists,
                "tmdbEpisodes" to gap.tmdbEpisodes,
                "internalEpisodes" to gap.internalEpisodes,
                "missingNos" to missingNos,
                "extraNos" to gap.extra,
            ),
            untrusted = gap.missing,
            message = "작품 ${titleId}번 시즌 ${seasonNo}에서 TMDB 회차 ${gap.tmdbEpisodes}개 중 ${missingNos.size}개가 내부에 없습니다.",
        )
    }
}

@Component
class ContentAddMissingEpisodesTool(private val clients: DownstreamClients) : BaseTool(
    "content_add_missing_episodes",
    "빠진 회차 넣기",
    "content_find_missing_episodes 로 찾은 빠진 회차를 TMDB 초안 그대로 내부에 넣는다. 승인을 거친 뒤에만 실행된다. " +
        "시즌이 없으면 시즌도 함께 만든다. TMDB 에 없거나 이미 있는 회차 번호는 승인 요청을 만들지 않고 거절한다. " +
        "넣은 뒤에는 revert_change 로 되돌릴 수 있다.",
    ToolSchemas.obj(
        "titleId" to ToolSchemas.integer("작품 번호", 1),
        "seasonNo" to ToolSchemas.integer("시즌 번호. 0은 스페셜", 0, EpisodeValues.MAX_SEASON),
        "episodeNos" to mapOf(
            "type" to "array",
            "description" to "넣을 회차 번호 목록. 빠진 회차 찾기에서 받은 missingNos 중에서 고른다. 한 번에 ${EpisodeValues.MAX_EPISODES}개까지",
            "items" to mapOf("type" to "integer", "minimum" to 1),
            "maxItems" to EpisodeValues.MAX_EPISODES,
        ),
        ToolSchemas.reason(),
        required = listOf("titleId", "seasonNo", "episodeNos"),
    ),
), RevertibleTool {
    private val log = LoggerFactory.getLogger(javaClass)

    override fun precheck(call: ToolCall) {
        val target = target(call)
        val gap = EpisodeValues.gap(clients, call, target.titleId, target.seasonNo)
        val notMissing = target.episodeNos - gap.missingNos.toSet()
        if (notMissing.isNotEmpty()) {
            throw BusinessException(
                ErrorCode.VALIDATION_FAILED,
                "작품 ${target.titleId}번 시즌 ${target.seasonNo}에서 빠진 회차가 아닌 번호가 있습니다: ${EpisodeValues.joined(notMissing)}. 빠진 회차 찾기로 다시 확인하세요.",
            )
        }
    }

    override fun execute(call: ToolCall): ToolOutput {
        val target = target(call)
        val gap = EpisodeValues.gap(clients, call, target.titleId, target.seasonNo)
        val drafts = gap.missing.associateBy { (it["episodeNo"] as Number).toInt() }
        val toAdd = target.episodeNos.filter { it in drafts }
        val skipped = target.episodeNos - toAdd.toSet()
        if (toAdd.isEmpty()) {
            throw BusinessException(ErrorCode.INVALID_STATE, "승인 뒤에 다시 보니 넣을 회차가 없습니다. 이미 다른 작업이 넣었습니다.")
        }
        val api = clients.contentMeta()
        val worker = clients.worker(call.user)
        val added = mutableListOf<Int>()
        try {
            toAdd.forEach { no ->
                val draft = drafts.getValue(no)
                api.episode(
                    worker,
                    EpisodeRequest(
                        operation = "C",
                        titleId = target.titleId,
                        seasonNo = target.seasonNo,
                        episodeNo = no,
                        episodeName = draft["episodeName"]?.toString(),
                        airDate = draft["airDate"]?.toString(),
                        runtimeMin = (draft["runtimeMin"] as? Number)?.toInt(),
                        seasonName = gap.seasonName,
                        seasonAirDate = gap.seasonAirDate,
                        seasonEpisodeCount = gap.tmdbEpisodes.takeIf { it > 0 },
                    ),
                )
                added += no
            }
        } catch (error: RuntimeException) {
            undo(call, target, added, !gap.seasonExists)
            throw error
        }
        return ToolOutput(
            data = mapOf(
                "titleId" to target.titleId,
                "seasonNo" to target.seasonNo,
                "added" to added,
                "skipped" to skipped,
                "seasonCreated" to !gap.seasonExists,
            ),
            message = "작품 ${target.titleId}번 시즌 ${target.seasonNo}에 회차 ${added.size}개를 넣었습니다." +
                if (skipped.isEmpty()) "" else " 이미 있던 ${skipped.size}개는 건너뛰었습니다.",
        )
    }

    override fun snapshot(call: ToolCall): ChangeSnapshot {
        val target = target(call)
        return ChangeSnapshot(TARGET_TYPE, "${target.titleId}:${target.seasonNo}", state(call, target.titleId, target.seasonNo, target.episodeNos))
    }

    override fun verifyUnchanged(call: ToolCall, record: ChangeRecord) {
        val after = record.afterValue
        ChangeValues.requireSame(
            state(call, ChangeValues.long(after, "titleId"), ChangeValues.long(after, "seasonNo").toInt(), EpisodeValues.parse(after["requested"])),
            record,
        )
    }

    override fun revert(call: ToolCall, record: ChangeRecord): ToolOutput {
        val before = record.beforeValue
            ?: throw BusinessException(ErrorCode.INVALID_STATE, "넣기 전 상태가 남아 있지 않아 되돌릴 수 없습니다.")
        val after = record.afterValue
        val titleId = ChangeValues.long(after, "titleId")
        val seasonNo = ChangeValues.long(after, "seasonNo").toInt()
        val added = EpisodeValues.parse(after["existing"]) - EpisodeValues.parse(before["existing"]).toSet()
        if (added.isEmpty()) throw BusinessException(ErrorCode.INVALID_STATE, "이 변경으로 넣은 회차가 없어 되돌릴 것이 없습니다.")
        val dropSeason = before["seasonExists"] != true
        val api = clients.contentMeta()
        val worker = clients.worker(call.user)
        added.sortedDescending().forEach { no ->
            api.episode(worker, EpisodeRequest(operation = "D", titleId = titleId, seasonNo = seasonNo, episodeNo = no, dropEmptySeason = dropSeason))
        }
        return ToolOutput(
            data = mapOf("titleId" to titleId, "seasonNo" to seasonNo, "removed" to added.sorted(), "seasonRemoved" to dropSeason),
            message = "작품 ${titleId}번 시즌 ${seasonNo}에 넣었던 회차 ${added.size}개를 지웠습니다." + if (dropSeason) " 함께 만든 시즌도 지웠습니다." else "",
        )
    }

    private fun undo(call: ToolCall, target: Target, added: List<Int>, dropSeason: Boolean) {
        added.sortedDescending().forEach { no ->
            try {
                clients.contentMeta().episode(
                    clients.worker(call.user),
                    EpisodeRequest(operation = "D", titleId = target.titleId, seasonNo = target.seasonNo, episodeNo = no, dropEmptySeason = dropSeason),
                )
            } catch (error: RuntimeException) {
                log.error("회차 넣기가 중간에 실패해 먼저 넣은 회차를 지우려 했지만 지우지 못했습니다. 작품={} 시즌={} 회차={}", target.titleId, target.seasonNo, no, error)
            }
        }
    }

    private fun state(call: ToolCall, titleId: Long, seasonNo: Int, requested: List<Int>): Map<String, Any?> {
        val season = clients.contentMeta().episodes(clients.worker(call.user), titleId, seasonNo)
        val present = ChangeValues.rows(season, "episodes").mapNotNull { (it["episodeNo"] as? Number)?.toInt() }.toSet()
        return mapOf(
            "titleId" to titleId,
            "seasonNo" to seasonNo,
            "seasonExists" to (season["seasonExists"] == true),
            "requested" to EpisodeValues.joined(requested),
            "existing" to EpisodeValues.joined(requested.filter { it in present }),
        )
    }

    private fun target(call: ToolCall): Target {
        val args = call.arguments
        val seasonNo = args.requireLong("seasonNo")
        if (seasonNo < 0 || seasonNo > EpisodeValues.MAX_SEASON) {
            throw BusinessException(ErrorCode.VALIDATION_FAILED, "시즌 번호는 0부터 ${EpisodeValues.MAX_SEASON}까지입니다.")
        }
        return Target(args.requireLong("titleId"), seasonNo.toInt(), EpisodeValues.episodeNos(args))
    }

    private data class Target(val titleId: Long, val seasonNo: Int, val episodeNos: List<Int>)

    companion object {
        const val TARGET_TYPE = "EPISODES"
    }
}
