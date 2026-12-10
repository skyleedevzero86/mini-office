import { useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, Descriptions, Select, Space, Table, Tag, Typography } from 'antd'
import { useState } from 'react'
import { contentApi } from '@/backoffice/api/content'
import type { EpisodeDraft } from '@/backoffice/api/types'
import { RequestApprovalModal } from '@/backoffice/components/RequestApprovalModal'
import { errorMessage } from '@/backoffice/platform'
import { fmtDate } from '@/backoffice/utils/time'

const MAX_PER_REQUEST = 50

export function EpisodeGapCard({ titleId, seasons, canWrite }: { titleId: number; seasons: number; canWrite: boolean }) {
  const [seasonNo, setSeasonNo] = useState(1)
  const [selected, setSelected] = useState<number[]>([])
  const [asking, setAsking] = useState(false)
  const gap = useQuery({
    queryKey: ['content', 'episodeGap', titleId, seasonNo],
    queryFn: () => contentApi.episodeGap(titleId, seasonNo),
    retry: false,
  })
  const g = gap.data
  const chosen = selected.length > 0 ? selected : (g?.missing ?? []).slice(0, MAX_PER_REQUEST).map((m) => m.episodeNo)
  const options = Array.from({ length: Math.max(seasons, 1) }, (_, i) => ({ value: i + 1, label: `시즌 ${i + 1}` }))

  return (
    <Card
      title="시즌과 회차 비교"
      extra={
        <Select
          aria-label="비교할 시즌"
          value={seasonNo}
          options={options}
          style={{ width: 120 }}
          onChange={(v) => {
            setSeasonNo(v)
            setSelected([])
          }}
        />
      }
    >
      {gap.error && <Alert type="error" showIcon message={errorMessage(gap.error)} />}
      {g && (
        <Space direction="vertical" style={{ width: '100%' }}>
          <Descriptions size="small" column={{ xs: 1, sm: 2, xl: 4 }}>
            <Descriptions.Item label="TMDB에 있는 회차">{g.tmdbEpisodes}개</Descriptions.Item>
            <Descriptions.Item label="우리 쪽 회차">{g.internalEpisodes}개</Descriptions.Item>
            <Descriptions.Item label="예전 자료에 적힌 회차">{g.recordedEpisodes != null ? `${g.recordedEpisodes}개` : '-'}</Descriptions.Item>
            <Descriptions.Item label="우리 쪽 시즌">{g.seasonExists ? <Tag color="green">있음</Tag> : <Tag>없음, 회차를 넣으면 함께 만듦</Tag>}</Descriptions.Item>
          </Descriptions>
          <Typography.Text strong>우리 쪽에 빠진 회차 {g.missing.length}개</Typography.Text>
          <Table<EpisodeDraft>
            size="small"
            rowKey="episodeNo"
            scroll={{ x: 'max-content' }}
            pagination={{ pageSize: 10, hideOnSinglePage: true }}
            dataSource={g.missing}
            locale={{ emptyText: '빠진 회차가 없습니다' }}
            rowSelection={canWrite ? {
              selectedRowKeys: selected,
              onChange: (keys) => setSelected((keys as number[]).slice(0, MAX_PER_REQUEST)),
            } : undefined}
            columns={[
              { title: '회차', dataIndex: 'episodeNo', width: 70 },
              { title: '회차 제목', dataIndex: 'episodeName', render: (v: string | null) => v ?? '-' },
              { title: '방영일', dataIndex: 'airDate', width: 120, render: (v: string | null) => fmtDate(v) },
              { title: '길이', dataIndex: 'runtimeMin', width: 80, align: 'right', render: (v: number | null) => (v ? `${v}분` : '-') },
            ]}
          />
          <Space wrap>
            <Typography.Text strong>TMDB에는 없고 우리 쪽에만 있는 회차</Typography.Text>
            {g.extra.length === 0 ? <Typography.Text type="secondary">없음</Typography.Text> : g.extra.map((no) => <Tag key={no} color="orange">{no}회</Tag>)}
          </Space>
          {canWrite && g.missing.length > 0 && (
            <div className="bo-actions">
              <Button type="primary" onClick={() => setAsking(true)}>
                {selected.length > 0 ? `고른 ${chosen.length}개` : `빠진 회차 ${chosen.length}개`} 넣기 승인 요청
              </Button>
            </div>
          )}
        </Space>
      )}
      {asking && (
        <RequestApprovalModal
          open
          toolName="content_add_missing_episodes"
          title={`시즌 ${seasonNo} 빠진 회차 넣기 승인 요청`}
          args={{ titleId, seasonNo, episodeNos: chosen }}
          reasonArg="reason"
          onClose={() => setAsking(false)}
        />
      )}
    </Card>
  )
}
