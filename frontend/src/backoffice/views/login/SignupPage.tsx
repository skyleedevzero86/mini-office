import { RobotOutlined } from '@ant-design/icons'
import { useMutation, useQuery } from '@tanstack/react-query'
import { Alert, Button, Card, Form, Input, Result, Select, Typography } from 'antd'
import { Link } from 'react-router'
import { authApi } from '@/backoffice/api/auth'
import type { SignupCommand } from '@/backoffice/api/types'
import { errorMessage } from '@/backoffice/platform'
import { boPath } from '@/backoffice/routes'

interface SignupForm extends SignupCommand {
  passwordConfirm: string
}

const POSITIONS = ['사원', '주임', '대리', '과장', '차장', '부장', '팀장']

export function SignupPage() {
  const teams = useQuery({ queryKey: ['auth', 'teams'], queryFn: authApi.teams, staleTime: 300_000 })
  const signup = useMutation({ mutationFn: (command: SignupCommand) => authApi.signup(command) })

  if (signup.isSuccess) {
    return (
      <div style={{ minHeight: '100vh', display: 'grid', placeItems: 'center', padding: 16 }}>
        <Card style={{ width: '100%', maxWidth: 440 }}>
          <Result
            status="success"
            title="가입 신청을 받았습니다"
            subTitle="관리자가 승인하면 로그인할 수 있습니다. 역할과 담당 채널도 관리자가 넣어 줍니다."
            extra={
              <Link to={boPath('/login')}>
                <Button type="primary">로그인 화면으로</Button>
              </Link>
            }
          />
        </Card>
      </div>
    )
  }

  return (
    <div style={{ minHeight: '100vh', display: 'grid', placeItems: 'center', padding: 16 }}>
      <Card style={{ width: '100%', maxWidth: 440 }}>
        <Typography.Title level={4} style={{ marginTop: 0 }}>
          <RobotOutlined /> 회원가입
        </Typography.Title>
        <Typography.Paragraph type="secondary">가입하면 승인 대기로 들어가고 관리자가 승인해야 로그인할 수 있습니다.</Typography.Paragraph>
        {signup.error && <Alert type="error" message={errorMessage(signup.error)} style={{ marginBottom: 16 }} />}
        {teams.error && <Alert type="warning" message={`팀 목록을 불러오지 못했습니다. ${errorMessage(teams.error)}`} style={{ marginBottom: 16 }} />}
        <Form<SignupForm>
          layout="vertical"
          requiredMark={false}
          onFinish={(v) =>
            signup.mutate({
              email: v.email,
              password: v.password,
              name: v.name,
              employeeNo: v.employeeNo,
              phone: v.phone,
              position: v.position,
              teamId: v.teamId,
            })
          }
        >
          <Form.Item name="email" label="이메일" rules={[{ required: true, type: 'email', message: '이메일을 적어 주세요.' }]}>
            <Input autoComplete="username" autoFocus />
          </Form.Item>
          <Form.Item
            name="password"
            label="비밀번호"
            extra="8자 이상, 글자와 숫자를 함께 넣어 주세요."
            rules={[
              { required: true, message: '비밀번호를 적어 주세요.' },
              { min: 8, message: '8자 이상 적어 주세요.' },
              { pattern: /^(?=.*\p{L})(?=.*\d).+$/u, message: '글자와 숫자를 함께 넣어 주세요.' },
            ]}
          >
            <Input.Password autoComplete="new-password" />
          </Form.Item>
          <Form.Item
            name="passwordConfirm"
            label="비밀번호 확인"
            dependencies={['password']}
            rules={[
              { required: true, message: '비밀번호를 한 번 더 적어 주세요.' },
              ({ getFieldValue }) => ({
                validator: (_, value) =>
                  !value || getFieldValue('password') === value ? Promise.resolve() : Promise.reject(new Error('비밀번호가 서로 다릅니다.')),
              }),
            ]}
          >
            <Input.Password autoComplete="new-password" />
          </Form.Item>
          <Form.Item name="name" label="이름" rules={[{ required: true, whitespace: true, max: 100, message: '이름을 적어 주세요.' }]}>
            <Input autoComplete="name" />
          </Form.Item>
          <Form.Item name="employeeNo" label="사원번호" rules={[{ required: true, whitespace: true, max: 30, message: '사원번호를 적어 주세요.' }]}>
            <Input />
          </Form.Item>
          <Form.Item
            name="phone"
            label="연락처"
            rules={[
              { required: true, message: '연락처를 적어 주세요.' },
              { pattern: /^[0-9-]{8,20}$/, message: '숫자와 - 만 써서 8자 이상 적어 주세요.' },
            ]}
          >
            <Input autoComplete="tel" placeholder="010-1234-5678" />
          </Form.Item>
          <Form.Item name="position" label="직급" rules={[{ required: true, message: '직급을 골라 주세요.' }]}>
            <Select options={POSITIONS.map((p) => ({ value: p, label: p }))} />
          </Form.Item>
          <Form.Item name="teamId" label="팀" rules={[{ required: true, message: '팀을 골라 주세요.' }]}>
            <Select loading={teams.isLoading} options={(teams.data ?? []).map((t) => ({ value: t.id, label: t.name }))} />
          </Form.Item>
          <Button type="primary" htmlType="submit" block loading={signup.isPending}>
            가입 신청
          </Button>
        </Form>
        <Typography.Paragraph style={{ marginTop: 16, marginBottom: 0, textAlign: 'center' }}>
          이미 계정이 있으면 <Link to={boPath('/login')}>로그인</Link>
        </Typography.Paragraph>
      </Card>
    </div>
  )
}
