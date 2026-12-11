
export const severityLabel: Record<string, string> = { LOW: '낮음', MEDIUM: '보통', HIGH: '높음', CRITICAL: '긴급' }
export const severityColor: Record<string, string> = { LOW: 'default', MEDIUM: 'blue', HIGH: 'orange', CRITICAL: 'red' }

export const issueTypeLabel: Record<string, string> = { PLAYBACK_ERROR: '재생 오류', META_ERROR: '메타 오류', RIGHTS: '권리 문제', CONSISTENCY: '상태 어긋남' }
export const issueStatusLabel: Record<string, string> = { OPEN: '열림', ASSIGNED: '배정됨', RESOLVED: '해결' }
export const issueStatusColor: Record<string, string> = { OPEN: 'red', ASSIGNED: 'blue', RESOLVED: 'green' }

export const slotStatusLabel: Record<string, string> = { DRAFT: '초안', PUBLISHED: '게시', CANCELED: '취소' }
export const slotStatusColor: Record<string, string> = { DRAFT: 'gold', PUBLISHED: 'green', CANCELED: 'default' }

export const conflictLabel: Record<string, string> = {
  TIME_OVERLAP: '시간 겹침',
  CONTENT_HIDDEN: '비노출 콘텐츠',
  RATING_TIME_BAND: '등급-시간대 위반',
}

export const approvalStatusLabel: Record<string, string> = {
  PENDING: '대기',
  APPROVED: '승인됨',
  REJECTED: '반려',
  EXPIRED: '만료',
  EXECUTED: '실행 완료',
  FAILED: '실행 실패',
}
export const approvalStatusColor: Record<string, string> = {
  PENDING: 'gold', APPROVED: 'blue', REJECTED: 'default', EXPIRED: 'default', EXECUTED: 'green', FAILED: 'red',
}

export const riskLabel: Record<string, string> = { READ: '조회', WRITE_LOW: '바로 바꿈', WRITE_HIGH: '승인 뒤 바꿈' }
export const riskColor: Record<string, string> = { READ: 'default', WRITE_LOW: 'blue', WRITE_HIGH: 'red' }

export const actorTypeLabel: Record<string, string> = { HUMAN: '사람', AGENT: 'AI 도우미', SYSTEM: '시스템' }
export const actorTypeColor: Record<string, string> = { HUMAN: 'blue', AGENT: 'purple', SYSTEM: 'default' }

export const auditResultLabel: Record<string, string> = { SUCCESS: '성공', DENIED: '거부', PENDING: '승인 대기', FAILED: '실패' }
export const auditResultColor: Record<string, string> = { SUCCESS: 'green', DENIED: 'red', PENDING: 'gold', FAILED: 'red' }

export const titleTypeLabel: Record<string, string> = { MOVIE: '영화', SERIES: '시리즈' }
export const statsTypeLabel: Record<string, string> = { MOVIE: '영화', SERIES: '시리즈', SERIES_ANIMATION: '애니메이션 시리즈' }
export const titleStatusLabel: Record<string, string> = { RELEASED: '개봉', ENDED: '종영', RETURNING: '방영 중', CANCELED: '중단', IN_PRODUCTION: '제작 중', PLANNED: '제작 예정' }

export const ratingLabel: Record<string, string> = { ALL: '전체 관람가', '12': '12세 이상', '15': '15세 이상', '19': '19세 이상' }
export const ratingCodes = ['ALL', '12', '15', '19'] as const

export const toolLabel: Record<string, string> = {
  content_link_external_id: '다른 사이트와 잇기',
  content_update_localization: '현지화 수정',
  content_draft_localization: '현지화 변경 초안',
  content_apply_tmdb: 'TMDB 반영',
  content_find_missing_episodes: '빠진 회차 찾기',
  content_add_missing_episodes: '빠진 회차 넣기',
  content_compare_tmdb: 'TMDB 값과 내부 값 견주기',
  content_get_co_stars: '함께 출연한 배우',
  content_get_person_credits: '배우 출연작',
  content_find_duplicate_titles: '작품 중복 찾기',
  schedule_create_draft: '편성 초안 작성',
  schedule_create_urgent_draft: '급한 편성 초안 작성',
  schedule_publish_slot: '편성 게시',
  schedule_cancel_slot: '편성 취소',
  exposure_hide_content: '콘텐츠 비노출',
  exposure_restore_content: '비노출 해제',
  issue_create: '이슈 등록',
  issue_assign: '이슈 배정',
  issue_add_comment: '이슈 댓글',
  issue_resolve: '이슈 해결',
  revert_change: '변경 되돌리기',
}

export const argLabel: Record<string, string> = {
  slotId: '편성 칸 번호',
  contentId: '콘텐츠 번호',
  titleId: '작품 번호',
  issueId: '문제 번호',
  channelCode: '채널',
  startAt: '시작',
  endAt: '종료',
  provider: '제공처',
  externalId: '다른 사이트 번호',
  reason: '사유',
  entityType: '대상 유형',
  entityId: '대상 번호',
  langCode: '언어',
  localTitle: '제목',
  overview: '줄거리',
  operation: '작업',
  slotStatus: '편성 상태',
  slotTime: '편성 시간',
  exposed: '노출',
  changeId: '변경 기록 번호',
}

export function label(map: Record<string, string>, code: string | null | undefined): string {
  if (!code) return '-'
  return map[code] ?? code
}

export const userStatusLabel: Record<string, string> = {
  PENDING: '승인 대기', ACTIVE: '사용 중', SUSPENDED: '정지', LOCKED: '잠김', WITHDRAWN: '탈퇴',
}
export const userStatusColor: Record<string, string> = {
  PENDING: 'gold', ACTIVE: 'green', SUSPENDED: 'red', LOCKED: 'orange', WITHDRAWN: 'default',
}

export const notificationKindLabel: Record<string, string> = {
  APPROVAL_REQUEST: '승인 요청',
  APPROVAL_APPROVED: '승인',
  APPROVAL_REJECTED: '반려',
  APPROVAL_EXPIRED: '만료',
  APPROVAL_EXECUTED: '실행 결과',
  APPROVAL_FAILED: '실행 실패',
  ISSUE_ASSIGNED: '이슈 배정',
  ISSUE_RESOLVED: '이슈 해결',
}
export const notificationKindColor: Record<string, string> = {
  APPROVAL_REQUEST: 'gold',
  APPROVAL_APPROVED: 'blue',
  APPROVAL_REJECTED: 'default',
  APPROVAL_EXPIRED: 'default',
  APPROVAL_EXECUTED: 'green',
  APPROVAL_FAILED: 'red',
  ISSUE_ASSIGNED: 'purple',
  ISSUE_RESOLVED: 'green',
}

export const providerLabel: Record<string, string> = { TMDB_MOVIE: 'TMDB 영화', TMDB_TV: 'TMDB 시리즈', TMDB_PERSON: 'TMDB 인물', IMDB: 'IMDb', KOBIS: '영화진흥위원회' }
export const linkMethodLabel: Record<string, string> = { LEGACY: '예전 자료', API: '사이트에서 찾음', MANUAL: '직접 넣음', TMDB: 'TMDB에서 가져옴' }
export const languageLabel: Record<string, string> = { ko: '한국어', en: '영어', ja: '일본어', zh: '중국어', es: '스페인어', fr: '프랑스어', de: '독일어' }
export const genreLabel: Record<string, string> = {
  SF: 'SF', FAMILY: '가족', HORROR: '공포', DOCUMENTARY: '다큐멘터리', DRAMA: '드라마', ROMANCE: '로맨스', REALITY: '리얼리티', ADVENTURE: '모험', MYSTERY: '미스터리', CRIME: '범죄',
  WESTERN: '서부', THRILLER: '스릴러', ANIMATION: '애니메이션', ACTION: '액션', HISTORY: '역사', MUSIC: '음악', WAR: '전쟁', COMEDY: '코미디', KIDS: '키즈', FANTASY: '판타지',
}

export const batchJobLabel: Record<string, string> = {
  LEGACY_SYNC: '바뀐 내용 옮기기',
  LEGACY_VERIFY: '옮긴 자료 맞춰 보기',
  QUALITY_CHECK: '데이터 품질 점검',
}

export const batchStatusLabel: Record<string, string> = {
  RUNNING: '도는 중',
  SUCCESS: '성공',
  FAILED: '실패',
}
