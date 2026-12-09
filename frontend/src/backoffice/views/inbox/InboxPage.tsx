import { MailOutlined, NotificationOutlined, SendOutlined } from '@ant-design/icons'
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, App, Badge, Button, Card, Form, Input, Modal, Segmented, Select, Space, Switch, Table, Tabs, Typography } from 'antd'
import { useMemo, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router'
import { authApi } from '@/backoffice/api/auth'
import { governanceApi } from '@/backoffice/api/governance'
import type { MessageBox, MessageView, NotificationView } from '@/backoffice/api/types'
import { LIST_PAGE_SIZE, LIST_SCROLL, listPagination } from '@/backoffice/components/listTable'
import { StatusTag } from '@/backoffice/components/StatusTag'
import { errorMessage, usePermission } from '@/backoffice/platform'
import { boPath } from '@/backoffice/routes'
import { notificationKindColor, notificationKindLabel } from '@/backoffice/utils/labels'
import { fmtDateTime } from '@/backoffice/utils/time'

export const INBOX_POLL_MS = 15_000
export const UNREAD_KEY = ['inbox', 'unread'] as const
const PAGE = LIST_PAGE_SIZE

function useDirectory() {
  return useQuery({ queryKey: ['auth', 'directory'], queryFn: authApi.directory, staleTime: 300_000 })
}

function ComposeModal({ initialRecipient, onClose }: { readonly initialRecipient?: number; readonly onClose: () => void }) {
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const { user } = usePermission()
  const directory = useDirectory()
  const [form] = Form.useForm<{ recipientId: number; body: string }>()
  const send = useMutation({
    mutationFn: (v: { recipientId: number; body: string }) => governanceApi.sendMessage(v.recipientId, v.body),
    onSuccess: () => {
      message.success('메시지를 보냈습니다.')
      void queryClient.invalidateQueries({ queryKey: ['inbox'] })
      onClose()
    },
    onError: (e) => message.error(errorMessage(e)),
  })
  const options = (directory.data ?? [])
    .filter((d) => d.id !== user?.id)
    .map((d) => ({ value: d.id, label: [d.name, d.team, d.position].filter(Boolean).join(' · ') }))

  return (
    <Modal
      open
      title="메시지 보내기"
      okText="보내기"
      cancelText="닫기"
      confirmLoading={send.isPending}
      onCancel={onClose}
      onOk={() => form.validateFields().then((v) => send.mutate(v))}
      destroyOnHidden
    >
      {directory.error && <Alert type="error" message={errorMessage(directory.error)} style={{ marginBottom: 12 }} />}
      <Form form={form} layout="vertical" initialValues={{ recipientId: initialRecipient }}>
        <Form.Item name="recipientId" label="받는 사람" rules={[{ required: true, message: '받는 사람을 골라 주세요.' }]}>
          <Select showSearch optionFilterProp="label" loading={directory.isLoading} options={options} />
        </Form.Item>
        <Form.Item name="body" label="내용" rules={[{ required: true, whitespace: true, message: '내용을 적어 주세요.' }, { max: 2000 }]}>
          <Input.TextArea rows={6} showCount maxLength={2000} />
        </Form.Item>
      </Form>
    </Modal>
  )
}

function MessageTab() {
  const queryClient = useQueryClient()
  const directory = useDirectory()
  const [box, setBox] = useState<MessageBox>('inbox')
  const [unreadOnly, setUnreadOnly] = useState(false)
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(1)
  const [opened, setOpened] = useState<MessageView | null>(null)
  const [composing, setComposing] = useState<{ to?: number } | null>(null)
  const names = useMemo(() => new Map((directory.data ?? []).map((d) => [String(d.id), d.name])), [directory.data])
  const list = useQuery({
    queryKey: ['inbox', 'messages', box, unreadOnly, keyword, page],
    queryFn: () => governanceApi.messages({ box, unread: box === 'inbox' && unreadOnly, q: keyword || undefined, _start: (page - 1) * PAGE, _end: page * PAGE }),
    refetchInterval: INBOX_POLL_MS,
  })
  const read = useMutation({
    mutationFn: (id: number) => governanceApi.readMessage(id),
    onSuccess: (m) => {
      setOpened(m)
      void queryClient.invalidateQueries({ queryKey: ['inbox'] })
    },
  })

  const open = (m: MessageView) => {
    setOpened(m)
    if (box === 'inbox' && !m.read) read.mutate(m.id)
  }

  return (
    <Space direction="vertical" style={{ width: '100%' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: 8 }}>
      <Space wrap>
        <Segmented
          value={box}
          onChange={(v) => {
            setBox(v as MessageBox)
            setPage(1)
          }}
          options={[
            { value: 'inbox', label: '받은 메시지' },
            { value: 'sent', label: '보낸 메시지' },
          ]}
        />
        {box === 'inbox' && (
          <Space size={6}>
            <Switch
              size="small"
              checked={unreadOnly}
              onChange={(v) => {
                setUnreadOnly(v)
                setPage(1)
              }}
            />
            <Typography.Text>안 읽은 것만</Typography.Text>
          </Space>
        )}
        <Input.Search
          allowClear
          placeholder="내용, 보낸 사람 검색"
          style={{ width: 240 }}
          onSearch={(v) => {
            setKeyword(v.trim())
            setPage(1)
          }}
        />
      </Space>
        <Button type="primary" icon={<SendOutlined />} onClick={() => setComposing({})}>
          메시지 보내기
        </Button>
      </div>
      {list.error && <Alert type="error" message={errorMessage(list.error)} />}
      <Table<MessageView>
        rowKey="id"
        size="small"
        loading={list.isLoading}
        dataSource={list.data?.data ?? []}
        onRow={(m) => ({ onClick: () => open(m), style: { cursor: 'pointer' } })}
        scroll={LIST_SCROLL}
        pagination={listPagination(page, list.data?.total ?? 0, setPage)}
        columns={[
          {
            title: '',
            key: 'read',
            width: 28,
            render: (_, m) => (box === 'inbox' && !m.read ? <Badge status="error" /> : null),
          },
          {
            title: box === 'inbox' ? '보낸 사람' : '받는 사람',
            key: 'who',
            width: 140,
            render: (_, m) => (box === 'inbox' ? m.senderName : (names.get(m.recipientId) ?? `사용자 ${m.recipientId}`)),
          },
          {
            title: '내용',
            dataIndex: 'body',
            ellipsis: true,
            render: (v: string, m) => (box === 'inbox' && !m.read ? <Typography.Text strong>{v}</Typography.Text> : v),
          },
          {
            title: '상태',
            key: 'state',
            width: 90,
            render: (_, m) => (m.read ? <Typography.Text type="secondary">읽음</Typography.Text> : <Typography.Text type="danger">안 읽음</Typography.Text>),
          },
          { title: '보낸 일시', dataIndex: 'createdAt', width: 140, render: (v: string) => fmtDateTime(v) },
        ]}
      />
      {opened && (
        <Modal
          open
          title={box === 'inbox' ? `${opened.senderName} 님이 보낸 메시지` : `${names.get(opened.recipientId) ?? opened.recipientId} 님에게 보낸 메시지`}
          onCancel={() => setOpened(null)}
          footer={
            <Space>
              {box === 'inbox' && (
                <Button
                  type="primary"
                  onClick={() => {
                    setComposing({ to: Number(opened.senderId) })
                    setOpened(null)
                  }}
                >
                  답장
                </Button>
              )}
              <Button onClick={() => setOpened(null)}>닫기</Button>
            </Space>
          }
        >
          <Typography.Paragraph type="secondary">{fmtDateTime(opened.createdAt)}</Typography.Paragraph>
          <Typography.Paragraph style={{ whiteSpace: 'pre-wrap' }}>{opened.body}</Typography.Paragraph>
        </Modal>
      )}
      {composing && <ComposeModal initialRecipient={composing.to} onClose={() => setComposing(null)} />}
    </Space>
  )
}

function NotificationTab() {
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const [unreadOnly, setUnreadOnly] = useState(false)
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(1)
  const list = useQuery({
    queryKey: ['inbox', 'notifications', unreadOnly, keyword, page],
    queryFn: () => governanceApi.notifications({ unread: unreadOnly, q: keyword || undefined, _start: (page - 1) * PAGE, _end: page * PAGE }),
    refetchInterval: INBOX_POLL_MS,
  })
  const refresh = () => void queryClient.invalidateQueries({ queryKey: ['inbox'] })
  const read = useMutation({ mutationFn: (id: number) => governanceApi.readNotification(id), onSuccess: refresh })
  const readAll = useMutation({
    mutationFn: governanceApi.readAllNotifications,
    onSuccess: (r) => {
      message.success(`알림 ${r.read}건을 읽음으로 바꿨습니다.`)
      refresh()
    },
    onError: (e) => message.error(errorMessage(e)),
  })

  const open = (n: NotificationView) => {
    if (!n.read) read.mutate(n.id)
    if (n.resourceType === 'approval' && n.resourceId) navigate(boPath(`/approvals/${n.resourceId}`))
    else if (n.resourceType === 'issue' && n.resourceId) navigate(boPath(`/issues/${n.resourceId}`))
  }

  return (
    <Space direction="vertical" style={{ width: '100%' }}>
      <Space wrap>
        <Space size={6}>
          <Switch
            size="small"
            checked={unreadOnly}
            onChange={(v) => {
              setUnreadOnly(v)
              setPage(1)
            }}
          />
          <Typography.Text>안 읽은 것만</Typography.Text>
        </Space>
        <Input.Search
          allowClear
          placeholder="알림 제목 검색"
          style={{ width: 240 }}
          onSearch={(v) => {
            setKeyword(v.trim())
            setPage(1)
          }}
        />
        <Button onClick={() => readAll.mutate()} loading={readAll.isPending}>
          모두 읽음
        </Button>
      </Space>
      {list.error && <Alert type="error" message={errorMessage(list.error)} />}
      <Table<NotificationView>
        rowKey="id"
        size="small"
        loading={list.isLoading}
        dataSource={list.data?.data ?? []}
        onRow={(n) => ({ onClick: () => open(n), style: { cursor: 'pointer' } })}
        scroll={LIST_SCROLL}
        pagination={listPagination(page, list.data?.total ?? 0, setPage)}
        columns={[
          { title: '', key: 'read', width: 28, render: (_, n) => (n.read ? null : <Badge status="error" />) },
          {
            title: '종류',
            dataIndex: 'kind',
            width: 110,
            render: (v: string) => <StatusTag value={v} labels={notificationKindLabel} colors={notificationKindColor} />,
          },
          {
            title: '내용',
            dataIndex: 'title',
            ellipsis: true,
            render: (v: string, n) => (n.read ? v : <Typography.Text strong>{v}</Typography.Text>),
          },
          { title: '일시', dataIndex: 'createdAt', width: 140, render: (v: string) => fmtDateTime(v) },
        ]}
      />
    </Space>
  )
}

export function InboxPage() {
  const [params, setParams] = useSearchParams()
  const tab = params.get('tab') === 'notifications' ? 'notifications' : 'messages'
  const unread = useQuery({ queryKey: UNREAD_KEY, queryFn: governanceApi.unreadCount, refetchInterval: INBOX_POLL_MS })

  return (
    <Card title="메시지와 알림">
      <Tabs
        activeKey={tab}
        onChange={(key) => setParams(key === 'messages' ? {} : { tab: key }, { replace: true })}
        destroyOnHidden
        items={[
          {
            key: 'messages',
            label: (
              <Badge count={unread.data?.messages ?? 0} size="small" offset={[8, -2]}>
                <span>
                  <MailOutlined /> 메시지
                </span>
              </Badge>
            ),
            children: <MessageTab />,
          },
          {
            key: 'notifications',
            label: (
              <Badge count={unread.data?.notifications ?? 0} size="small" offset={[8, -2]}>
                <span>
                  <NotificationOutlined /> 알림
                </span>
              </Badge>
            ),
            children: <NotificationTab />,
          },
        ]}
      />
    </Card>
  )
}
