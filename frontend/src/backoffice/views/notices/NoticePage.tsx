import { DeleteOutlined, PaperClipOutlined, PlusOutlined, PushpinFilled, PushpinOutlined, UploadOutlined } from '@ant-design/icons'
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, App, Button, Card, Form, Input, List, Modal, Popconfirm, Radio, Segmented, Space, Table, Tag, Tooltip, Typography, Upload } from 'antd'
import { useState } from 'react'
import { operationApi } from '@/backoffice/api/operation'
import type { Notice, NoticeAttachment, NoticeAudience, NoticeCommand } from '@/backoffice/api/types'
import { LIST_PAGE_SIZE, LIST_SCROLL, listPagination } from '@/backoffice/components/listTable'
import { errorMessage, usePermission } from '@/backoffice/platform'
import { fmtDateTime } from '@/backoffice/utils/time'

type View = 'ALL_NOTICES' | NoticeAudience

const AUDIENCE: Record<NoticeAudience, { label: string; color: string }> = {
  BACKOFFICE: { label: '백오피스만', color: 'blue' },
  ALL: { label: 'content-meta 화면까지', color: 'purple' },
}

function NoticeForm({ notice, onClose, onSaved }: { notice: Notice | null; onClose: () => void; onSaved: () => void }) {
  const [form] = Form.useForm<NoticeCommand>()
  const save = useMutation({
    mutationFn: (command: NoticeCommand) => (notice ? operationApi.updateNotice(notice.id, command) : operationApi.createNotice(command)),
    onSuccess: onSaved,
  })
  return (
    <Modal open width={720} title={notice ? '공지 고치기' : '공지 쓰기'} okText={notice ? '저장' : '올리기'} cancelText="닫기"
      onCancel={onClose} onOk={() => form.submit()} confirmLoading={save.isPending}>
      {save.error && <Alert type="error" message={errorMessage(save.error)} style={{ marginBottom: 12 }} />}
      <Form form={form} layout="vertical" initialValues={notice ?? { audience: 'BACKOFFICE' }} onFinish={(v) => save.mutate(v)}>
        <Form.Item name="title" label="제목" rules={[{ required: true, whitespace: true, message: '제목을 적어 주세요' }]}>
          <Input maxLength={200} showCount />
        </Form.Item>
        <Form.Item name="audience" label="보이는 곳">
          <Radio.Group options={[{ value: 'BACKOFFICE', label: '백오피스에만' }, { value: 'ALL', label: 'content-meta 화면까지' }]} />
        </Form.Item>
        <Form.Item name="body" label="본문" rules={[{ required: true, whitespace: true, message: '본문을 적어 주세요' }]}>
          <Input.TextArea rows={10} maxLength={10000} showCount />
        </Form.Item>
      </Form>
    </Modal>
  )
}

function sizeText(bytes: number): string {
  if (bytes < 1024) return `${bytes}바이트`
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)}킬로바이트`
  return `${(bytes / 1024 / 1024).toFixed(1)}메가바이트`
}

function NoticeFiles({ noticeId, canWrite }: { noticeId: number; canWrite: boolean }) {
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const files = useQuery({ queryKey: ['notice-files', noticeId], queryFn: () => operationApi.noticeAttachments(noticeId) })
  const refresh = () => void queryClient.invalidateQueries({ queryKey: ['notice-files', noticeId] })
  const upload = useMutation({
    mutationFn: (file: File) => operationApi.uploadNoticeAttachment(noticeId, file),
    onSuccess: () => {
      message.success('파일을 올렸습니다.')
      refresh()
    },
    onError: (e) => message.error(errorMessage(e)),
  })
  const remove = useMutation({
    mutationFn: (attachmentId: number) => operationApi.deleteNoticeAttachment(noticeId, attachmentId),
    onSuccess: () => {
      message.success('파일을 지웠습니다.')
      refresh()
    },
    onError: (e) => message.error(errorMessage(e)),
  })
  return (
    <Space direction="vertical" style={{ width: '100%' }}>
      <Space>
        <Typography.Text strong><PaperClipOutlined /> 첨부 파일</Typography.Text>
        {canWrite && (
          <Upload
            showUploadList={false}
            beforeUpload={(file) => {
              upload.mutate(file)
              return false
            }}
          >
            <Button size="small" icon={<UploadOutlined />} loading={upload.isPending}>파일 올리기</Button>
          </Upload>
        )}
      </Space>
      {files.error && <Alert type="error" message={errorMessage(files.error)} />}
      <List<NoticeAttachment>
        size="small"
        loading={files.isLoading}
        dataSource={files.data ?? []}
        locale={{ emptyText: '첨부 파일이 없습니다' }}
        renderItem={(f) => (
          <List.Item
            actions={canWrite ? [
              <Popconfirm key="delete" title="이 파일을 지울까요?" okText="지우기" cancelText="취소" onConfirm={() => remove.mutate(f.id)}>
                <Button size="small" type="text" danger icon={<DeleteOutlined />} aria-label={`${f.fileName} 지우기`} />
              </Popconfirm>,
            ] : []}
          >
            {f.downloadUrl ? <a href={f.downloadUrl} target="_blank" rel="noreferrer">{f.fileName}</a> : f.fileName}
            <Typography.Text type="secondary" style={{ marginLeft: 8 }}>{sizeText(f.sizeBytes)}</Typography.Text>
          </List.Item>
        )}
      />
    </Space>
  )
}

function NoticeDetail({ notice, canWrite, onClose, onEdit, onDelete }: {
  notice: Notice
  canWrite: boolean
  onClose: () => void
  onEdit: () => void
  onDelete: () => void
}) {
  return (
    <Modal open width={720} title={notice.title} onCancel={onClose} footer={
      <Space>
        {canWrite && <Button onClick={onEdit}>고치기</Button>}
        {canWrite && (
          <Popconfirm title="이 공지를 지울까요?" description="지우면 목록에서 사라집니다." okText="지우기" cancelText="취소" onConfirm={onDelete}>
            <Button danger>지우기</Button>
          </Popconfirm>
        )}
        <Button type="primary" onClick={onClose}>닫기</Button>
      </Space>
    }>
      <Space direction="vertical" style={{ width: '100%' }}>
        <Space wrap>
          <Tag color={AUDIENCE[notice.audience].color}>{AUDIENCE[notice.audience].label}</Tag>
          <Typography.Text type="secondary">{notice.authorName} · {fmtDateTime(notice.createdAt)}{notice.updatedAt !== notice.createdAt ? ` · 고침 ${fmtDateTime(notice.updatedAt)}` : ''}</Typography.Text>
        </Space>
        <Typography.Paragraph style={{ whiteSpace: 'pre-wrap', marginTop: 8 }}>{notice.body}</Typography.Paragraph>
        <NoticeFiles noticeId={notice.id} canWrite={canWrite} />
      </Space>
    </Modal>
  )
}

export function NoticePage() {
  const { message } = App.useApp()
  const { can } = usePermission()
  const canWrite = can('policy:write')
  const queryClient = useQueryClient()
  const [view, setView] = useState<View>('ALL_NOTICES')
  const [keyword, setKeyword] = useState('')
  const [page, setPage] = useState(1)
  const [opened, setOpened] = useState<Notice | null>(null)
  const [editing, setEditing] = useState<Notice | 'new' | null>(null)

  const list = useQuery({
    queryKey: ['notices', view, keyword, page],
    queryFn: () => operationApi.notices({
      audience: view === 'ALL_NOTICES' ? undefined : view,
      q: keyword || undefined,
      _start: (page - 1) * LIST_PAGE_SIZE,
      _end: page * LIST_PAGE_SIZE,
    }),
    placeholderData: keepPreviousData,
  })
  const refresh = () => void queryClient.invalidateQueries({ queryKey: ['notices'] })
  const remove = useMutation({
    mutationFn: operationApi.deleteNotice,
    onSuccess: () => {
      message.success('공지를 지웠습니다.')
      setOpened(null)
      refresh()
    },
    onError: (e) => message.error(errorMessage(e)),
  })

  const pin = useMutation({
    mutationFn: ({ id, pinned }: { id: number; pinned: boolean }) => operationApi.pinNotice(id, pinned),
    onSuccess: (n) => {
      message.success(n.pinned ? '맨 위에 고정했습니다.' : '고정을 풀었습니다.')
      refresh()
    },
    onError: (e) => message.error(errorMessage(e)),
  })

  return (
    <Card title="공지사항" extra={canWrite && <Button type="primary" icon={<PlusOutlined />} onClick={() => setEditing('new')}>공지 쓰기</Button>}>
      <Space direction="vertical" style={{ width: '100%' }}>
        {list.error && <Alert type="error" message={errorMessage(list.error)} />}
        <Space wrap>
          <Segmented<View>
            value={view}
            onChange={(v) => {
              setView(v)
              setPage(1)
            }}
            options={[
              { value: 'ALL_NOTICES', label: '전체' },
              { value: 'BACKOFFICE', label: '백오피스만' },
              { value: 'ALL', label: 'content-meta 화면까지' },
            ]}
          />
          <Input.Search
            allowClear
            placeholder="제목, 본문 검색"
            style={{ width: 280 }}
            onSearch={(v) => {
              setKeyword(v.trim())
              setPage(1)
            }}
          />
        </Space>
        <Table<Notice>
          rowKey="id"
          size="small"
          loading={list.isFetching}
          dataSource={list.data?.data ?? []}
          scroll={LIST_SCROLL}
          pagination={listPagination(page, list.data?.total ?? 0, setPage)}
          locale={{ emptyText: '공지가 없습니다' }}
          onRow={(row) => ({ onClick: () => setOpened(row), style: { cursor: 'pointer' } })}
          columns={[
            { title: '번호', dataIndex: 'id', width: 80 },
            {
              title: '제목',
              dataIndex: 'title',
              ellipsis: true,
              render: (v: string, r) => (r.pinned ? <Typography.Text strong><PushpinFilled style={{ color: '#1677ff', marginRight: 6 }} />{v}</Typography.Text> : v),
            },
            { title: '보이는 곳', dataIndex: 'audience', width: 170, render: (v: NoticeAudience) => <Tag color={AUDIENCE[v].color}>{AUDIENCE[v].label}</Tag> },
            { title: '쓴 사람', dataIndex: 'authorName', width: 120, ellipsis: true },
            { title: '쓴 일시', dataIndex: 'createdAt', width: 170, render: (v: string) => fmtDateTime(v) },
            ...(canWrite
              ? [{
                  title: '고정',
                  key: 'pin',
                  width: 70,
                  render: (_: unknown, r: Notice) => (
                    <Tooltip title={r.pinned ? '고정 풀기' : '맨 위에 고정. 세 개까지'}>
                      <Button
                        size="small"
                        type={r.pinned ? 'primary' : 'default'}
                        icon={r.pinned ? <PushpinFilled /> : <PushpinOutlined />}
                        aria-label={r.pinned ? '고정 풀기' : '맨 위에 고정'}
                        loading={pin.isPending && pin.variables?.id === r.id}
                        onClick={(e) => {
                          e.stopPropagation()
                          pin.mutate({ id: r.id, pinned: !r.pinned })
                        }}
                      />
                    </Tooltip>
                  ),
                }]
              : []),
          ]}
        />
      </Space>
      {opened && (
        <NoticeDetail
          notice={opened}
          canWrite={canWrite}
          onClose={() => setOpened(null)}
          onEdit={() => {
            setEditing(opened)
            setOpened(null)
          }}
          onDelete={() => remove.mutate(opened.id)}
        />
      )}
      {editing && (
        <NoticeForm
          notice={editing === 'new' ? null : editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            message.success(editing === 'new' ? '공지를 올렸습니다.' : '공지를 고쳤습니다.')
            setEditing(null)
            refresh()
          }}
        />
      )}
    </Card>
  )
}
