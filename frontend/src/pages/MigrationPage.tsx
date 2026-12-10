import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useNavigate } from 'react-router'
import { dashboardApi, migrationApi } from '@/api/endpoints'
import type { MigrationMode, RunStatus } from '@/api/types'
import { useToast } from '@/components/Toast'
import { Badge, Card, Empty, ErrorState, Loading, Notice, Pagination, type Tone } from '@/components/ui'
import { fmtDateTime, fmtDuration, fmtMinutes, fmtNumber } from '@/lib/format'
import { modeLabel, readSourceLabel, runStatusLabel } from '@/lib/labels'
import { LIST_SIZE, matchesKeyword } from '@/lib/list'
import { useSignedIn } from '@/lib/signedIn'

const PAGE = LIST_SIZE

export const runTone: Record<RunStatus, Tone> = {
  CREATED: 'plain', RUNNING: 'info', COMPLETED: 'good', COMPLETED_WITH_ISSUES: 'warn', FAILED: 'bad',
}

export function MigrationPage() {
  const signedIn = useSignedIn()
  const toast = useToast()
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const [mode, setMode] = useState<MigrationMode>('BACKFILL')
  const [batchSize, setBatchSize] = useState(500)
  const [description, setDescription] = useState('')
  const [page, setPage] = useState(0)
  const [keyword, setKeyword] = useState('')

  const runs = useQuery({ queryKey: ['migration-runs'], queryFn: () => migrationApi.runs(200) })
  const overview = useQuery({ queryKey: ['dashboard', 'overview'], queryFn: dashboardApi.overview })

  const create = useMutation({
    mutationFn: () => migrationApi.createRun(mode, batchSize, description || undefined),
    onSuccess: (run) => {
      toast.ok(`${modeLabel[run.mode]} 작업 ${run.runId}번을 만들었습니다`)
      queryClient.invalidateQueries({ queryKey: ['migration-runs'] })
      navigate(`/migration/${run.runId}`)
    },
    onError: toast.error,
  })
  const switchSource = useMutation({
    mutationFn: migrationApi.switchReadSource,
    onSuccess: (r) => { toast.ok(`화면이 ${readSourceLabel(r.readSource)} 자료를 쓰도록 바꿨습니다`); queryClient.invalidateQueries() },
    onError: toast.error,
  })

  if (runs.isError) return <ErrorState error={runs.error} onRetry={() => runs.refetch()} />
  const o = overview.data
  const all = (runs.data ?? []).filter((r) => matchesKeyword(keyword, r.runId, r.description, modeLabel[r.mode], runStatusLabel[r.status]))

  return (
    <>
      <div className="page-head">
        <div>
          <h1>이관</h1>
          <p>미리 검사 → 기존 자료 옮기기 → 바뀐 내용 옮기기 → 옮긴 자료 맞춰 보기 → 새 시스템으로 바꾸기</p>
        </div>
      </div>

      {o && (
        <Card title="화면이 쓰는 자료" sub="새 시스템으로 바꾸기는 2시간 안에 맞춰 본 결과 문제가 하나도 없을 때만 됩니다. 예전 시스템으로 되돌리기는 언제든 됩니다">
          <div className="between" style={{ flexWrap: 'wrap' }}>
            <div className="hstack">
              <Badge tone={o.readSource === 'NEW' ? 'good' : 'info'}>현재 {o.readSource}</Badge>
              {o.latestVerify ? (
                <span className="secondary">최근 맞춰 보기 작업 {o.latestVerify.runId}번: 빠짐 {o.latestVerify.missing} · 다름 {o.latestVerify.mismatch} · 새 쪽에만 있음 {o.latestVerify.orphan} · {fmtMinutes(o.latestVerify.ageMinutes)} 전</span>
              ) : <span className="secondary">맞춰 본 기록 없음</span>}
            </div>
            {signedIn && <div className="btn-row">
              <button className="btn primary" disabled={o.readSource === 'NEW' || !o.readSwitchAllowed || switchSource.isPending} onClick={() => switchSource.mutate('NEW')}>NEW로 전환</button>
              <button className="btn" disabled={o.readSource === 'LEGACY' || switchSource.isPending} onClick={() => switchSource.mutate('LEGACY')}>예전 시스템으로 되돌리기</button>
            </div>}
          </div>
          {o.readSource === 'LEGACY' && !o.readSwitchAllowed && (
            <div style={{ marginTop: 12 }}>
              <Notice tone="info" title="전환 전에 할 일">
                {o.counts.totalTitles === 0 ? '기존 자료 옮기기 작업을 만들어 미리 검사와 옮기기를 끝까지 돌리세요. ' : ''}
                {o.counts.pendingChanges > 0 ? `아직 옮기지 않은 변경 ${o.counts.pendingChanges}건을 옮기세요. 바뀐 내용 옮기기 작업이나 모니터링 화면에서 할 수 있습니다. ` : ''}
                옮긴 자료 맞춰 보기 작업으로 문제가 0건인지 확인하세요.
              </Notice>
            </div>
          )}
        </Card>
      )}

      {signedIn && <Card title="새 이관 작업">
        <form className="toolbar" onSubmit={(e) => { e.preventDefault(); create.mutate() }}>
          <label className="field">
            <span>작업 종류</span>
            <select value={mode} onChange={(e) => setMode(e.target.value as MigrationMode)}>
              <option value="BACKFILL">기존 자료 옮기기</option>
              <option value="SYNC">바뀐 내용 옮기기</option>
              <option value="VERIFY">옮긴 자료 맞춰 보기</option>
            </select>
          </label>
          <label className="field" style={{ width: 130 }}>
            <span>한 번에 옮길 건수</span>
            <input type="number" min={1} max={5000} value={batchSize} onChange={(e) => setBatchSize(Number(e.target.value))} />
          </label>
          <label className="field" style={{ flex: '1 1 220px' }}>
            <span>설명</span>
            <input value={description} onChange={(e) => setDescription(e.target.value)} placeholder="예: 첫 번째 옮기기" />
          </label>
          <button className="btn primary" type="submit" disabled={create.isPending}>작업 만들기</button>
        </form>
      </Card>}

      <Card title="이관 작업 기록" actions={<input className="search-box" type="search" placeholder="번호, 설명, 작업 종류 검색" aria-label="번호, 설명, 작업 종류 검색" value={keyword} onChange={(e) => { setKeyword(e.target.value); setPage(0) }} />}>
        {runs.isPending ? <Loading /> : all.length === 0 ? <Empty>작업이 없습니다</Empty> : (
          <>
            <div className="table-wrap">
              <table>
                <thead><tr>
                  <th scope="col" className="num">#</th><th scope="col">작업 종류</th><th scope="col">상태</th><th scope="col">설명</th><th scope="col" className="num">나눈 횟수</th><th scope="col" className="num">시도</th>
                  <th scope="col" className="num">옮기지 못함</th><th scope="col" className="num">참고</th><th scope="col" className="num">작품</th><th scope="col">시작</th><th scope="col" className="num">소요</th>
                </tr></thead>
                <tbody>{all.slice(page * PAGE, (page + 1) * PAGE).map((r) => (
                  <tr key={r.runId} className="clickable" onClick={() => navigate(`/migration/${r.runId}`)} tabIndex={0} onKeyDown={(e) => { if (e.key === 'Enter') navigate(`/migration/${r.runId}`) }}>
                    <td className="num mono">{r.runId}</td>
                    <td>{modeLabel[r.mode]}</td>
                    <td><Badge tone={runTone[r.status]}>{runStatusLabel[r.status]}</Badge></td>
                    <td className="wrap">{r.description}</td>
                    <td className="num">{r.batchCount} × {r.batchSize}</td>
                    <td className="num">{r.attemptCount}</td>
                    <td className="num">{r.errorCount ? <Badge tone="bad">{r.errorCount}</Badge> : 0}</td>
                    <td className="num">{fmtNumber(r.infoCount)}</td>
                    <td className="num">{fmtNumber(r.upsertedTitles)}</td>
                    <td>{fmtDateTime(r.startedAt ?? r.createdAt)}</td>
                    <td className="num">{fmtDuration(r.startedAt, r.finishedAt)}</td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
            <Pagination page={page} totalPages={Math.ceil(all.length / PAGE)} total={all.length} size={PAGE} onPage={setPage} />
          </>
        )}
      </Card>
    </>
  )
}
