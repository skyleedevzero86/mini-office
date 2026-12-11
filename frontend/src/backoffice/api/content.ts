import { http } from '@/backoffice/platform'
import type { BatchJob, BatchOutcome, BatchRunRow, ContentOverview, ContentStatistics, EpisodeGap, IssuedOperatorToken, OperatorToken, OperatorTokenStatus, PageResponse, QualityDetail, SlaFreshnessRow, TitleDetail, TitleListItem, TmdbCandidate, TmdbTitle } from './types'

const C = '/api/content'

export interface TitlePageQuery {
  query?: string
  type?: string
  genre?: string
  status?: string
  page?: number
  size?: number
}

export const contentApi = {
  page: (q: TitlePageQuery) => http.get<PageResponse<TitleListItem>>(`${C}/catalog/titles/page`, { ...q }),
  detail: (titleId: number) => http.get<TitleDetail>(`${C}/catalog/titles/${titleId}`),
  tmdb: (titleId: number) => http.get<TmdbTitle>(`${C}/catalog/titles/${titleId}/tmdb`),
  searchTmdb: (type: 'MOVIE' | 'SERIES', query: string, year?: number) =>
    http.get<TmdbCandidate[]>(`${C}/admin/tmdb/search`, { type, query, year }),
  episodeGap: (titleId: number, seasonNo: number) =>
    http.get<EpisodeGap>(`${C}/admin/tmdb/titles/${titleId}/seasons/${seasonNo}/episode-gap`),
  overview: () => http.get<ContentOverview>(`${C}/admin/dashboard/overview`),
  statistics: () => http.get<ContentStatistics>(`${C}/admin/dashboard/statistics`),
  latestQuality: () => http.get<QualityDetail | null>(`${C}/admin/dashboard/quality/latest`),
  operatorTokens: (q: { status?: OperatorTokenStatus | 'ENDED'; q?: string; page: number; size: number }) =>
    http.get<PageResponse<OperatorToken>>(`${C}/admin/operator-tokens`, { ...q }),
  operatorTokenSummary: () => http.get<Record<OperatorTokenStatus, number>>(`${C}/admin/operator-tokens/summary`),
  issueOperatorToken: (body: { holderName: string; memo?: string; validDays?: number }) =>
    http.post<IssuedOperatorToken>(`${C}/admin/operator-tokens`, body),
  sla: () => http.get<SlaFreshnessRow[]>(`${C}/admin/operation/sla`),
  batchRuns: (job?: BatchJob, limit = 100) => http.get<BatchRunRow[]>(`${C}/admin/operation/batch-runs`, { job, limit }),
  runBatch: (job: BatchJob) => job === 'QUALITY_CHECK'
    ? http.post<{ outcome: BatchOutcome }>(`${C}/admin/operation/quality-checks`).then((r) => r.outcome)
    : http.post<BatchOutcome>(`${C}/admin/operation/${job === 'LEGACY_SYNC' ? 'sync' : 'verify'}`),
  revokeOperatorToken: (tokenId: number) => http.post<null>(`${C}/admin/operator-tokens/${tokenId}/revoke`),
}
