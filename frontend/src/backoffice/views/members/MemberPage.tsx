import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, App, Button, Card, Form, Input, Modal, Popconfirm, Segmented, Select, Space, Table, Tag, Typography } from 'antd'
import { useMemo, useState } from 'react'
import { authApi, type MemberAction } from '@/backoffice/api/auth'
import type { UserStatus, UserView } from '@/backoffice/api/types'
import { includesKeyword, LIST_SCROLL, localPagination } from '@/backoffice/components/listTable'
import { StatusTag } from '@/backoffice/components/StatusTag'
import { errorMessage, usePermission } from '@/backoffice/platform'
import { userStatusColor, userStatusLabel } from '@/backoffice/utils/labels'
import { fmtDateTime } from '@/backoffice/utils/time'

const CHANNELS = ['TVN', 'OCN', 'JTBC', 'MNET']
const FILTERS: { value: UserStatus | 'ALL'; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'PENDING', label: '승인 대기' },
  { value: 'ACTIVE', label: '사용 중' },
  { value: 'SUSPENDED', label: '정지' },
  { value: 'WITHDRAWN', label: '탈퇴' },
]

const ACTION_TEXT: Record<MemberAction, { button: string; confirm: string; done: string }> = {
  approve: { button: '승인', confirm: '가입을 승인할까요?', done: '가입을 승인했습니다. 역할과 담당 채널을 넣어 주세요.' },
  suspend: { button: '정지', confirm: '정지하면 바로 로그아웃됩니다. 정지할까요?', done: '정지했습니다.' },
  reactivate: { button: '정지 풀기', confirm: '다시 쓸 수 있게 할까요?', done: '정지를 풀었습니다.' },
  withdraw: { button: '탈퇴 처리', confirm: '탈퇴 처리하면 역할과 담당 채널이 지워지고 되돌릴 수 없습니다. 진행할까요?', done: '탈퇴 처리했습니다.' },
}

function actionsFor(status: UserStatus): MemberAction[] {
  if (status === 'PENDING') return ['approve', 'withdraw']
  if (status === 'ACTIVE') return ['suspend', 'withdraw']
  if (status === 'SUSPENDED' || status === 'LOCKED') return ['reactivate', 'withdraw']
  return []
}

interface AuthorityForm {
  roles: string[]
  channels: string[]
}

function AuthorityModal({ user, onClose }: { readonly user: UserView; readonly onClose: () => void }) {
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const roles = useQuery({ queryKey: ['auth', 'roles'], queryFn: authApi.roles, staleTime: 300_000 })
  const [form] = Form.useForm<AuthorityForm>()
  const save = useMutation({
    mutationFn: async (v: AuthorityForm) => {
      await authApi.setRoles(user.id, v.roles)
      await authApi.setScopes(user.id, v.channels)
    },
    onSuccess: () => {
      message.success('역할과 담당 채널을 바꿨습니다. 그 사용자는 다시 로그인해야 새 권한을 받습니다.')
      void queryClient.invalidateQueries({ queryKey: ['auth', 'users'] })
      onClose()
    },
    onError: (e) => message.error(errorMessage(e)),
  })

  return (
    <Modal
      open
      title={`역할과 담당 채널 · ${user.name}`}
      okText="저장"
      cancelText="닫기"
      confirmLoading={save.isPending}
      onCancel={onClose}
      onOk={() => form.validateFields().then((v) => save.mutate(v))}
      destroyOnHidden
    >
      <Form<AuthorityForm> form={form} layout="vertical" initialValues={{ roles: user.roles, channels: user.scopes }}>
        <Form.Item name="roles" label="역할">
          <Select
            mode="multiple"
            loading={roles.isLoading}
            options={(roles.data ?? []).map((r) => ({ value: r.code, label: `${r.name} ${r.code}` }))}
          />
        </Form.Item>
        <Form.Item name="channels" label="담당 채널" extra="편성과 승인은 담당 채널 안에서만 할 수 있습니다.">
          <Select mode="multiple" options={CHANNELS.map((c) => ({ value: c, label: c }))} />
        </Form.Item>
      </Form>
    </Modal>
  )
}

export function MemberPage() {
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const { isMe } = usePermission()
  const [filter, setFilter] = useState<UserStatus | 'ALL'>('PENDING')
  const [editing, setEditing] = useState<UserView | null>(null)
  const [keyword, setKeyword] = useState('')
  const users = useQuery({ queryKey: ['auth', 'users'], queryFn: authApi.users })
  const change = useMutation({
    mutationFn: ({ id, action }: { id: number; action: MemberAction }) => authApi.changeMember(id, action),
    onSuccess: (_, { action }) => {
      message.success(ACTION_TEXT[action].done)
      void queryClient.invalidateQueries({ queryKey: ['auth', 'users'] })
    },
    onError: (e) => message.error(errorMessage(e)),
  })

  const rows = useMemo(() => {
    const all = (users.data ?? []).filter((u) => includesKeyword(keyword, u.name, u.email, u.employeeNo))
    if (filter === 'ALL') return all
    if (filter === 'SUSPENDED') return all.filter((u) => u.status === 'SUSPENDED' || u.status === 'LOCKED')
    return all.filter((u) => u.status === filter)
  }, [users.data, filter, keyword])
  const pendingCount = (users.data ?? []).filter((u) => u.status === 'PENDING').length

  return (
    <Card title="회원 관리">
      <Space direction="vertical" style={{ width: '100%' }}>
        <Typography.Text type="secondary">
          가입 신청을 승인하고 역할과 담당 채널을 넣어 줍니다. 정지하거나 탈퇴 처리하면 그 사람은 바로 로그아웃됩니다.
        </Typography.Text>
        {users.error && <Alert type="error" message={errorMessage(users.error)} />}
        <Space wrap>
          <Segmented
            value={filter}
            onChange={(v) => setFilter(v as UserStatus | 'ALL')}
            options={FILTERS.map((f) => ({ value: f.value, label: f.value === 'PENDING' && pendingCount > 0 ? `${f.label} ${pendingCount}` : f.label }))}
          />
          <Input.Search allowClear placeholder="이름, 이메일, 사원번호 검색" style={{ width: 260 }} onSearch={(v) => setKeyword(v)} />
        </Space>
        <Table<UserView>
          rowKey="id"
          size="small"
          loading={users.isLoading}
          dataSource={rows}
          pagination={localPagination}
          scroll={{ ...LIST_SCROLL, x: 1100 }}
          columns={[
            { title: '이름', dataIndex: 'name', width: 110 },
            { title: '이메일', dataIndex: 'email', width: 200 },
            { title: '사원번호', dataIndex: 'employeeNo', width: 100, render: (v: string | null) => v ?? '-' },
            { title: '팀', dataIndex: 'team', width: 120, render: (v: string | null) => v ?? '-' },
            { title: '직급', dataIndex: 'position', width: 80, render: (v: string | null) => v ?? '-' },
            { title: '연락처', dataIndex: 'phone', width: 130, render: (v: string | null) => v ?? '-' },
            {
              title: '상태',
              dataIndex: 'status',
              width: 90,
              render: (v: UserStatus) => <StatusTag value={v} labels={userStatusLabel} colors={userStatusColor} />,
            },
            {
              title: '역할과 채널',
              key: 'authority',
              width: 200,
              render: (_, u) =>
                u.roles.length === 0 && u.scopes.length === 0 ? (
                  <Typography.Text type="secondary">없음</Typography.Text>
                ) : (
                  <Space size={[4, 4]} wrap>
                    {u.roles.map((r) => (
                      <Tag key={r} color="blue">{r}</Tag>
                    ))}
                    {u.scopes.map((c) => (
                      <Tag key={c}>{c}</Tag>
                    ))}
                  </Space>
                ),
            },
            { title: '가입 일시', dataIndex: 'createdAt', width: 140, render: (v: string | null) => fmtDateTime(v) },
            {
              title: '관리',
              key: 'actions',
              fixed: 'right',
              width: 230,
              render: (_, u) => {
                if (isMe(u.id)) return <Typography.Text type="secondary">내 계정</Typography.Text>
                return (
                  <Space size={4} wrap>
                    {u.status === 'ACTIVE' && (
                      <Button size="small" onClick={() => setEditing(u)}>
                        역할과 채널
                      </Button>
                    )}
                    {actionsFor(u.status).map((action) => (
                      <Popconfirm
                        key={action}
                        title={ACTION_TEXT[action].confirm}
                        okText={ACTION_TEXT[action].button}
                        cancelText="취소"
                        onConfirm={() => change.mutate({ id: u.id, action })}
                      >
                        <Button
                          size="small"
                          type={action === 'approve' ? 'primary' : 'default'}
                          danger={action === 'suspend' || action === 'withdraw'}
                          loading={change.isPending && change.variables?.id === u.id && change.variables.action === action}
                        >
                          {ACTION_TEXT[action].button}
                        </Button>
                      </Popconfirm>
                    ))}
                  </Space>
                )
              },
            },
          ]}
        />
      </Space>
      {editing && <AuthorityModal user={editing} onClose={() => setEditing(null)} />}
    </Card>
  )
}
