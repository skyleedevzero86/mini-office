import { Alert } from 'antd'
import type { CSSProperties } from 'react'
import { ApiError, errorMessage } from '@/backoffice/platform'

const READ_SOURCE_CLOSED = 'M005'

export function ContentErrorAlert({ error, style }: { error: unknown; style?: CSSProperties }) {
  if (error instanceof ApiError && error.code === READ_SOURCE_CLOSED) {
    return (
      <Alert
        type="info"
        showIcon
        style={style}
        message="새 카탈로그가 아직 열리지 않았습니다."
        description="content-meta가 아직 옛 테이블에서 읽고 있습니다. 이관 대조 결과가 모두 0건이 된 뒤 읽기 원천을 NEW로 바꾸면 콘텐츠 목록과 상세가 보입니다."
      />
    )
  }
  return <Alert type="error" style={style} message={errorMessage(error)} />
}
