import { Bar, BarChart, CartesianGrid, Legend, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { BatchTrendRow, QualityDetail } from '@/api/types'
import { fmtNumber } from '@/lib/format'
import { jobLabel } from '@/lib/labels'
import { CHART, ChartCard } from './charts'
import { Kpi } from './ui'

const axisTick = { fill: CHART.axis, fontSize: 12 }

export function MonitoringKpis({ rows, days, quality }: { rows: BatchTrendRow[]; days: number; quality: QualityDetail | null | undefined }) {
  const success = rows.reduce((n, r) => n + r.successCount, 0)
  const failed = rows.reduce((n, r) => n + r.failedCount, 0)
  const late = rows.reduce((n, r) => n + r.slaBreachedCount, 0)
  const total = success + failed
  const rules = quality?.rules ?? []
  const passed = rules.filter((r) => r.result === 'PASS').length
  return (
    <div className="grid grid-4">
      <Kpi label={`최근 ${days}일 실행`} value={total} foot={`성공 ${fmtNumber(success)}건`} ratio={total ? success / total : undefined} />
      <Kpi label="실패" value={failed} foot={total ? `전체의 ${Math.round((failed / total) * 100)}%` : '실행 기록 없음'} />
      <Kpi label="정한 시간을 넘김" value={late} foot="한 번 실행이 허용 시간보다 오래 걸린 횟수" />
      <Kpi label="품질 점검 통과" value={rules.length ? `${passed} / ${rules.length}` : '-'} foot={quality ? `점검 ${quality.jobRunId}번 기준` : '점검 기록 없음'} ratio={rules.length ? passed / rules.length : undefined} />
    </div>
  )
}

export function JobDurationChart({ rows, days }: { rows: BatchTrendRow[]; days: number }) {
  const byJob = new Map<string, { runs: number; total: number }>()
  for (const r of rows) {
    if (r.avgDurationMs == null) continue
    const runs = r.successCount + r.failedCount
    const slot = byJob.get(r.jobName) ?? { runs: 0, total: 0 }
    slot.runs += runs
    slot.total += r.avgDurationMs * runs
    byJob.set(r.jobName, slot)
  }
  const data = [...byJob.entries()].map(([job, v]) => ({ name: jobLabel[job] ?? job, 평균: v.runs ? Math.round(v.total / v.runs) : 0, 실행: v.runs }))
  return (
    <ChartCard title="작업별 평균 걸린 시간" sub={`최근 ${days}일 · 1000밀리초가 1초`}
      rows={data.map((d) => ({ name: d.name, sec: `${fmtNumber(d.평균)}밀리초`, runs: fmtNumber(d.실행) }))}
      columns={[{ key: 'name', label: '작업' }, { key: 'sec', label: '평균', num: true }, { key: 'runs', label: '실행', num: true }]}>
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={data} layout="vertical" margin={{ top: 4, right: 24, bottom: 4, left: 8 }}>
          <CartesianGrid horizontal={false} stroke={CHART.grid} />
          <XAxis type="number" tick={axisTick} axisLine={false} tickLine={false} />
          <YAxis type="category" dataKey="name" width={130} tick={axisTick} axisLine={false} tickLine={false} />
          <Tooltip cursor={{ fill: '#f0efec' }} formatter={(v) => [`${fmtNumber(Number(v))}밀리초`, '평균']} />
          <Bar dataKey="평균" fill={CHART.series1} radius={[0, 4, 4, 0]} maxBarSize={20} />
        </BarChart>
      </ResponsiveContainer>
    </ChartCard>
  )
}

export function QualityRuleChart({ quality }: { quality: QualityDetail | null | undefined }) {
  const data = (quality?.rules ?? []).map((r) => ({ name: r.ruleName, 문제: r.violationCount, 허용: r.threshold }))
  return (
    <ChartCard title="품질 규칙별 문제 건수" sub={quality ? `점검 ${quality.jobRunId}번 · 문제가 허용보다 많으면 기준 미달` : undefined}
      rows={data.map((d) => ({ name: d.name, bad: fmtNumber(d.문제), ok: fmtNumber(d.허용) }))}
      columns={[{ key: 'name', label: '규칙' }, { key: 'bad', label: '문제', num: true }, { key: 'ok', label: '허용', num: true }]}>
      <ResponsiveContainer width="100%" height="100%">
        <BarChart data={data} layout="vertical" margin={{ top: 4, right: 24, bottom: 4, left: 8 }} barGap={2}>
          <CartesianGrid horizontal={false} stroke={CHART.grid} />
          <XAxis type="number" allowDecimals={false} tick={axisTick} axisLine={false} tickLine={false} />
          <YAxis type="category" dataKey="name" width={150} interval={0} tick={axisTick} axisLine={false} tickLine={false} />
          <Tooltip cursor={{ fill: '#f0efec' }} />
          <Legend iconType="square" wrapperStyle={{ fontSize: 12 }} />
          <Bar dataKey="문제" fill={CHART.critical} radius={[0, 4, 4, 0]} maxBarSize={14} />
          <Bar dataKey="허용" fill={CHART.axis} radius={[0, 4, 4, 0]} maxBarSize={14} />
        </BarChart>
      </ResponsiveContainer>
    </ChartCard>
  )
}
