import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useParams } from 'react-router'
import { migrationApi } from '@/api/endpoints'
import type { VerifyResult } from '@/api/types'
import { useToast } from '@/components/Toast'
import { Badge, Card, Empty, ErrorState, Kpi, Loading, Pagination } from '@/components/ui'
import { fmtDateTime, fmtDuration, fmtNumber } from '@/lib/format'
import { issueTypeLabel, modeLabel, runStatusLabel, sourceTableLabel } from '@/lib/labels'
import { LIST_SIZE, matchesKeyword } from '@/lib/list'
import { runTone } from './MigrationPage'
import { useSignedIn } from '@/lib/signedIn'

const ISSUE_PAGE = LIST_SIZE

export function MigrationRunPage() {
  const runId = Number(useParams().runId)
  const signedIn = useSignedIn()
  const toast = useToast()
  const queryClient = useQueryClient()
  const [severity, setSeverity] = useState('')
  const [page, setPage] = useState(0)
  const [keyword, setKeyword] = useState('')
  const [maxChunks, setMaxChunks] = useState(20)
  const [verifyResult, setVerifyResult] = useState<VerifyResult | null>(null)

  const run = useQuery({ queryKey: ['migration-run', runId], queryFn: () => migrationApi.run(runId) })
  const summary = useQuery({ queryKey: ['migration-run', runId, 'summary'], queryFn: () => migrationApi.issueSummary(runId) })
  const issues = useQuery({ queryKey: ['migration-run', runId, 'issues', severity], queryFn: () => migrationApi.issues(runId, severity || undefined, 1000) })

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['migration-run', runId] })
    queryClient.invalidateQueries({ queryKey: ['migration-runs'] })
    queryClient.invalidateQueries({ queryKey: ['dashboard'] })
  }
  const precheck = useMutation({
    mutationFn: () => migrationApi.precheck(runId),
    onSuccess: (r) => { toast.ok(`미리 검사: 옮기지 못할 자료 ${r.errorCount}건, 참고할 자료 ${r.infoCount}건`, '옮기지 못할 자료는 옮길 때 빠집니다. 자료는 바꾸지 않았습니다.'); invalidate() },
    onError: (e) => { toast.error(e); invalidate() },
  })
  const backfill = useMutation({
    mutationFn: () => migrationApi.backfill(runId, maxChunks),
    onSuccess: (r) => {
      toast.ok(r.done ? `옮기기 완료: ${r.chunks}번에 나눠 작품 ${r.titles}편을 옮겼습니다` : `${r.chunks}번 나눠 옮김 — 다시 누르면 멈춘 곳부터 이어 갑니다`)
      invalidate()
    },
    onError: (e) => { toast.error(e); invalidate() },
  })
  const sync = useMutation({
    mutationFn: () => migrationApi.sync(runId, run.data?.batchSize ?? 500),
    onSuccess: (r) => { toast.ok(`바뀐 내용 ${r.changes}건을 옮겼습니다. 작품 ${r.titles}, 삭제 ${r.deleted}, 오류 ${r.errors}`); invalidate() },
    onError: (e) => { toast.error(e); invalidate() },
  })
  const verify = useMutation({
    mutationFn: () => migrationApi.verify(runId),
    onSuccess: (r) => { setVerifyResult(r); toast.ok(r.clean ? '맞춰 본 결과 문제 0건 — 새 시스템으로 바꿀 수 있습니다' : `맞춰 보기: 빠짐 ${r.missing} · 다름 ${r.mismatch} · 새 쪽에만 있음 ${r.orphan}`); invalidate() },
    onError: (e) => { toast.error(e); invalidate() },
  })

  if (run.isPending) return <Loading />
  if (run.isError) return <ErrorState error={run.error} onRetry={() => run.refetch()} />
  const r = run.data
  const busy = precheck.isPending || backfill.isPending || sync.isPending || verify.isPending
  const list = (issues.data ?? []).filter((i) => matchesKeyword(keyword, i.sourceKey, i.message, issueTypeLabel[i.issueType]))

  return (
    <>
      <div className="between"><Link to="/migration">← 이관 작업 기록</Link></div>
      <div className="page-head">
        <div>
          <h1>작업 {r.runId}번 · {modeLabel[r.mode]} <Badge tone={runTone[r.status]}>{runStatusLabel[r.status]}</Badge></h1>
          <p>{r.description} · 생성 {fmtDateTime(r.createdAt)} · 시작 {fmtDateTime(r.startedAt)} · 종료 {fmtDateTime(r.finishedAt)} · 걸린 시간 {fmtDuration(r.startedAt, r.finishedAt)}</p>
        </div>
        {signedIn && <div className="btn-row">
          {r.mode === 'BACKFILL' && (
            <>
              <button className="btn" disabled={busy} onClick={() => precheck.mutate()}>미리 검사</button>
              <label className="hstack secondary">묶음
                <input type="number" min={1} max={1000} value={maxChunks} onChange={(e) => setMaxChunks(Number(e.target.value))} style={{ width: 80 }} />개까지
              </label>
              <button className="btn primary" disabled={busy} onClick={() => backfill.mutate()}>{backfill.isPending ? '옮기는 중…' : '옮기기 실행'}</button>
            </>
          )}
          {r.mode === 'SYNC' && <button className="btn primary" disabled={busy} onClick={() => sync.mutate()}>바뀐 내용 옮기기</button>}
          {r.mode === 'VERIFY' && <button className="btn primary" disabled={busy} onClick={() => verify.mutate()}>맞춰 보기 실행</button>}
        </div>}
      </div>

      {r.errorMessage && <ErrorState error={new Error(r.errorMessage)} />}

      <div className="grid grid-4">
        <Kpi label="나눈 횟수 × 한 번 건수" value={`${r.batchCount} × ${r.batchSize}`} foot={`시도 ${r.attemptCount}회, 멈추면 이어서 다시 합니다`} />
        <Kpi label="영화 / 시리즈 / 애니 어디까지 옮겼나" value={`${r.lastMovieSeq} / ${r.lastTvSeq} / ${r.lastCartoonSeq}`} foot="예전 시스템 순번 기준" />
        <Kpi label="옮긴 작품 · 출연 · 회차" value={`${fmtNumber(r.upsertedTitles)} · ${fmtNumber(r.upsertedCredits)} · ${fmtNumber(r.upsertedEpisodes)}`} />
        <Kpi label="옮기지 못함 · 참고할 것" value={`${fmtNumber(r.errorCount)} · ${fmtNumber(r.infoCount)}`} foot="옮기지 못함은 빠지고, 참고는 옮기고 기록만 남김" />
      </div>

      {verifyResult && (
        <Card title="맞춰 본 결과" sub="예전 자료와 새 자료의 건수와 내용이 같은지 비교">
          <table>
            <thead><tr><th scope="col">원본 테이블</th><th scope="col" className="num">원본</th><th scope="col" className="num">신규</th><th scope="col" className="num">누락</th><th scope="col" className="num">불일치</th><th scope="col" className="num">고아</th></tr></thead>
            <tbody>{verifyResult.tables.map((t) => (
              <tr key={t.sourceTable}>
                <td>{sourceTableLabel[t.sourceTable] ?? t.sourceTable}</td><td className="num">{t.sourceCount}</td><td className="num">{t.targetCount}</td>
                <td className="num">{t.missingCount}</td><td className="num">{t.mismatchCount}</td><td className="num">{t.orphanCount}</td>
              </tr>
            ))}</tbody>
          </table>
        </Card>
      )}

      <div className="grid grid-2">
        <Card title="문제 유형별 건수">
          {summary.isPending ? <Loading /> : (summary.data ?? []).length === 0 ? <Empty>확인할 문제가 없습니다</Empty> : (
            <table>
              <thead><tr><th scope="col">예전 자료</th><th scope="col">유형</th><th scope="col">중요도</th><th scope="col" className="num">건수</th></tr></thead>
              <tbody>{summary.data!.map((s) => (
                <tr key={`${s.sourceTable}-${s.issueType}-${s.severity}`}>
                  <td>{sourceTableLabel[s.sourceTable] ?? s.sourceTable}</td>
                  <td>{issueTypeLabel[s.issueType] ?? s.issueType}</td>
                  <td>{s.severity === 'ERROR' ? <Badge tone="bad">옮기지 못함</Badge> : <Badge tone="info">참고</Badge>}</td>
                  <td className="num">{s.cnt}</td>
                </tr>
              ))}</tbody>
            </table>
          )}
        </Card>
        <Card title="확인할 문제 목록" actions={<div className="btn-row">
          <input className="search-box" type="search" placeholder="예전 번호, 내용 검색" aria-label="예전 번호, 내용 검색" value={keyword} onChange={(e) => { setKeyword(e.target.value); setPage(0) }} />
          <select value={severity} onChange={(e) => { setSeverity(e.target.value); setPage(0) }} aria-label="중요도">
            <option value="">전체</option><option value="ERROR">옮기지 못함</option><option value="INFO">참고</option>
          </select>
        </div>}>
          {issues.isPending ? <Loading /> : list.length === 0 ? <Empty>없음</Empty> : (
            <>
              <div className="table-wrap">
                <table>
                  <thead><tr><th scope="col">예전 번호</th><th scope="col">유형</th><th scope="col">내용</th></tr></thead>
                  <tbody>{list.slice(page * ISSUE_PAGE, (page + 1) * ISSUE_PAGE).map((i) => (
                    <tr key={i.issueId}>
                      <td className="mono">{i.sourceTable}:{i.sourceKey}</td>
                      <td>{i.severity === 'ERROR' ? <Badge tone="bad">{issueTypeLabel[i.issueType] ?? i.issueType}</Badge> : <Badge tone="info">{issueTypeLabel[i.issueType] ?? i.issueType}</Badge>}</td>
                      <td className="wrap secondary">{i.message}</td>
                    </tr>
                  ))}</tbody>
                </table>
              </div>
              <Pagination page={page} totalPages={Math.ceil(list.length / ISSUE_PAGE)} total={list.length} size={ISSUE_PAGE} onPage={setPage} />
            </>
          )}
        </Card>
      </div>
    </>
  )
}
