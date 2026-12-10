import { useQuery } from '@tanstack/react-query'
import { dashboardApi } from '@/api/endpoints'
import { HBarCard, VBarCard } from '@/components/charts'
import { ErrorState, Kpi, Loading } from '@/components/ui'
import { fmtPercent } from '@/lib/format'
import { issueTypeLabel, providerLabel, titleStatusLabel, titleTypeLabel } from '@/lib/labels'

export function StatisticsPage() {
  const stats = useQuery({ queryKey: ['dashboard', 'statistics'], queryFn: dashboardApi.statistics })
  const overview = useQuery({ queryKey: ['dashboard', 'overview'], queryFn: dashboardApi.overview })

  if (stats.isPending) return <Loading />
  if (stats.isError) return <ErrorState error={stats.error} onRetry={() => stats.refetch()} />
  const s = stats.data
  const c = overview.data?.counts
  const thisYear = String(new Date().getFullYear())

  return (
    <>
      <div className="page-head">
        <div>
          <h1>통계</h1>
          <p>작품 정보가 어떻게 나뉘어 있는지, 외부 사이트 번호와 한국어 제목이 얼마나 갖춰졌는지</p>
        </div>
      </div>

      {c && (
        <div className="grid grid-4">
          <Kpi label="다른 사이트와 이은 작품" value={fmtPercent(c.titlesWithExternalId, c.totalTitles)} ratio={c.totalTitles ? c.titlesWithExternalId / c.totalTitles : 0} />
          <Kpi label="한국어 제목이 있는 작품 비율" value={fmtPercent(c.titlesWithKo, c.totalTitles)} ratio={c.totalTitles ? c.titlesWithKo / c.totalTitles : 0} />
          <Kpi label="다른 사이트로 확인된 인물" value={fmtPercent(c.personCount - c.nameOnlyPersonCount, c.personCount)} ratio={c.personCount ? 1 - c.nameOnlyPersonCount / c.personCount : 0} />
          <Kpi label="시리즈당 평균 에피소드" value={c.seriesCount ? (c.episodeCount / c.seriesCount).toFixed(1) : '-'} />
        </div>
      )}

      <div className="grid grid-2">
        <HBarCard title="유형별" data={s.byType} labelOf={(l) => titleTypeLabel[l] ?? l} />
        <HBarCard title="상태별" sub="예전 시스템에서 지워진 작품은 지우지 않고 상태만 바꿔 둡니다" data={s.byStatus} labelOf={(l) => titleStatusLabel[l] ?? l} />
      </div>
      <VBarCard title="공개 연도별" sub="올해 공개작은 주황으로 표시" data={s.byReleaseYear} highlight={(l) => l === thisYear} />
      <div className="grid grid-2">
        <HBarCard title="많은 장르 20개" data={s.byGenre} tall />
        <div className="grid">
          <HBarCard title="사이트별로 이은 작품" data={s.byProvider} labelOf={(l) => providerLabel[l] ?? l} />
          <HBarCard title="제목 언어별" data={s.byLanguage} />
        </div>
      </div>
      <HBarCard title="최근 옮기기 작업에서 나온 문제" labelWidth={190} sub="옮기지 못함은 빠지고, 참고는 옮기고 기록만 남깁니다"
        data={s.issuesByType} labelOf={(l) => { const [sev, type = ''] = l.split(' '); return `${sev} · ${issueTypeLabel[type] ?? type}` }} />
    </>
  )
}
