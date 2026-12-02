package com.sleekydz86.aibackoffice.operation.application

import com.sleekydz86.aibackoffice.common.Zones
import com.sleekydz86.aibackoffice.operation.domain.Channel
import com.sleekydz86.aibackoffice.operation.domain.ConflictType
import com.sleekydz86.aibackoffice.operation.domain.ScheduleConflict
import com.sleekydz86.aibackoffice.operation.domain.ScheduleSlot
import com.sleekydz86.aibackoffice.operation.domain.SlotStatus
import io.swagger.v3.oas.annotations.media.Schema
import java.time.LocalDateTime
import java.time.OffsetDateTime

@Schema(description = "편성할 수 있는 채널 한 개입니다.")
data class ChannelView(
    @field:Schema(description = "채널 번호입니다.", example = "1")
    val id: Long,
    @field:Schema(description = "채널 코드입니다. 담당 채널 권한도 이 코드로 확인합니다. 시드 채널은 TVN, OCN, JTBC, MNET 입니다.", example = "TVN")
    val code: String,
    @field:Schema(description = "화면에 보여 줄 채널 이름입니다.", example = "tvN")
    val name: String,
    @field:Schema(
        description = "이 등급 이상 작품은 이 채널에서 밤 10시부터 새벽 6시 사이에만 편성할 수 있다는 기준 등급입니다. " +
            "ALL 은 전체 관람가, 12 는 12세 이상, 15 는 15세 이상, 19 는 19세 이상입니다. 비어 있으면 등급 시간대 제한이 없습니다.",
        example = "19",
        allowableValues = ["ALL", "12", "15", "19"],
    )
    val minRatingAfter22: String?,
) {
    companion object {
        fun from(channel: Channel): ChannelView =
            ChannelView(channel.requireId(), channel.code, channel.name, channel.minRatingAfter22)
    }
}

@Schema(description = "채널에 작품을 언제 내보낼지 정한 편성 한 건입니다.")
data class ScheduleSlotView(
    @field:Schema(description = "편성 번호입니다.", example = "2")
    val id: Long,
    @field:Schema(description = "편성한 채널 코드입니다.", example = "TVN")
    val channelCode: String,
    @field:Schema(description = "편성한 작품 번호입니다.", example = "2")
    val contentId: Long,
    @field:Schema(description = "편성한 회차 번호입니다. 회차 없이 작품 전체를 편성했으면 비어 있습니다.", example = "1")
    val episodeId: Long?,
    @field:Schema(
        description = "작품 관람 등급입니다. ALL 은 전체 관람가, 12 는 12세 이상, 15 는 15세 이상, 19 는 19세 이상입니다. 등급 없이 만들었으면 비어 있습니다.",
        example = "12",
        allowableValues = ["ALL", "12", "15", "19"],
    )
    val contentRating: String?,
    @field:Schema(description = "편성 시작 시각입니다. 서울 시간대로 돌려줍니다.", example = "2026-12-05T21:00:00+09:00")
    val startAt: OffsetDateTime,
    @field:Schema(description = "편성 끝 시각입니다. 서울 시간대로 돌려줍니다.", example = "2026-12-05T23:00:00+09:00")
    val endAt: OffsetDateTime,
    @field:Schema(
        description = "편성 상태입니다. DRAFT 는 초안으로 아직 게시 전이고, PUBLISHED 는 게시된 편성이고, CANCELED 는 취소된 편성입니다. " +
            "초안은 게시하면 PUBLISHED, 게시는 되돌리면 DRAFT, 어느 상태든 취소하면 CANCELED 가 됩니다.",
        example = "DRAFT",
    )
    val status: SlotStatus,
    @field:Schema(description = "마지막으로 게시, 게시 되돌리기, 취소를 허락한 승인 번호입니다. 아직 그런 변경이 없었으면 비어 있습니다.", example = "42")
    val approvalId: Long?,
    @field:Schema(description = "편성을 만든 사용자 번호입니다. 다른 사용자를 대신해 만들었으면 그 사용자 번호입니다. 시드 데이터는 seed 입니다.", example = "2")
    val createdBy: String,
    @field:Schema(description = "편성이 바뀔 때마다 1씩 오르는 값입니다. 동시에 고친 요청을 가려낼 때 씁니다.", example = "0")
    val version: Int,
    @field:Schema(description = "편성을 만든 시각입니다. 서울 시간대로 돌려줍니다.", example = "2026-12-02T15:00:00+09:00")
    val createdAt: OffsetDateTime,
) {
    companion object {
        fun from(slot: ScheduleSlot, channelCode: String): ScheduleSlotView = ScheduleSlotView(
            id = slot.requireId(),
            channelCode = channelCode,
            contentId = slot.contentId,
            episodeId = slot.episodeId,
            contentRating = slot.contentRating,
            startAt = SeoulTime.toOffset(slot.startAt),
            endAt = SeoulTime.toOffset(slot.endAt),
            status = slot.status,
            approvalId = slot.approvalId,
            createdBy = slot.createdBy,
            version = slot.version,
            createdAt = SeoulTime.toOffset(slot.createdAt),
        )
    }
}

@Schema(description = "편성하려는 시간에 걸리는 규칙 한 개입니다.")
data class ConflictView(
    @field:Schema(
        description = "걸린 규칙 종류입니다. TIME_OVERLAP 은 같은 채널의 취소되지 않은 다른 편성과 시간이 겹친다는 뜻입니다. " +
            "CONTENT_HIDDEN 은 숨김 처리된 작품이라 편성할 수 없다는 뜻입니다. " +
            "RATING_TIME_BAND 는 채널 기준 등급 이상 작품이 밤 10시부터 새벽 6시 사이 안에 다 들어가지 않는다는 뜻입니다.",
        example = "TIME_OVERLAP",
    )
    val type: ConflictType,
    @field:Schema(
        description = "화면에 그대로 보여 줄 수 있는 설명입니다.",
        example = "같은 채널의 다른 편성과 시간이 겹칩니다. 겹치는 편성 시간은 2026-12-05T21:00 부터 2026-12-05T23:00 까지입니다.",
    )
    val message: String,
    @field:Schema(description = "시간이 겹치는 상대 편성 번호입니다. TIME_OVERLAP 일 때만 들어가고 나머지 종류는 비어 있습니다.", example = "2")
    val slotId: Long?,
) {
    companion object {
        fun from(conflict: ScheduleConflict): ConflictView = ConflictView(conflict.type, conflict.message, conflict.slotId)
    }
}

@Schema(description = "편성 초안을 만들 때 보내는 본문입니다.")
data class SlotDraftCommand(
    @field:Schema(
        description = "편성할 채널 코드입니다. 앞뒤 공백을 지우고 대문자로 바꿔 찾습니다. 내 담당 채널이어야 합니다. 시드 채널은 TVN, OCN, JTBC, MNET 입니다.",
        example = "TVN",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val channelCode: String? = null,
    @field:Schema(description = "편성할 작품 번호입니다. 1 이상이어야 합니다.", example = "2", requiredMode = Schema.RequiredMode.REQUIRED)
    val contentId: Long? = null,
    @field:Schema(description = "편성할 회차 번호입니다. 작품 전체를 편성하면 비웁니다. 값은 검사하지 않고 그대로 저장합니다.", example = "1")
    val episodeId: Long? = null,
    @field:Schema(
        description = "작품 관람 등급입니다. ALL 은 전체 관람가, 12 는 12세 이상, 15 는 15세 이상, 19 는 19세 이상입니다. " +
            "대소문자를 가리지 않습니다. 비우면 등급 시간대 규칙을 검사하지 않습니다.",
        example = "15",
        allowableValues = ["ALL", "12", "15", "19"],
    )
    val contentRating: String? = null,
    @field:Schema(
        description = "편성 시작 시각입니다. 시간대를 붙여 보내고 서울 시각으로 바꿔 저장합니다. 지금보다 뒤여야 하고, 지금부터 두 시간이 안 남았으면 승인 번호와 서비스 토큰이 필요합니다.",
        example = "2026-12-05T21:00:00+09:00",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val startAt: OffsetDateTime? = null,
    @field:Schema(
        description = "편성 끝 시각입니다. 시작 시각보다 늦어야 하고 시작부터 24시간을 넘을 수 없습니다.",
        example = "2026-12-05T23:00:00+09:00",
        requiredMode = Schema.RequiredMode.REQUIRED,
    )
    val endAt: OffsetDateTime? = null,
)

data class SlotFilter(
    val channelCode: String? = null,
    val from: OffsetDateTime? = null,
    val to: OffsetDateTime? = null,
    val status: SlotStatus? = null,
)

data class ConflictQuery(
    val channelCode: String,
    val contentId: Long,
    val contentRating: String? = null,
    val startAt: OffsetDateTime,
    val endAt: OffsetDateTime,
    val excludeSlotId: Long? = null,
)

data class SlotPage(val items: List<ScheduleSlotView>, val total: Long)

object SeoulTime {
    fun toLocal(value: OffsetDateTime): LocalDateTime = value.atZoneSameInstant(Zones.SEOUL).toLocalDateTime()

    fun toOffset(value: LocalDateTime): OffsetDateTime = value.atZone(Zones.SEOUL).toOffsetDateTime()
}
