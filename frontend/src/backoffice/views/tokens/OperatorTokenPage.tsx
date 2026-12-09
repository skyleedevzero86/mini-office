import { KeyOutlined } from '@ant-design/icons'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, App, Button, Card, Col, Form, Input, InputNumber, Modal, Popconfirm, Row, Segmented, Space, Statistic, Table, Tag, Typography } from 'antd'
import { useState } from 'react'
import { contentApi } from '@/backoffice/api/content'
import type { IssuedOperatorToken, OperatorToken, OperatorTokenStatus } from '@/backoffice/api/types'
import { LIST_PAGE_SIZE, LIST_SCROLL, listPagination } from '@/backoffice/components/listTable'
import { errorMessage } from '@/backoffice/platform'
import { fmtDateTime } from '@/backoffice/utils/time'

type View = 'ALL' | 'UNUSED' | 'IN_USE' | 'ENDED'

const STATUS_TEXT: Record<OperatorTokenStatus, { label: string; color: string }> = {
  UNUSED: { label: '안 쓴 것', color: 'blue' },
  IN_USE: { label: '쓰는 중', color: 'green' },
  EXPIRED: { label: '기간 끝남', color: 'default' },
  REVOKED: { label: '폐기함', color: 'red' },
}

function IssueModal({ onClose, onIssued }: { onClose: () => void; onIssued: (token: IssuedOperatorToken) => void }) {
  const [form] = Form.useForm<{ holderName: string; memo?: string; validDays: number }>()
  const issue = useMutation({ mutationFn: contentApi.issueOperatorToken, onSuccess: onIssued })
  return (
    <Modal open title="운영 토큰 발급" okText="발급" cancelText="닫기" onCancel={onClose} onOk={() => form.submit()} confirmLoading={issue.isPending}>
      {issue.error && <Alert type="error" message={errorMessage(issue.error)} style={{ marginBottom: 12 }} />}
      <Form form={form} layout="vertical" initialValues={{ validDays: 30 }} onFinish={(v) => issue.mutate({ ...v, memo: v.memo?.trim() || undefined })}>
        <Form.Item name="holderName" label="받는 사람" rules={[{ required: true, whitespace: true, message: '받는 사람을 적어 주세요' }]}>
          <Input maxLength={50} placeholder="예: 콘텐츠운영팀 김하나" />
        </Form.Item>
        <Form.Item name="memo" label="발급 사유">
          <Input maxLength={200} placeholder="예: 12월 이관 점검" />
        </Form.Item>
        <Form.Item name="validDays" label="쓸 수 있는 날수" rules={[{ required: true, message: '날수를 적어 주세요' }]}>
          <InputNumber min={1} max={90} addonAfter="일" style={{ width: 160 }} />
        </Form.Item>
      </Form>
    </Modal>
  )
}

function IssuedModal({ token, onClose }: { token: IssuedOperatorToken; onClose: () => void }) {
  return (
    <Modal open title="운영 토큰을 발급했습니다" footer={<Button type="primary" onClick={onClose}>확인했습니다</Button>} onCancel={onClose}>
      <Space direction="vertical" style={{ width: '100%' }}>
        <Alert type="warning" showIcon message="이 토큰은 지금 한 번만 보입니다. 복사해서 받는 사람에게 바로 전달하세요." />
        <Typography.Text>받는 사람: {token.holderName}</Typography.Text>
        <Typography.Text>끝나는 일시: {fmtDateTime(token.expiresAt)}</Typography.Text>
        <Typography.Paragraph copyable={{ text: token.token, tooltips: ['복사', '복사했습니다'] }} code style={{ wordBreak: 'break-all' }}>
          {token.token}
        </Typography.Paragraph>
        <Typography.Text type="secondary">받는 사람은 content-meta 화면의 운영 토큰 입력 칸에 이 토큰을 넣으면 됩니다.</Typography.Text>
      </Space>
    </Modal>
  )
}

export function OperatorTokenPage() {
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const [view, setView] = useState<View>('ALL')
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(1)
  const [issuing, setIssuing] = useState(false)
  const [issued, setIssued] = useState<IssuedOperatorToken | null>(null)

  const summary = useQuery({ queryKey: ['operator-tokens', 'summary'], queryFn: contentApi.operatorTokenSummary })
  const list = useQuery({
    queryKey: ['operator-tokens', view, keyword, page],
    queryFn: () => contentApi.operatorTokens({ status: view === 'ALL' ? undefined : view, q: keyword || undefined, page: page - 1, size: LIST_PAGE_SIZE }),
    placeholderData: keepPreviousData,
  })
  const refresh = () => void queryClient.invalidateQueries({ queryKey: ['operator-tokens'] })
  const revoke = useMutation({
    mutationFn: contentApi.revokeOperatorToken,
    onSuccess: () => {
      message.success('토큰을 폐기했습니다. 이 토큰으로는 더 이상 운영 화면을 쓸 수 없습니다.')
      refresh()
    },
    onError: (e) => message.error(errorMessage(e)),
  })

  const counts = summary.data
  const ended = counts ? counts.EXPIRED + counts.REVOKED : undefined

  return (
    <Card title="운영 토큰" extra={<Button type="primary" icon={<KeyOutlined />} onClick={() => setIssuing(true)}>토큰 발급</Button>}>
      <Space direction="vertical" style={{ width: '100%' }}>
        <Typography.Text type="secondary">
          content-meta 운영 화면을 쓸 사람에게 토큰을 발급합니다. 토큰 원문은 저장하지 않아 발급할 때 한 번만 보이며, 끝 네 글자로 어떤 토큰인지 알아봅니다.
        </Typography.Text>
        {(summary.error || list.error) && <Alert type="error" message={errorMessage(summary.error ?? list.error)} />}
        <Row gutter={16}>
          <Col span={8}><Card size="small"><Statistic title="안 쓴 것" value={counts?.UNUSED ?? '-'} /></Card></Col>
          <Col span={8}><Card size="small"><Statistic title="쓰는 중" value={counts?.IN_USE ?? '-'} /></Card></Col>
          <Col span={8}><Card size="small"><Statistic title="끝난 것" value={ended ?? '-'} suffix={counts ? <Typography.Text type="secondary" style={{ fontSize: 12 }}>기간 끝남 {counts.EXPIRED}, 폐기 {counts.REVOKED}</Typography.Text> : undefined} /></Card></Col>
        </Row>
        <Space wrap>
          <Segmented<View>
            value={view}
            onChange={(v) => {
              setView(v)
              setPage(1)
            }}
            options={[
              { value: 'ALL', label: '전체' },
              { value: 'UNUSED', label: '안 쓴 것' },
              { value: 'IN_USE', label: '쓰는 중' },
              { value: 'ENDED', label: '끝난 것' },
            ]}
          />
          <Input.Search
            allowClear
            placeholder="받는 사람, 사유, 끝 네 글자 검색"
            style={{ width: 280 }}
            onSearch={(v) => {
              setKeyword(v.trim())
              setPage(1)
            }}
          />
        </Space>
        <Table<OperatorToken>
          rowKey="tokenId"
          size="small"
          loading={list.isFetching}
          dataSource={list.data?.items ?? []}
          scroll={{ ...LIST_SCROLL, x: 1300 }}
          pagination={listPagination(page, list.data?.total ?? 0, setPage)}
          locale={{ emptyText: '발급한 토큰이 없습니다' }}
          columns={[
            { title: '번호', dataIndex: 'tokenId', width: 70 },
            { title: '상태', dataIndex: 'status', width: 100, render: (v: OperatorTokenStatus) => <Tag color={STATUS_TEXT[v].color}>{STATUS_TEXT[v].label}</Tag> },
            { title: '받는 사람', dataIndex: 'holderName', width: 160 },
            { title: '끝 네 글자', dataIndex: 'tokenHint', width: 100, render: (v: string) => <code>…{v}</code> },
            { title: '사유', dataIndex: 'memo', ellipsis: true, render: (v: string | null) => v ?? '-' },
            { title: '발급한 사람', dataIndex: 'issuedBy', width: 110, ellipsis: true },
            { title: '발급 일시', dataIndex: 'issuedAt', width: 170, render: (v: string) => fmtDateTime(v) },
            { title: '끝나는 일시', dataIndex: 'expiresAt', width: 170, render: (v: string) => fmtDateTime(v) },
            { title: '마지막 사용', dataIndex: 'lastUsedAt', width: 170, render: (v: string | null) => (v ? fmtDateTime(v) : '-') },
            { title: '쓴 횟수', dataIndex: 'useCount', width: 80, align: 'right' as const },
            {
              title: '',
              key: 'revoke',
              width: 80,
              render: (_, r) =>
                r.status === 'UNUSED' || r.status === 'IN_USE' ? (
                  <Popconfirm title="이 토큰을 폐기할까요?" description="폐기하면 바로 쓸 수 없고 되돌릴 수 없습니다." okText="폐기" cancelText="취소" onConfirm={() => revoke.mutate(r.tokenId)}>
                    <Button size="small" danger loading={revoke.isPending && revoke.variables === r.tokenId}>폐기</Button>
                  </Popconfirm>
                ) : null,
            },
          ]}
        />
      </Space>
      {issuing && (
        <IssueModal
          onClose={() => setIssuing(false)}
          onIssued={(token) => {
            setIssuing(false)
            setIssued(token)
            refresh()
          }}
        />
      )}
      {issued && <IssuedModal token={issued} onClose={() => setIssued(null)} />}
    </Card>
  )
}
