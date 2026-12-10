import type { SlaFreshnessRow } from '@/api/types'
import { fmtDateTime, fmtMinutes } from '@/lib/format'
import { jobLabel } from '@/lib/labels'
import { Badge, Empty } from './ui'

export function SlaTable({ rows }: { rows: SlaFreshnessRow[] }) {
  if (rows.length === 0) return <Empty>사용 중인 정기 작업이 없습니다</Empty>
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th scope="col">작업</th><th scope="col">제때 돌았는지</th><th scope="col">마지막 성공</th><th scope="col" className="num">경과</th>
            <th scope="col" className="num">허용 간격</th><th scope="col" className="num">24시간 실패</th><th scope="col" className="num">24시간 시간 넘김</th>
          </tr>
        </thead>
        <tbody>
          {rows.map((r) => (
            <tr key={r.jobName}>
              <td><b>{jobLabel[r.jobName] ?? r.jobName}</b> <span className="muted mono">{r.jobName}</span></td>
              <td>{r.freshness === 'OK' ? <Badge tone="good">정상</Badge> : <Badge tone="bad">늦어짐</Badge>}</td>
              <td>{fmtDateTime(r.lastSuccessAt)}</td>
              <td className="num">{fmtMinutes(r.minutesSinceSuccess)}</td>
              <td className="num">{fmtMinutes(r.maxGapMinutes)}</td>
              <td className="num">{r.failures24h > 0 ? <Badge tone="bad">{r.failures24h}</Badge> : 0}</td>
              <td className="num">{r.slaBreaches24h > 0 ? <Badge tone="warn">{r.slaBreaches24h}</Badge> : 0}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
