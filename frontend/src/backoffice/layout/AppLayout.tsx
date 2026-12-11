import { AppstoreOutlined, BellOutlined, LogoutOutlined, MenuOutlined, RobotOutlined } from '@ant-design/icons'
import { ThemedLayout, useThemedLayoutContext } from '@refinedev/antd'
import { useBreadcrumb, useLogout } from '@refinedev/core'
import { useQuery } from '@tanstack/react-query'
import { Badge, Breadcrumb, Button, Drawer, Grid, Layout, Tooltip, Typography, theme } from 'antd'
import { useEffect } from 'react'
import { Link, Outlet, useNavigate } from 'react-router'
import { governanceApi } from '@/backoffice/api/governance'
import { ChatPanel } from '@/backoffice/components/chat/ChatPanel'
import { ApiError, usePermission } from '@/backoffice/platform'
import { boPath } from '@/backoffice/routes'
import { ChatDrawerProvider, useChatDrawer } from '@/backoffice/store/chatDrawer'
import { INBOX_POLL_MS, UNREAD_KEY } from '@/backoffice/views/inbox/InboxPage'
import { AppSider } from './AppSider'
import './layout.css'

function Title({ collapsed }: { collapsed: boolean }) {
  const { token } = theme.useToken()
  return (
    <Link to={boPath('/')} aria-label="대시보드로 가기" style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
      <RobotOutlined style={{ fontSize: 22, color: token.colorPrimary }} />
      {!collapsed && (
        <Typography.Title level={5} style={{ margin: 0, whiteSpace: 'nowrap' }}>
          AI 백오피스
        </Typography.Title>
      )}
    </Link>
  )
}

function InboxBell() {
  const navigate = useNavigate()
  const { mutate: logout } = useLogout()
  const unread = useQuery({ queryKey: UNREAD_KEY, queryFn: governanceApi.unreadCount, refetchInterval: INBOX_POLL_MS, retry: false })
  const signedOut = unread.error instanceof ApiError && unread.error.statusCode === 401

  useEffect(() => {
    if (signedOut) logout()
  }, [signedOut, logout])

  const total = unread.data?.total ?? 0
  const tab = total > 0 && (unread.data?.messages ?? 0) === 0 ? '?tab=notifications' : ''
  return (
    <Tooltip title={total > 0 ? `안 읽은 메시지 ${unread.data?.messages ?? 0}건, 알림 ${unread.data?.notifications ?? 0}건` : '메시지와 알림'}>
      <Badge count={total} overflowCount={99} size="small">
        <Button type="text" shape="circle" aria-label="메시지와 알림" icon={<BellOutlined style={{ fontSize: 18 }} />} onClick={() => navigate(`${boPath('/inbox')}${tab}`)} />
      </Badge>
    </Tooltip>
  )
}

function Header() {
  const { token } = theme.useToken()
  const { user } = usePermission()
  const { toggle } = useChatDrawer()
  const { mutate: logout } = useLogout()
  const navigate = useNavigate()
  const { setMobileSiderOpen } = useThemedLayoutContext()
  const screens = Grid.useBreakpoint()
  const mobile = screens.md === false
  return (
    <Layout.Header
      className="bo-header"
      style={{
        background: token.colorBgElevated,
        display: 'flex',
        alignItems: 'center',
        gap: mobile ? 8 : 12,
        padding: mobile ? '0 12px' : '0 24px',
        position: 'sticky',
        top: 0,
        zIndex: 10,
      }}
    >
      {mobile && <Button type="text" aria-label="메뉴 열기" icon={<MenuOutlined style={{ fontSize: 18 }} />} onClick={() => setMobileSiderOpen(true)} />}
      <div style={{ marginLeft: 'auto', display: 'flex', alignItems: 'center', gap: mobile ? 4 : 12, minWidth: 0 }}>
        <InboxBell />
        <Button icon={<AppstoreOutlined />} aria-label="콘텐츠 보기" onClick={() => navigate('/')}>
          {mobile ? null : '콘텐츠 보기'}
        </Button>
        <Button type="primary" icon={<RobotOutlined />} aria-label="AI 채팅" onClick={toggle}>
          {mobile ? null : 'AI 채팅'}
        </Button>
        <Tooltip title={mobile ? `${user?.name ?? ''} 로그아웃` : undefined}>
          <Button icon={mobile ? <LogoutOutlined /> : undefined} aria-label="로그아웃" onClick={() => logout()}>
            {mobile ? null : '로그아웃'}
          </Button>
        </Tooltip>
      </div>
    </Layout.Header>
  )
}

function ChatDrawer() {
  const { open, setOpen } = useChatDrawer()
  const screens = Grid.useBreakpoint()
  return (
    <Drawer
      title="AI 운영 도우미"
      placement="right"
      width={screens.sm === false ? '100%' : 460}
      open={open}
      mask={false}
      onClose={() => setOpen(false)}
      styles={{ body: { display: 'flex', flexDirection: 'column', paddingBottom: 12 } }}
    >
      <ChatPanel />
    </Drawer>
  )
}

const ACTION_LABELS: Record<string, string> = { Show: '상세', List: '목록', Edit: '수정', Create: '만들기' }

function PageBreadcrumb() {
  const { breadcrumbs } = useBreadcrumb()
  const labels = ['처음', '백오피스', ...breadcrumbs.map((crumb) => ACTION_LABELS[crumb.label] ?? crumb.label)]
  if (breadcrumbs.length === 0) labels.push('대시보드')
  return (
    <Breadcrumb
      style={{ marginBottom: 16 }}
      items={labels.map((label, index) => ({
        title: index === labels.length - 1 ? <Typography.Text strong>{label}</Typography.Text> : <Typography.Text type="secondary">{label}</Typography.Text>,
      }))}
    />
  )
}

export function AppLayout() {
  return (
    <ChatDrawerProvider>
      <ThemedLayout
        Header={Header}
        Title={Title}
        Sider={AppSider}
      >
        <PageBreadcrumb />
        <div className="bo-page">
          <Outlet />
        </div>
        <Typography.Paragraph type="secondary" style={{ marginTop: 24, fontSize: 12 }}>
          작품과 인물 정보는 <a href="https://www.themoviedb.org" target="_blank" rel="noreferrer">TMDB</a>에서 가져옵니다. 이 서비스는 TMDB API를 쓰지만 TMDB의 보증이나 인증을 받지 않았습니다.
        </Typography.Paragraph>
      </ThemedLayout>
      <ChatDrawer />
    </ChatDrawerProvider>
  )
}
