import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, App, Button, Card, Select, Space, Table, Tag, Typography } from 'antd'
import { useState } from 'react'
import { contentApi } from '@/backoffice/api/content'
import type { BatchJob, BatchOutcome, BatchRunRow, SlaFreshnessRow } from '@/backoffice/api/types'
import { errorMessage, usePermission } from '@/backoffice/platform'
import { batchJobLabel, batchStatusLabel, label } from '@/backoffice/utils/labels'
import { fmtDateTime } from '@/backoffice/utils/time'

const JOBS: BatchJob[] = ['LEGACY_SYNC', 'LEGACY_VERIFY', 'QUALITY_CHECK']
const REFRESH = 30_000

const statusColor: Record<BatchRunRow['status'], string> = { RUNNING: 'processing', SUCCESS: 'success', FAILED: 'error' }

function outcomeText(o: BatchOutcome): string {
  const name = label(batchJobLabel, o.job)
  if (o.skipped) return `${name}: 건너뜀${o.message ? ` ${o.message}` : ''}`
  if (!o.success) return `${name}: 실패${o.message ? ` ${o.message}` : ''}`
  return `${name} 끝, ${o.processed}건 처리${o.slaBreached ? ', 정한 시간을 넘김' : ''}`
}

export function MonitoringPage() {
  const { message } = App.useApp()
  const { can } = usePermission()
  const queryClient = useQueryClient()
  const [job, setJob] = useState<BatchJob | undefined>()

  const sla = useQuery({ queryKey: ['content', 'sla'], queryFn: contentApi.sla, refetchInterval: REFRESH })
  const runs = useQuery({ queryKey: ['content', 'batch-runs', job], queryFn: () => contentApi.batchRuns(job, 100), refetchInterval: REFRESH })
  const run = useMutation({
    mutationFn: contentApi.runBatch,
    onSuccess: (o) => {
      if (o.success) message.success(outcomeText(o))
      else message.error(outcomeText(o))
      void queryClient.invalidateQueries({ queryKey: ['content'] })
    },
    onError: (e) => message.error(errorMessage(e)),
  })

  return (
    <Space direction="vertical" size="large" style={{ width: '100%' }}>
      <Space style={{ width: '100%', justifyContent: 'space-between' }} wrap>
        <div>
          <Typography.Title level={4} style={{ margin: 0 }}>모니터링</Typography.Title>
          <Typography.Text type="secondary">바뀐 내용 옮기기는 1분마다, 맞춰 보기는 1시간마다, 품질 점검은 하루마다 돌고 이 화면은 30초마다 새로 고칩니다</Typography.Text>
        </div>
        {can('content:write') && (
          <Space wrap>
            {JOBS.map((j) => (
              <Button key={j} loading={run.isPending && run.variables === j} disabled={run.isPending} onClick={() => run.mutate(j)}>
                {label(batchJobLabel, j)} 지금 실행
              </Button>
            ))}
          </Space>
        )}
      </Space>

      {(sla.error || runs.error) && <Alert type="error" showIcon message={errorMessage(sla.error ?? runs.error)} />}

      <Card title="정기 작업이 제때 돌았는지">
        <Table<SlaFreshnessRow>
          rowKey="jobName"
          size="small"
          loading={sla.isLoading}
          dataSource={sla.data ?? []}
          pagination={false}
          columns={[
            { title: '작업', dataIndex: 'jobName', render: (v: string) => label(batchJobLabel, v) },
            { title: '상태', dataIndex: 'freshness', render: (v: SlaFreshnessRow['freshness']) => <Tag color={v === 'OK' ? 'success' : 'error'}>{v === 'OK' ? '제때 돎' : '늦음'}</Tag> },
            { title: '마지막 성공', dataIndex: 'lastSuccessAt', render: (v: string | null) => fmtDateTime(v) },
            { title: '성공 뒤 지난 분', dataIndex: 'minutesSinceSuccess', align: 'right', render: (v: number | null) => (v === null ? '-' : v) },
            { title: '허용 분', dataIndex: 'maxGapMinutes', align: 'right' },
            { title: '24시간 실패', dataIndex: 'failures24h', align: 'right' },
            { title: '24시간 시간 넘김', dataIndex: 'slaBreaches24h', align: 'right' },
          ]}
        />
      </Card>

      <Card
        title="작업 기록"
        extra={(
          <Select<BatchJob | undefined>
            allowClear
            placeholder="모든 작업"
            style={{ width: 200 }}
            value={job}
            onChange={setJob}
            options={JOBS.map((j) => ({ value: j, label: label(batchJobLabel, j) }))}
            aria-label="작업 고르기"
          />
        )}
      >
        <Table<BatchRunRow>
          rowKey="jobRunId"
          size="small"
          loading={runs.isLoading}
          dataSource={runs.data ?? []}
          pagination={{ pageSize: 20, showSizeChanger: false }}
          columns={[
            { title: '번호', dataIndex: 'jobRunId', align: 'right', width: 90 },
            { title: '작업', dataIndex: 'jobName', render: (v: string) => label(batchJobLabel, v) },
            { title: '결과', dataIndex: 'status', render: (v: BatchRunRow['status'], r) => (
              <Space size={4}>
                <Tag color={statusColor[v]}>{label(batchStatusLabel, v)}</Tag>
                {r.slaBreached && <Tag color="warning">시간 넘김</Tag>}
              </Space>
            ) },
            { title: '시작', dataIndex: 'startedAt', render: (v: string | null) => fmtDateTime(v) },
            { title: '끝', dataIndex: 'finishedAt', render: (v: string | null) => fmtDateTime(v) },
            { title: '처리 건수', dataIndex: 'processedCount', align: 'right' },
            { title: '실행한 사람', dataIndex: 'worker' },
            { title: '오류', dataIndex: 'errorMessage', ellipsis: true, render: (v: string | null) => v ?? '' },
          ]}
        />
      </Card>
    </Space>
  )
}
