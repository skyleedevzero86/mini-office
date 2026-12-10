import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Alert, App, Button, Card, Form, Input, InputNumber, Modal, Select, Space, Switch, Table, Tag, Typography } from 'antd'
import { useState } from 'react'
import { governanceApi } from '@/backoffice/api/governance'
import type { RiskLevel, ToolPolicy, ToolPolicyCommand } from '@/backoffice/api/types'
import { includesKeyword, LIST_SCROLL, localPagination } from '@/backoffice/components/listTable'
import { StatusTag } from '@/backoffice/components/StatusTag'
import { errorMessage, usePermission } from '@/backoffice/platform'
import { label, riskColor, riskLabel, toolLabel } from '@/backoffice/utils/labels'
import { fmtDateTime } from '@/backoffice/utils/time'

const PERMISSIONS = [
  'content:read', 'content:write', 'schedule:read', 'schedule:draft', 'schedule:publish',
  'issue:read', 'issue:write', 'exposure:write', 'approval:decide', 'audit:read', 'policy:write',
]
const RISKS: RiskLevel[] = ['READ', 'WRITE_LOW', 'WRITE_HIGH']

function EditModal({ policy, onClose }: { readonly policy: ToolPolicy; readonly onClose: () => void }) {
  const { message } = App.useApp()
  const queryClient = useQueryClient()
  const [form] = Form.useForm<ToolPolicyCommand>()
  const risk = Form.useWatch('riskLevel', form)
  const save = useMutation({
    mutationFn: (command: ToolPolicyCommand) => governanceApi.updateToolPolicy(policy.toolName, command),
    onSuccess: () => {
      message.success('정책을 바꿨습니다. 잠시 뒤부터 새 정책이 적용됩니다.')
      void queryClient.invalidateQueries({ queryKey: ['tool-policies'] })
      onClose()
    },
    onError: (e) => message.error(errorMessage(e)),
  })

  return (
    <Modal
      open
      title={`AI 할 일 정책 · ${policy.toolName}`}
      okText="저장"
      cancelText="닫기"
      confirmLoading={save.isPending}
      onCancel={onClose}
      onOk={() => form.validateFields().then((v) => save.mutate(v))}
      destroyOnHidden
    >
      <Form<ToolPolicyCommand>
        form={form}
        layout="vertical"
        initialValues={{
          riskLevel: policy.riskLevel,
          requiredPermission: policy.requiredPermission,
          enabled: policy.enabled,
          approvalTtlMinutes: policy.approvalTtlMinutes,
        }}
      >
        <Form.Item name="enabled" label="사용" valuePropName="checked">
          <Switch />
        </Form.Item>
        <Form.Item name="riskLevel" label="위험 등급" extra="승인 뒤 바꿈으로 두면 바로 하지 않고 승인을 먼저 받습니다.">
          <Select options={RISKS.map((r) => ({ value: r, label: riskLabel[r] }))} />
        </Form.Item>
        <Form.Item name="requiredPermission" label="필요 권한">
          <Select options={PERMISSIONS.map((p) => ({ value: p, label: p }))} />
        </Form.Item>
        <Form.Item
          name="approvalTtlMinutes"
          label="승인 유효 시간 분"
          rules={[{ required: true }]}
          extra={risk === 'WRITE_HIGH' ? '이 시간 안에 결정하지 않으면 만료됩니다.' : '승인이 필요 없는 등급이라 쓰지 않습니다.'}
        >
          <InputNumber min={0} max={10080} style={{ width: '100%' }} />
        </Form.Item>
      </Form>
    </Modal>
  )
}

export function ToolPolicyPage() {
  const { can } = usePermission()
  const canWrite = can('policy:write')
  const [editing, setEditing] = useState<ToolPolicy | null>(null)
  const [keyword, setKeyword] = useState('')
  const policies = useQuery({ queryKey: ['tool-policies'], queryFn: governanceApi.toolPolicies })
  const rows = (policies.data ?? []).filter((p) => includesKeyword(keyword, p.toolName, toolLabel[p.toolName], p.domain, p.requiredPermission))

  return (
    <Card title="AI 할 일 정책">
      <Space direction="vertical" style={{ width: '100%' }}>
        <Typography.Text type="secondary">
          AI 도우미가 하는 일마다 위험 등급, 필요한 권한, 승인이 살아 있는 시간을 정합니다. 승인과 반려는 AI 도우미에게 맡기지 않습니다.
        </Typography.Text>
        {policies.error && <Alert type="error" message={errorMessage(policies.error)} />}
        <Input.Search allowClear placeholder="할 일 이름, 영역, 권한으로 찾기" style={{ width: 260 }} onSearch={(v) => setKeyword(v)} />
        <Table<ToolPolicy>
          rowKey="toolName"
          size="small"
          loading={policies.isLoading}
          dataSource={rows}
          scroll={LIST_SCROLL}
          pagination={localPagination}
          columns={[
            { title: '영역', dataIndex: 'domain', width: 100, filters: [...new Set((policies.data ?? []).map((p) => p.domain))].map((d) => ({ text: d, value: d })), onFilter: (v, r) => r.domain === v },
            {
              title: '할 일',
              dataIndex: 'toolName',
              render: (v: string) => (
                <Space direction="vertical" size={0}>
                  {label(toolLabel, v)}
                  <Typography.Text type="secondary" code>
                    {v}
                  </Typography.Text>
                </Space>
              ),
            },
            { title: '위험', dataIndex: 'riskLevel', width: 110, render: (v: string) => <StatusTag value={v} labels={riskLabel} colors={riskColor} /> },
            { title: '필요 권한', dataIndex: 'requiredPermission', width: 150, render: (v: string) => <code>{v}</code> },
            { title: '승인 유효', dataIndex: 'approvalTtlMinutes', width: 100, render: (v: number, r) => (r.riskLevel === 'WRITE_HIGH' ? `${v}분` : '-') },
            { title: '사용', dataIndex: 'enabled', width: 80, render: (v: boolean) => (v ? <Tag color="green">켜짐</Tag> : <Tag>꺼짐</Tag>) },
            { title: '바뀐 일시', dataIndex: 'updatedAt', width: 150, render: (v: string) => fmtDateTime(v) },
            ...(canWrite
              ? [{ title: '', key: 'edit', width: 70, render: (_: unknown, r: ToolPolicy) => <Button size="small" onClick={() => setEditing(r)}>고치기</Button> }]
              : []),
          ]}
        />
      </Space>
      {editing && <EditModal policy={editing} onClose={() => setEditing(null)} />}
    </Card>
  )
}
