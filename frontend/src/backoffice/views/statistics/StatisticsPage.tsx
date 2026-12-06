import { FileSearchOutlined, GlobalOutlined, TeamOutlined, VideoCameraOutlined } from '@ant-design/icons'
import { useQuery } from '@tanstack/react-query'
import { Alert, Card, Col, Row, Space, Typography } from 'antd'
import { contentApi } from '@/backoffice/api/content'
import type { LabelCount } from '@/backoffice/api/types'
import { BarRankChart, DonutChart, GrowCard, TabChartCard, TrendChart, type ChartPoint } from '@/backoffice/components/charts/StatCharts'
import { errorMessage } from '@/backoffice/platform'
import { statsTypeLabel, titleStatusLabel } from '@/backoffice/utils/labels'

const GENRE_LIMIT = 12

const toPoints = (rows: LabelCount[] | undefined, labels?: Record<string, string>): ChartPoint[] =>
  (rows ?? []).map((row) => ({ name: labels?.[row.label] ?? row.label, value: row.cnt }))

const percent = (part: number | undefined, total: number | undefined) =>
  part === undefined || !total ? '-' : `${Math.round((part / total) * 100)}%`

export function StatisticsPage() {
  const overview = useQuery({ queryKey: ['content', 'overview'], queryFn: contentApi.overview })
  const stats = useQuery({ queryKey: ['content', 'statistics'], queryFn: contentApi.statistics })
  const counts = overview.data?.counts
  const loading = stats.isLoading

  const byYear = toPoints(stats.data?.byReleaseYear).sort((a, b) => a.name.localeCompare(b.name))
  const byGenre = toPoints(stats.data?.byGenre).sort((a, b) => b.value - a.value).slice(0, GENRE_LIMIT)

  return (
    <Space direction="vertical" size="large" style={{ width: '100%' }}>
      <Typography.Title level={4} style={{ margin: 0 }}>
        콘텐츠 통계
      </Typography.Title>

      {(overview.error || stats.error) && <Alert type="error" message={errorMessage(overview.error ?? stats.error)} />}

      <Row gutter={[16, 16]}>
        <Col xs={24} sm={12} xl={6}>
          <GrowCard
            title="전체 작품"
            tag="작품"
            value={counts?.totalTitles}
            icon={<VideoCameraOutlined />}
            footerLabel="영화 / 시리즈"
            footerValue={counts ? `${counts.movieCount} / ${counts.seriesCount + counts.animationCount}` : undefined}
            loading={overview.isLoading}
          />
        </Col>
        <Col xs={24} sm={12} xl={6}>
          <GrowCard
            title="회차"
            tag="시리즈"
            tagColor="green"
            value={counts?.episodeCount}
            icon={<FileSearchOutlined />}
            footerLabel="시즌"
            footerValue={counts?.seasonCount}
            loading={overview.isLoading}
          />
        </Col>
        <Col xs={24} sm={12} xl={6}>
          <GrowCard
            title="외부 식별자 연결"
            tag="TMDB IMDb KOBIS"
            tagColor="purple"
            value={counts?.titlesWithExternalId}
            icon={<GlobalOutlined />}
            footerLabel="연결 비율"
            footerValue={percent(counts?.titlesWithExternalId, counts?.totalTitles)}
            loading={overview.isLoading}
          />
        </Col>
        <Col xs={24} sm={12} xl={6}>
          <GrowCard
            title="인물"
            tag="출연 제작"
            tagColor="orange"
            value={counts?.personCount}
            icon={<TeamOutlined />}
            footerLabel="한국어 제목 보유 작품"
            footerValue={counts?.titlesWithKo}
            loading={overview.isLoading}
          />
        </Col>
      </Row>

      <TabChartCard
        tabs={[
          { key: 'year', tab: '개봉 연도별 작품 수', render: () => <TrendChart data={byYear} loading={loading} /> },
          { key: 'genre', tab: '장르 상위', render: () => <BarRankChart data={byGenre} loading={loading} horizontal height={360} /> },
        ]}
      />

      <Row gutter={[16, 16]}>
        <Col xs={24} lg={8}>
          <Card title="작품 유형">
            <DonutChart data={toPoints(stats.data?.byType, statsTypeLabel)} loading={loading} />
          </Card>
        </Col>
        <Col xs={24} lg={8}>
          <Card title="작품 상태">
            <DonutChart data={toPoints(stats.data?.byStatus, titleStatusLabel)} loading={loading} />
          </Card>
        </Col>
        <Col xs={24} lg={8}>
          <Card title="외부 식별자 제공처">
            <BarRankChart data={toPoints(stats.data?.byProvider)} loading={loading} height={260} />
          </Card>
        </Col>
      </Row>

      <Row gutter={[16, 16]}>
        <Col xs={24} lg={8}>
          <Card title="제목 언어">
            <DonutChart data={toPoints(stats.data?.byLanguage)} loading={loading} />
          </Card>
        </Col>
        <Col xs={24} lg={16}>
          <Card title="이관 검사에서 나온 문제 종류">
            <BarRankChart data={toPoints(stats.data?.issuesByType)} loading={loading} horizontal height={380} />
          </Card>
        </Col>
      </Row>
    </Space>
  )
}
