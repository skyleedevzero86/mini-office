import { useState } from 'react'
import { settings } from '@/lib/settings'

export function SettingsDialog({ onClose }: { onClose: (saved: boolean) => void }) {
  const [token, setToken] = useState(settings.adminToken())
  const [worker, setWorker] = useState(settings.worker())

  return (
    <div className="dialog-backdrop" onClick={() => onClose(false)}>
      <form
        className="dialog"
        onClick={(e) => e.stopPropagation()}
        onSubmit={(e) => {
          e.preventDefault()
          settings.save(token, worker)
          onClose(true)
        }}
      >
        <h2>운영 설정</h2>
        <p>자료를 바꾸려면 운영 담당자에게 받은 운영 열쇠를 넣어 주세요. 넣은 값은 이 브라우저에만 남습니다.</p>
        <label className="field">
          <span>운영 열쇠</span>
          <input type="password" value={token} onChange={(e) => setToken(e.target.value)} placeholder="받은 운영 열쇠" autoFocus />
        </label>
        <label className="field">
          <span>작업자 이름</span>
          <input value={worker} onChange={(e) => setWorker(e.target.value)} placeholder="작업 기록에 남을 이름" />
        </label>
        <div className="btn-row" style={{ justifyContent: 'flex-end' }}>
          <button type="button" className="btn" onClick={() => onClose(false)}>취소</button>
          <button type="submit" className="btn primary">저장</button>
        </div>
      </form>
    </div>
  )
}
