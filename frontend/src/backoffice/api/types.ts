
export interface UserView {
  id: number
  email: string
  name: string
  team: string | null
  status: UserStatus
  roles: string[]
  perms: string[]
  scopes: string[]
  employeeNo: string | null
  phone: string | null
  position: string | null
  createdAt: string | null
  approvedAt: string | null
  withdrawnAt: string | null
}

export type UserStatus = 'PENDING' | 'ACTIVE' | 'SUSPENDED' | 'LOCKED' | 'WITHDRAWN'

export interface TeamView {
  id: number
  name: string
}

export interface DirectoryEntry {
  id: number
  name: string
  team: string | null
  position: string | null
}

export interface SignupCommand {
  email: string
  password: string
  name: string
  employeeNo: string
  phone: string
  position: string
  teamId: number
}

export interface SignupView {
  id: number
  email: string
  name: string
  status: UserStatus
}

export type MessageBox = 'inbox' | 'sent'

export interface MessageView {
  id: number
  senderId: string
  senderName: string
  recipientId: string
  body: string
  read: boolean
  readAt: string | null
  createdAt: string
}

export type NotificationKind =
  | 'APPROVAL_REQUEST'
  | 'APPROVAL_APPROVED'
  | 'APPROVAL_REJECTED'
  | 'APPROVAL_EXPIRED'
  | 'APPROVAL_EXECUTED'
  | 'APPROVAL_FAILED'
  | 'ISSUE_ASSIGNED'
  | 'ISSUE_RESOLVED'

export interface NotificationView {
  id: number
  kind: NotificationKind
  title: string
  resourceType: string | null
  resourceId: string | null
  read: boolean
  createdAt: string
}

export interface UnreadCount {
  messages: number
  notifications: number
  total: number
}

export interface TokenResponse {
  accessToken: string
  refreshToken: string
  expiresIn: number
  user: UserView
}

export interface RoleView {
  code: string
  name: string
  permissions: string[]
}

export type SlotStatus = 'DRAFT' | 'PUBLISHED' | 'CANCELED'
export type IssueType = 'PLAYBACK_ERROR' | 'META_ERROR' | 'RIGHTS'
export type Severity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL'
export type IssueStatus = 'OPEN' | 'ASSIGNED' | 'RESOLVED'

export interface Channel {
  id: number
  code: string
  name: string
  minRatingAfter22: string | null
}

export interface ScheduleSlot {
  id: number
  channelCode: string
  contentId: number
  episodeId: number | null
  contentRating: string | null
  startAt: string
  endAt: string
  status: SlotStatus
  approvalId: number | null
  createdBy: string
  version: number
  createdAt: string
}

export interface Conflict {
  type: 'TIME_OVERLAP' | 'CONTENT_HIDDEN' | 'RATING_TIME_BAND'
  message: string
  slotId: number | null
}

export interface SlotDraftCommand {
  channelCode: string
  contentId: number
  episodeId?: number | null
  contentRating?: string | null
  startAt: string
  endAt: string
}

export interface Issue {
  id: number
  type: IssueType
  severity: Severity
  status: IssueStatus
  contentId: number | null
  channelCode: string | null
  title: string
  description: string
  reporter: string
  assigneeId: number | null
  resolution: string | null
  createdAt: string
  resolvedAt: string | null
}

export interface IssueComment {
  id: number
  author: string
  source: 'HUMAN' | 'AGENT'
  body: string
  createdAt: string
}

export type IssueDetail = Issue & { comments: IssueComment[] }

export interface IssueCreateCommand {
  type: IssueType
  severity: Severity
  contentId?: number | null
  channelCode?: string | null
  title: string
  description: string
}

export interface Attachment {
  id: number
  issueId: number
  fileName: string
  contentType: string
  sizeBytes: number
  uploadedBy: string
  createdAt: string
  downloadUrl: string | null
  downloadExpiresAt: string | null
}

export interface Exposure {
  contentId: number
  exposed: boolean
  reason: string | null
  issueId: number | null
  approvalId: number | null
  updatedBy: string | null
  updatedAt: string | null
}

export interface OperationSummary {
  todaySlots: number
  draftSlots: number
  openIssuesBySeverity: Record<Severity, number>
  hiddenContents: number
}

export type RiskLevel = 'READ' | 'WRITE_LOW' | 'WRITE_HIGH'
export type ApprovalStatus = 'PENDING' | 'APPROVED' | 'REJECTED' | 'EXPIRED' | 'EXECUTED' | 'FAILED'
export type ActorType = 'HUMAN' | 'AGENT' | 'SYSTEM'
export type AuditResult = 'SUCCESS' | 'DENIED' | 'PENDING' | 'FAILED'

export interface ToolPolicy {
  toolName: string
  domain: string
  riskLevel: RiskLevel
  requiredPermission: string
  enabled: boolean
  approvalTtlMinutes: number
  updatedAt: string
}

export interface ToolPolicyCommand {
  riskLevel: RiskLevel
  requiredPermission: string
  enabled: boolean
  approvalTtlMinutes: number
}

export interface Approval {
  id: number
  toolName: string
  arguments: Record<string, unknown>
  riskLevel: string
  requesterId: string
  requesterName: string | null
  requesterType: 'HUMAN' | 'AGENT'
  conversationId: string | null
  reason: string | null
  scopeChannel: string | null
  status: ApprovalStatus
  approverId: string | null
  decisionComment: string | null
  decidedAt: string | null
  expiresAt: string
  result: Record<string, unknown> | null
  traceId: string | null
  createdAt: string
}

export interface ApprovalCreateCommand {
  toolName: string
  arguments: Record<string, unknown>
  reason: string
  conversationId?: string
}

export interface AuditLog {
  id: number
  traceId: string | null
  actorType: ActorType
  actorId: string
  onBehalfOf: string | null
  service: string
  action: string
  resourceType: string | null
  resourceId: string | null
  beforeValue: unknown
  afterValue: unknown
  result: AuditResult
  reason: string | null
  approvalId: number | null
  createdAt: string
}

export interface AuditFilter {
  actorType?: ActorType
  actorId?: string
  action?: string
  resourceType?: string
  resourceId?: string
  result?: AuditResult
  traceId?: string
  from?: string
  to?: string
}

export interface AuditExport {
  fileName: string
  rows: number
  truncated: boolean
  downloadUrl: string
  expiresAt: string
}

export interface AutomationCandidate {
  action: string
  count: number
  actorCount: number
  lastAt: string
  suggestion: string
}

export interface Conversation {
  id: string
  title: string
  createdAt: string
}

export interface ToolInvocation {
  toolName: string
  arguments: unknown
  status: 'OK' | 'DENIED' | 'PENDING_APPROVAL' | 'ERROR'
  approvalId: number | null
  latencyMs: number
  errorCode: string | null
}

export interface Message {
  id: number
  role: 'USER' | 'ASSISTANT' | 'TOOL'
  content: string
  model: string | null
  inputTokens: number | null
  outputTokens: number | null
  createdAt: string
  toolInvocations: ToolInvocation[]
}

export interface AgentStatus {
  open: boolean
  message: string | null
  serviceHours: string | null
  model: string
}

export interface AgentTool {
  name: string
  description?: string
  [key: string]: unknown
}

export type TitleType = 'MOVIE' | 'SERIES'
export type Provider = 'TMDB_MOVIE' | 'TMDB_TV' | 'TMDB_PERSON' | 'IMDB' | 'KOBIS'

export interface PageResponse<T> {
  items: T[]
  page: number
  size: number
  total: number
  totalPages: number
}

export interface TitleListItem {
  titleId: number
  titleType: TitleType
  displayTitle: string
  originalTitle: string
  releaseDate: string | null
  status: string
  animation: boolean
  voteAverage: number | null
  posterPath: string | null
  seasonCount: number
  providers: Provider[]
  genres: string[]
}

export interface TitleRow {
  titleId: number
  titleType: TitleType
  originalTitle: string
  originalLanguage: string | null
  releaseDate: string | null
  runtimeMin: number | null
  status: string
  animation: boolean
  popularity: number | null
  voteAverage: number | null
  voteCount: number | null
  posterPath: string | null
  metaVersion: number
}

export interface ExternalIdRow {
  provider: Provider
  externalId: string
  matchMethod: string
  verified: boolean
}

export interface LocalizationRow {
  langCode: string
  localTitle: string
  overview: string | null
  source: string
}

export interface TitleDetail {
  title: TitleRow
  externalIds: ExternalIdRow[]
  localizations: LocalizationRow[]
  genres: string[]
  countries: string[]
}

export interface TmdbTitle {
  configured: boolean
  linked: boolean
  provider: 'TMDB_MOVIE' | 'TMDB_TV' | null
  tmdbId: number | null
  title: string | null
  originalTitle: string | null
  overview: string | null
  posterUrl: string | null
  releaseDate: string | null
  tmdbUrl: string | null
  seasons?: number | null
  episodes?: number | null
}

export interface EpisodeDraft {
  episodeNo: number
  episodeName: string | null
  airDate: string | null
  runtimeMin: number | null
}

export interface EpisodeGap {
  titleId: number
  tmdbId: number
  seasonNo: number
  seasonName: string | null
  seasonAirDate: string | null
  seasonExists: boolean
  recordedEpisodes: number | null
  tmdbEpisodes: number
  internalEpisodes: number
  missing: EpisodeDraft[]
  extra: number[]
}

export interface TmdbCandidate {
  provider: 'TMDB_MOVIE' | 'TMDB_TV'
  tmdbId: number
  title: string | null
  originalTitle: string | null
  date: string | null
  posterUrl: string | null
  overview: string | null
  voteAverage: number | null
  linkedTitleId: number | null
}

export interface ContentOverview {
  readSource: string
  counts: {
    totalTitles: number
    titlesWithExternalId: number
    titlesWithKo: number
    pendingChanges: number
    movieCount: number
    seriesCount: number
    animationCount: number
    episodeCount: number
    seasonCount: number
    personCount: number
  }
  latestQuality: { jobRunId: number; failedRules: number; totalRules: number } | null
}

export interface QualityResultRow {
  ruleCode: string
  ruleName: string
  severity: 'HIGH' | 'LOW'
  violationCount: number
  threshold: number
  result: 'PASS' | 'FAIL'
  sampleKeys: string | null
}

export type BatchJob = 'LEGACY_SYNC' | 'LEGACY_VERIFY' | 'QUALITY_CHECK'

export interface BatchOutcome {
  job: BatchJob
  jobRunId: number | null
  skipped: boolean
  success: boolean
  processed: number
  slaBreached: boolean
  message: string | null
}

export interface BatchRunRow {
  jobRunId: number
  jobName: BatchJob
  status: 'RUNNING' | 'SUCCESS' | 'FAILED'
  startedAt: string | null
  finishedAt: string | null
  processedCount: number
  errorMessage: string | null
  slaBreached: boolean
  worker: string
}

export interface SlaFreshnessRow {
  jobName: BatchJob
  maxGapMinutes: number
  lastSuccessAt: string | null
  minutesSinceSuccess: number | null
  failures24h: number
  slaBreaches24h: number
  freshness: 'OK' | 'STALE'
}

export interface QualityDetail {
  jobRunId: number
  rules: QualityResultRow[]
}

export interface LabelCount {
  label: string
  cnt: number
}

export interface ContentStatistics {
  byType: LabelCount[]
  byGenre: LabelCount[]
  byReleaseYear: LabelCount[]
  byStatus: LabelCount[]
  byProvider: LabelCount[]
  byLanguage: LabelCount[]
  issuesByType: LabelCount[]
}

export type OperatorTokenStatus = 'UNUSED' | 'IN_USE' | 'EXPIRED' | 'REVOKED'

export interface OperatorToken {
  tokenId: number
  tokenHint: string
  holderName: string
  memo: string | null
  issuedBy: string
  issuedAt: string
  expiresAt: string
  firstUsedAt: string | null
  lastUsedAt: string | null
  useCount: number
  revokedAt: string | null
  revokedBy: string | null
  status: OperatorTokenStatus
}

export interface IssuedOperatorToken {
  tokenId: number
  token: string
  tokenHint: string
  holderName: string
  expiresAt: string
}

export interface ApprovalDailyPoint {
  date: string
  requested: number
  approved: number
  rejected: number
}

export interface ApprovalStats {
  byStatus: Record<string, number>
  daily: ApprovalDailyPoint[]
}

export type NoticeAudience = 'BACKOFFICE' | 'ALL'

export interface Notice {
  id: number
  title: string
  body: string
  audience: NoticeAudience
  pinned: boolean
  authorName: string
  createdAt: string
  updatedAt: string
}

export interface NoticeCommand {
  title: string
  body: string
  audience: NoticeAudience
}

export interface NoticeAttachment {
  id: number
  noticeId: number
  fileName: string
  contentType: string
  sizeBytes: number
  createdAt: string
  downloadUrl: string | null
  downloadExpiresAt: string | null
}
