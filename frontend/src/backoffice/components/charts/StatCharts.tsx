import { Card, Empty, Space, Spin, Statistic, Tag, Typography } from 'antd'
import type { ReactNode } from 'react'
import { useState } from 'react'
import {
  Area,
  AreaChart,
  Bar,
  BarChart,
  CartesianGrid,
  Cell,
  Legend,
  Line,
  LineChart,
  Pie,
  PieChart,
  ResponsiveContainer,
  Tooltip,
  XAxis,
  YAxis,
} from 'recharts'

export const CHART_COLORS = ['#1677ff', '#52c41a', '#faad14', '#f5222d', '#722ed1', '#13c2c2', '#eb2f96', '#fa8c16']

export interface ChartPoint {
  name: string
  value: number
}

export interface GrowCardProps {
  title: string
  tag: string
  tagColor?: string
  value: number | string | undefined
  icon: ReactNode
  footerLabel: string
  footerValue: number | string | undefined
  loading?: boolean
}

export function GrowCard({ title, tag, tagColor = 'blue', value, icon, footerLabel, footerValue, loading }: GrowCardProps) {
  return (
    <Card size="small" title={title} extra={<Tag color={tagColor}>{tag}</Tag>} loading={loading}>
      <Space style={{ width: '100%', justifyContent: 'space-between', padding: '8px 4px' }}>
        <Statistic value={value ?? '-'} valueStyle={{ fontSize: 26 }} />
        <span style={{ fontSize: 36, color: '#1677ff' }}>{icon}</span>
      </Space>
      <Space style={{ width: '100%', justifyContent: 'space-between', padding: '4px', borderTop: '1px solid #f0f0f0' }}>
        <Typography.Text type="secondary">{footerLabel}</Typography.Text>
        <Typography.Text>{footerValue ?? '-'}</Typography.Text>
      </Space>
    </Card>
  )
}

function ChartBody({ loading, empty, height, children }: { loading?: boolean; empty: boolean; height: number; children: ReactNode }) {
  if (loading) {
    return (
      <div style={{ height, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
        <Spin />
      </div>
    )
  }
  if (empty) {
    return (
      <div style={{ height, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
        <Empty description="자료가 없습니다" image={Empty.PRESENTED_IMAGE_SIMPLE} />
      </div>
    )
  }
  return (
    <div style={{ height }}>
      <ResponsiveContainer width="100%" height="100%">
        {children as React.ReactElement}
      </ResponsiveContainer>
    </div>
  )
}

export function DonutChart({ data, loading, height = 260 }: { data: ChartPoint[]; loading?: boolean; height?: number }) {
  const rows = data.filter((row) => row.value > 0)
  return (
    <ChartBody loading={loading} empty={rows.length === 0} height={height}>
      <PieChart>
        <Pie data={rows} dataKey="value" nameKey="name" innerRadius="45%" outerRadius="75%" paddingAngle={2}>
          {rows.map((row, index) => (
            <Cell key={row.name} fill={CHART_COLORS[index % CHART_COLORS.length]} />
          ))}
        </Pie>
        <Tooltip />
        <Legend />
      </PieChart>
    </ChartBody>
  )
}

export function BarRankChart({ data, loading, height = 300, horizontal = false }: { data: ChartPoint[]; loading?: boolean; height?: number; horizontal?: boolean }) {
  return (
    <ChartBody loading={loading} empty={data.length === 0} height={height}>
      {horizontal ? (
        <BarChart data={data} layout="vertical" margin={{ left: 24, right: 16 }}>
          <CartesianGrid strokeDasharray="3 3" horizontal={false} />
          <XAxis type="number" allowDecimals={false} />
          <YAxis type="category" dataKey="name" width={150} interval={0} tick={{ fontSize: 11 }} />
          <Tooltip />
          <Bar dataKey="value" name="건수" fill={CHART_COLORS[0]} radius={[0, 4, 4, 0]} />
        </BarChart>
      ) : (
        <BarChart data={data} margin={{ right: 16 }}>
          <CartesianGrid strokeDasharray="3 3" vertical={false} />
          <XAxis dataKey="name" interval={0} />
          <YAxis allowDecimals={false} />
          <Tooltip />
          <Bar dataKey="value" name="건수" fill={CHART_COLORS[0]} radius={[4, 4, 0, 0]} />
        </BarChart>
      )}
    </ChartBody>
  )
}

export function TrendChart({ data, loading, height = 300 }: { data: ChartPoint[]; loading?: boolean; height?: number }) {
  return (
    <ChartBody loading={loading} empty={data.length === 0} height={height}>
      <AreaChart data={data} margin={{ right: 16 }}>
        <defs>
          <linearGradient id="trendFill" x1="0" y1="0" x2="0" y2="1">
            <stop offset="5%" stopColor={CHART_COLORS[0]} stopOpacity={0.35} />
            <stop offset="95%" stopColor={CHART_COLORS[0]} stopOpacity={0} />
          </linearGradient>
        </defs>
        <CartesianGrid strokeDasharray="3 3" vertical={false} />
        <XAxis dataKey="name" />
        <YAxis allowDecimals={false} />
        <Tooltip />
        <Area type="monotone" dataKey="value" name="건수" stroke={CHART_COLORS[0]} fill="url(#trendFill)" strokeWidth={2} />
      </AreaChart>
    </ChartBody>
  )
}

export interface ChartSeries {
  key: string
  name: string
  color: string
}

export function MultiTrendChart({ data, series, loading, height = 300 }: { data: Record<string, string | number>[]; series: ChartSeries[]; loading?: boolean; height?: number }) {
  return (
    <ChartBody loading={loading} empty={data.length === 0} height={height}>
      <LineChart data={data} margin={{ right: 16 }}>
        <CartesianGrid strokeDasharray="3 3" vertical={false} />
        <XAxis dataKey="name" />
        <YAxis allowDecimals={false} />
        <Tooltip />
        <Legend />
        {series.map((s) => (
          <Line key={s.key} type="monotone" dataKey={s.key} name={s.name} stroke={s.color} strokeWidth={2} dot={false} />
        ))}
      </LineChart>
    </ChartBody>
  )
}

export interface ChartTab {
  key: string
  tab: string
  render: () => ReactNode
}

export function TabChartCard({ tabs, extra }: { tabs: ChartTab[]; extra?: ReactNode }) {
  const [active, setActive] = useState(tabs[0]?.key ?? '')
  const current = tabs.find((tab) => tab.key === active) ?? tabs[0]
  return (
    <Card tabList={tabs.map(({ key, tab }) => ({ key, tab }))} activeTabKey={current?.key} onTabChange={setActive} tabBarExtraContent={extra}>
      {current?.render()}
    </Card>
  )
}
