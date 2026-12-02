package com.sleekydz86.aibackoffice.agent.application

import com.sleekydz86.aibackoffice.common.BusinessException
import com.sleekydz86.aibackoffice.common.ErrorCode
import com.sleekydz86.aibackoffice.common.Zones
import io.swagger.v3.oas.annotations.media.Schema
import java.time.Clock
import java.time.LocalTime

@Schema(description = "AI 상담을 지금 쓸 수 있는지 알려 주는 상태입니다. 채팅 화면은 이 값으로 안내를 띄우고 입력창을 잠급니다.")
data class AgentAvailabilityView(
    @field:Schema(description = "지금 AI 상담을 쓸 수 있으면 true 입니다.", example = "false")
    val open: Boolean,
    @field:Schema(description = "닫혀 있을 때 사용자에게 보여 줄 안내 문장입니다. 열려 있으면 비어 있습니다.", example = "AI 상담 운영 시간이 아닙니다. 운영 시간 09:00~18:00 에 다시 이용해 주세요.")
    val message: String?,
    @field:Schema(description = "운영 시간입니다. 서울 시각 기준 시작과 끝이고 비어 있으면 시간 제한이 없습니다.", example = "09:00-18:00")
    val serviceHours: String?,
    @field:Schema(description = "지금 쓰는 AI 모델 이름입니다.", example = "claude-haiku-5-5")
    val model: String,
)

class AgentAvailability(
    private val switchedOn: Boolean,
    serviceHours: String,
    private val model: String,
    private val clock: Clock = Clock.system(Zones.SEOUL),
) {
    private val hours: Pair<LocalTime, LocalTime>? = parse(serviceHours)
    private val label: String? = hours?.let { "${it.first}-${it.second}" }

    fun status(): AgentAvailabilityView {
        val message = closedMessage()
        return AgentAvailabilityView(message == null, message, label, model)
    }

    fun requireOpen() {
        closedMessage()?.let { throw BusinessException(ErrorCode.SERVICE_CLOSED, it) }
    }

    private fun closedMessage(): String? {
        if (!switchedOn) return "지금은 AI 상담을 쉬고 있습니다. 운영 시간에 다시 이용해 주세요."
        val (start, end) = hours ?: return null
        val now = LocalTime.now(clock)
        val inside = if (start <= end) !now.isBefore(start) && now.isBefore(end) else !now.isBefore(start) || now.isBefore(end)
        return if (inside) null else "AI 상담 운영 시간이 아닙니다. 운영 시간 ${start}~${end} 에 다시 이용해 주세요."
    }

    companion object {
        private val RANGE = Regex("""^\s*(\d{1,2}:\d{2})\s*-\s*(\d{1,2}:\d{2})\s*$""")

        fun parse(text: String): Pair<LocalTime, LocalTime>? {
            if (text.isBlank()) return null
            val match = RANGE.matchEntire(text)
                ?: throw IllegalStateException("AI 운영 시간 형식은 09:00-18:00 처럼 적어야 합니다: $text")
            val (start, end) = match.destructured
            return LocalTime.parse(start.padStart(5, '0')) to LocalTime.parse(end.padStart(5, '0'))
        }
    }
}
