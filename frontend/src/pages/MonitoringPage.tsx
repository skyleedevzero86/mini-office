import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link } from 'react-router'
import { dashboardApi, operationApi, tmdbApi } from '@/api/endpoints'
import type { BatchJob, BatchOutcome } from '@/api/types'
import { BatchTrendChart } from '@/components/BatchTrendChart'
import { Carousel } from '@/components/Carousel'
import { JobDurationChart, MonitoringKpis, QualityRuleChart } from '@/components/MonitoringAnalysis'
import { SlaTable } from '@/components/SlaTable'
import { useToast } from '@/components/Toast'
import { Badge, Card, Empty, ErrorState, Loading, Pagination } from '@/components/ui'
import { fmtDateTime, fmtDuration, fmtNumber, posterUrl } from '@/lib/format'
import { jobLabel, sourceTableLabel } from '@/lib/labels'
import { LIST_SIZE, matchesKeyword } from '@/lib/list'
import { useSignedIn } from '@/lib/signedIn'

const RUNS_PAGE = LIST_SIZE

function outcomeMessage(o: BatchOutcome): [string, string | null] {
  if (o.skipped) return [`${jobLabel[o.job]}: 건너뜀`, o.message]
  if (!o.success) return [`${jobLabel[o.job]}: 실패`, o.message]
  return [`${jobLabel[o.job]} 완료, ${o.processed}건 처리`, o.slaBreached ? '정한 시간을 넘겼습니다' : null]
}

function CreditCollectCard() {
  const toast = useToast()
  const queryClient = useQueryClient()
  const [onlyMissing, setOnlyMissing] = useState(true)
  const progress = useQuery({
    queryKey: ['tmdb-collect'],
    queryFn: tmdbApi.collectProgress,
    retry: false,
    refetchInterval: (q) => (q.state.data?.status === 'RUNNING' ? 2_000 : false),
  })
  const start = useMutation({
    mutationFn: () => tmdbApi.startCollect(onlyMissing),
    onSuccess: (p) => {
      toast.ok('출연진과 관계 받기를 시작했습니다', `${fmtNumber(p.total)}편을 차례로 받습니다`)
      queryClient.setQueryData(['tmdb-collect'], p)
      queryClient.invalidateQueries({ queryKey: ['relation-candidates'] })
    },
    onError: toast.error,
  })
  const p = progress.data
  const running = p?.status === 'RUNNING'
  const percent = p && p.total > 0 ? Math.round((p.done / p.total) * 100) : 0
  return (
    <Card title="TMDB 출연진과 관계 한꺼번에 받기" sub="TMDB에 연결된 작품의 출연진, 인물 사진, 비슷한 작품, 추천 작품을 뒤에서 차례로 받습니다"
      actions={<div className="btn-row">
        <select value={onlyMissing ? 'missing' : 'all'} onChange={(e) => setOnlyMissing(e.target.value === 'missing')} aria-label="받을 작품" disabled={running}>
          <option value="missing">아직 받지 않은 작품만</option>
          <option value="all">연결된 작품 모두 다시</option>
        </select>
        <button className="btn primary" disabled={running || start.isPending} onClick={() => start.mutate()}>받기 시작</button>
      </div>}>
      {progress.isPending ? <Loading /> : progress.isError ? <Empty>진행 상태를 불러오지 못했습니다</Empty> : !p || p.status === 'IDLE' ? <Empty>서버를 띄운 뒤 아직 받지 않았습니다</Empty> : (
        <>
          <div className="between">
            <span>
              <Badge tone={p.status === 'DONE' ? 'good' : p.status === 'FAILED' ? 'bad' : 'warn'}>{p.status === 'DONE' ? '끝남' : p.status === 'FAILED' ? '멈춤' : '받는 중'}</Badge>
              {' '}{fmtNumber(p.done)} / {fmtNumber(p.total)}편 · 성공 {fmtNumber(p.succeeded)}편 · 실패 {fmtNumber(p.failed.length)}편 · 출연진 {fmtNumber(p.savedRows)}줄 · 관계 {fmtNumber(p.savedRelations)}줄
            </span>
            <span className="muted">{p.startedAt ? `시작 ${fmtDateTime(p.startedAt)}` : ''}{p.finishedAt ? ` · 끝 ${fmtDateTime(p.finishedAt)}` : ''}</span>
          </div>
          <div className="meter"><span style={{ width: `${percent}%` }} /></div>
          {p.message && <p className="muted">{p.message}</p>}
          {p.failed.length > 0 && (
            <ul className="muted">
              {p.failed.slice(0, 10).map((f) => <li key={f.titleId}>작품 {f.titleId}: {f.reason}</li>)}
            </ul>
          )}
        </>
      )}
    </Card>
  )
}

function PersonCollectCard() {
  const toast = useToast()
  const queryClient = useQueryClient()
  const [onlyMissing, setOnlyMissing] = useState(true)
  const progress = useQuery({
    queryKey: ['tmdb-person-collect'],
    queryFn: tmdbApi.personCollectProgress,
    retry: false,
    refetchInterval: (q) => (q.state.data?.status === 'RUNNING' ? 2_000 : false),
  })
  const start = useMutation({
    mutationFn: () => tmdbApi.startPersonCollect(onlyMissing),
    onSuccess: (p) => {
      toast.ok('인물 정보 받기를 시작했습니다', `${fmtNumber(p.total)}명을 차례로 받습니다`)
      queryClient.setQueryData(['tmdb-person-collect'], p)
    },
    onError: toast.error,
  })
  const p = progress.data
  const running = p?.status === 'RUNNING'
  const percent = p && p.total > 0 ? Math.round((p.done / p.total) * 100) : 0
  return (
    <Card title="TMDB 인물 정보 한꺼번에 받기" sub="출연진을 받아 만든 인물의 소개, 생일, IMDb 번호, 출연작 전체를 뒤에서 차례로 받습니다"
      actions={<div className="btn-row">
        <select value={onlyMissing ? 'missing' : 'all'} onChange={(e) => setOnlyMissing(e.target.value === 'missing')} aria-label="받을 인물" disabled={running}>
          <option value="missing">아직 받지 않은 인물만</option>
          <option value="all">인물 모두 다시</option>
        </select>
        <button className="btn primary" disabled={running || start.isPending} onClick={() => start.mutate()}>받기 시작</button>
      </div>}>
      {progress.isPending ? <Loading /> : progress.isError ? <Empty>진행 상태를 불러오지 못했습니다</Empty> : !p || p.status === 'IDLE' ? <Empty>서버를 띄운 뒤 아직 받지 않았습니다</Empty> : (
        <>
          <div className="between">
            <span>
              <Badge tone={p.status === 'DONE' ? 'good' : p.status === 'FAILED' ? 'bad' : 'warn'}>{p.status === 'DONE' ? '끝남' : p.status === 'FAILED' ? '멈춤' : '받는 중'}</Badge>
              {' '}{fmtNumber(p.done)} / {fmtNumber(p.total)}명 · 성공 {fmtNumber(p.succeeded)}명 · 실패 {fmtNumber(p.failed.length)}명 · 출연작 {fmtNumber(p.savedWorks)}줄
            </span>
            <span className="muted">{p.startedAt ? `시작 ${fmtDateTime(p.startedAt)}` : ''}{p.finishedAt ? ` · 끝 ${fmtDateTime(p.finishedAt)}` : ''}</span>
          </div>
          <div className="meter"><span style={{ width: `${percent}%` }} /></div>
          {p.message && <p className="muted">{p.message}</p>}
          {p.failed.length > 0 && (
            <ul className="muted">
              {p.failed.slice(0, 10).map((f) => <li key={f.tmdbPersonId}>인물 {f.tmdbPersonId}: {f.reason}</li>)}
            </ul>
          )}
        </>
      )}
    </Card>
  )
}

function RelationCandidateCard() {
  const candidates = useQuery({ queryKey: ['relation-candidates'], queryFn: () => tmdbApi.relationCandidates(30), retry: false })
  const rows = candidates.data ?? []
  return (
    <Card title="등록 후보 작품" sub="우리 작품의 비슷한 작품과 추천 작품 가운데 아직 우리 작품에 없는 작품입니다. 많이 가리킨 순서입니다">
      {candidates.isPending ? <Loading /> : candidates.isError ? <Empty>등록 후보를 불러오지 못했습니다</Empty> : rows.length === 0 ? <Empty>저장한 관계가 없습니다. 위에서 받기를 먼저 해 주세요</Empty> : (
        <Carousel className="similar-strip">
          {rows.map((r) => {
            const img = posterUrl(r.posterPath, 185)
            return (
              <Link key={`${r.targetKind}-${r.targetTmdbId}`} to={`/explore/${r.targetKind === 'TV' ? 'tv' : 'movie'}/${r.targetTmdbId}`} className="similar-item" title={r.referencedBy.split('\n').join(', ')}>
                <div className="similar-poster">{img ? <img src={img} alt="" loading="lazy" /> : <span>{r.targetTitle.slice(0, 1)}</span>}</div>
                <div className="similar-name">{r.targetTitle}</div>
                <div className="similar-sub">{[r.targetKind === 'TV' ? '시리즈' : '영화', r.releaseDate?.slice(0, 4), `${r.referenceCount}편이 가리킴`].filter(Boolean).join(' · ')}</div>
              </Link>
            )
          })}
        </Carousel>
      )}
    </Card>
  )
}

export function MonitoringPage() {
  const signedIn = useSignedIn()
  const toast = useToast()
  const queryClient = useQueryClient()
  const [job, setJob] = useState<BatchJob | ''>('')
  const [page, setPage] = useState(0)
  const [keyword, setKeyword] = useState('')
  const [days, setDays] = useState(7)

  const sla = useQuery({ queryKey: ['sla'], queryFn: operationApi.sla, refetchInterval: 30_000 })
  const runs = useQuery({ queryKey: ['batch-runs', job], queryFn: () => operationApi.batchRuns(job || undefined, 200), refetchInterval: 30_000 })
  const trend = useQuery({ queryKey: ['dashboard', 'trend', days], queryFn: () => dashboardApi.batchTrend(days) })
  const quality = useQuery({ queryKey: ['quality-latest'], queryFn: dashboardApi.latestQuality })
  const verify = useQuery({ queryKey: ['verify-latest'], queryFn: dashboardApi.latestVerify })

  const refresh = () => queryClient.invalidateQueries()
  const run = useMutation({
    mutationFn: async (which: BatchJob): Promise<BatchOutcome> => {
      if (which === 'LEGACY_SYNC') return operationApi.runSync()
      if (which === 'LEGACY_VERIFY') return operationApi.runVerify()
      return (await operationApi.runQuality()).outcome
    },
    onSuccess: (o) => {
      const [title, detail] = outcomeMessage(o)
      if (o.success) toast.ok(title, detail)
      else toast.error(new Error(`${title}${detail ? ` — ${detail}` : ''}`))
      refresh()
    },
    onError: toast.error,
  })

  if (sla.isError) return <ErrorState error={sla.error} onRetry={() => sla.refetch()} />
  const allRuns = (runs.data ?? []).filter((r) => matchesKeyword(keyword, r.jobRunId, jobLabel[r.jobName], r.worker, r.errorMessage))
  const pageRuns = allRuns.slice(page * RUNS_PAGE, (page + 1) * RUNS_PAGE)

  return (
    <>
      <div className="page-head">
        <div>
          <h1>모니터링</h1>
          <p>정기 작업 기록과 자료 상태 · 바뀐 내용 옮기기는 1분마다, 맞춰 보기는 1시간마다, 품질 점검은 하루마다 · 30초마다 새로 고침</p>
        </div>
        {signedIn && <div className="btn-row">
          {(['LEGACY_SYNC', 'LEGACY_VERIFY', 'QUALITY_CHECK'] as const).map((j) => (
            <button key={j} className="btn" disabled={run.isPending} onClick={() => run.mutate(j)}>{jobLabel[j]} 지금 실행</button>
          ))}
        </div>}
      </div>

      {signedIn && <CreditCollectCard />}
      {signedIn && <PersonCollectCard />}
      {signedIn && <RelationCandidateCard />}

      <Card title="정기 작업이 제때 돌았는지">{sla.isPending ? <Loading /> : <SlaTable rows={sla.data} />}</Card>

      <div className="between">
        <span />
        <label className="field" style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
          <span>기간</span>
          <select value={days} onChange={(e) => setDays(Number(e.target.value))}>
            {[7, 14, 30].map((d) => <option key={d} value={d}>최근 {d}일</option>)}
          </select>
        </label>
      </div>
      {trend.data ? (
        <>
          <MonitoringKpis rows={trend.data} days={days} quality={quality.data} />
          <BatchTrendChart rows={trend.data} days={days} />
          <div className="grid grid-2">
            <JobDurationChart rows={trend.data} days={days} />
            <QualityRuleChart quality={quality.data} />
          </div>
        </>
      ) : <Card title="정기 작업 실행 추이"><Loading /></Card>}

      <Card title="정기 작업 기록" sub="같은 작업은 겹쳐 돌지 않고, 정한 시간의 3배가 지나도 실행 중이면 멈춘 것으로 처리합니다"
        actions={<div className="btn-row">
          <input className="search-box" type="search" placeholder="번호, 작업, 서버, 사유 검색" aria-label="번호, 작업, 서버, 사유 검색" value={keyword} onChange={(e) => { setKeyword(e.target.value); setPage(0) }} />
          <select value={job} onChange={(e) => { setJob(e.target.value as BatchJob | ''); setPage(0) }} aria-label="작업 필터">
            <option value="">전체 작업</option>
            {(['LEGACY_SYNC', 'LEGACY_VERIFY', 'QUALITY_CHECK'] as const).map((j) => <option key={j} value={j}>{jobLabel[j]}</option>)}
          </select>
        </div>}>
        {runs.isPending ? <Loading /> : allRuns.length === 0 ? <Empty>실행 기록이 없습니다. 위의 "지금 실행"으로 한 번 돌려 보세요</Empty> : (
          <>
            <div className="table-wrap">
              <table>
                <thead><tr><th scope="col" className="num">#</th><th scope="col">작업</th><th scope="col">상태</th><th scope="col">시작</th><th scope="col" className="num">소요</th><th scope="col" className="num">처리</th><th scope="col">제시간</th><th scope="col">실행 서버</th><th scope="col">사유</th></tr></thead>
                <tbody>{pageRuns.map((r) => (
                  <tr key={r.jobRunId}>
                    <td className="num mono">{r.jobRunId}</td>
                    <td>{jobLabel[r.jobName] ?? r.jobName}</td>
                    <td>{r.status === 'SUCCESS' ? <Badge tone="good">성공</Badge> : r.status === 'FAILED' ? <Badge tone="bad">실패</Badge> : <Badge tone="info">실행 중</Badge>}</td>
                    <td>{fmtDateTime(r.startedAt)}</td>
                    <td className="num">{fmtDuration(r.startedAt, r.finishedAt)}</td>
                    <td className="num">{fmtNumber(r.processedCount)}</td>
                    <td>{r.slaBreached ? <Badge tone="warn">시간 넘김</Badge> : <span className="muted">-</span>}</td>
                    <td className="mono muted">{r.worker}</td>
                    <td className="wrap secondary">{r.errorMessage ?? ''}</td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
            <Pagination page={page} totalPages={Math.ceil(allRuns.length / RUNS_PAGE)} total={allRuns.length} size={RUNS_PAGE} onPage={setPage} />
          </>
        )}
      </Card>

      <div className="grid grid-2">
        <Card title="최근 데이터 품질 점검" sub="문제가 정한 건수를 넘으면 기준 미달입니다">
          {quality.isPending ? <Loading /> : !quality.data ? <Empty>점검 기록이 없습니다</Empty> : (
            <div className="table-wrap">
              <table>
                <thead><tr><th scope="col">규칙</th><th scope="col">중요도</th><th scope="col" className="num">문제 건수</th><th scope="col" className="num">허용</th><th scope="col">판정</th><th scope="col">예시</th></tr></thead>
                <tbody>{quality.data.rules.map((r) => (
                  <tr key={r.ruleCode}>
                    <td>{r.ruleName}</td>
                    <td>{r.severity === 'HIGH' ? <Badge tone="warn">HIGH</Badge> : <Badge>LOW</Badge>}</td>
                    <td className="num">{fmtNumber(r.violationCount)}</td>
                    <td className="num">{fmtNumber(r.threshold)}</td>
                    <td>{r.result === 'PASS' ? <Badge tone="good">통과</Badge> : <Badge tone="bad">기준 미달</Badge>}</td>
                    <td className="mono muted ellipsis" title={r.sampleKeys ?? ''}>{r.sampleKeys ?? ''}</td>
                  </tr>
                ))}</tbody>
              </table>
            </div>
          )}
        </Card>
        <Card title="최근 옮긴 자료 맞춰 보기" sub={verify.data ? `${fmtDateTime(verify.data.latest.finishedAt)} · 예전 자료와 옮긴 자료의 건수와 내용이 같은지 견줍니다` : undefined}>
          {verify.isPending ? <Loading /> : !verify.data ? <Empty>맞춰 본 기록이 없습니다</Empty> : (
            <table>
              <thead><tr><th scope="col">원본 테이블</th><th scope="col" className="num">원본</th><th scope="col" className="num">신규</th><th scope="col" className="num">누락</th><th scope="col" className="num">불일치</th><th scope="col" className="num">고아</th></tr></thead>
              <tbody>{verify.data.tables.map((t) => (
                <tr key={t.sourceTable}>
                  <td>{sourceTableLabel[t.sourceTable] ?? t.sourceTable}</td>
                  <td className="num">{fmtNumber(t.sourceCount)}</td>
                  <td className="num">{fmtNumber(t.targetCount)}</td>
                  {[t.missingCount, t.mismatchCount, t.orphanCount].map((n, i) => (
                    <td key={i} className="num">{n === 0 ? '0' : <Badge tone="bad">{n}</Badge>}</td>
                  ))}
                </tr>
              ))}</tbody>
            </table>
          )}
        </Card>
      </div>
    </>
  )
}
