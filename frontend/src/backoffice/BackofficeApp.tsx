import '@ant-design/v5-patch-for-react-19'
import {
  AuditOutlined, BarChartOutlined, FundOutlined, KeyOutlined, NotificationOutlined, CheckSquareOutlined, DashboardOutlined, MailOutlined, TeamOutlined, ExclamationCircleOutlined, RobotOutlined, SafetyOutlined, ScheduleOutlined, VideoCameraOutlined,
} from '@ant-design/icons'
import { ErrorComponent, useNotificationProvider } from '@refinedev/antd'
import { Authenticated, Refine } from '@refinedev/core'
import routerProvider, { CatchAllNavigate, NavigateToResource } from '@refinedev/react-router'
import { QueryClient } from '@tanstack/react-query'
import { App as AntdApp, ConfigProvider } from 'antd'
import koKR from 'antd/locale/ko_KR'
import { Outlet, Route, Routes } from 'react-router'
import { ACCESS_RULES } from './accessRules'
import { AppLayout } from './layout/AppLayout'
import { ApiError, authProvider, createAccessControlProvider, gatewayDataProvider } from './platform'
import { boPath } from './routes'
import { ApprovalDetailPage } from './views/approvals/ApprovalDetailPage'
import { ApprovalListPage } from './views/approvals/ApprovalListPage'
import { AuditLogPage } from './views/audit/AuditLogPage'
import { AutomationPage } from './views/automation/AutomationPage'
import { ContentDetailPage } from './views/content/ContentDetailPage'
import { ContentListPage } from './views/content/ContentListPage'
import { DashboardPage } from './views/dashboard/DashboardPage'
import { InboxPage } from './views/inbox/InboxPage'
import { IssueDetailPage } from './views/issues/IssueDetailPage'
import { IssueListPage } from './views/issues/IssueListPage'
import { LoginPage } from './views/login/LoginPage'
import { SignupPage } from './views/login/SignupPage'
import { MemberPage } from './views/members/MemberPage'
import { ToolPolicyPage } from './views/policies/ToolPolicyPage'
import { SchedulePage } from './views/schedule/SchedulePage'
import { StatisticsPage } from './views/statistics/StatisticsPage'
import { MonitoringPage } from './views/monitoring/MonitoringPage'
import { OperatorTokenPage } from './views/tokens/OperatorTokenPage'
import { NoticePage } from './views/notices/NoticePage'

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: (count, error) => !(error instanceof ApiError && error.statusCode > 0 && error.statusCode < 500) && count < 1,
      refetchOnWindowFocus: false,
      staleTime: 10_000,
    },
  },
})

const accessControlProvider = createAccessControlProvider(ACCESS_RULES)

const resources = [
  { name: 'dashboard', list: boPath('/'), meta: { label: '대시보드', icon: <DashboardOutlined /> } },
  { name: 'notices', list: boPath('/notices'), meta: { label: '공지사항', icon: <NotificationOutlined /> } },
  { name: 'members', list: boPath('/members'), meta: { label: '회원 관리', icon: <TeamOutlined /> } },
  { name: 'operator-tokens', list: boPath('/operator-tokens'), meta: { label: '운영 열쇠', icon: <KeyOutlined /> } },
  { name: 'inbox', list: boPath('/inbox'), meta: { label: '메시지와 알림', icon: <MailOutlined /> } },
  { name: 'contents', list: boPath('/contents'), show: boPath('/contents/:id'), meta: { label: '콘텐츠', icon: <VideoCameraOutlined /> } },
  { name: 'statistics', list: boPath('/statistics'), meta: { label: '콘텐츠 통계', icon: <BarChartOutlined /> } },
  { name: 'monitoring', list: boPath('/monitoring'), meta: { label: '모니터링', icon: <FundOutlined /> } },
  { name: 'schedule', list: boPath('/schedule'), meta: { label: '편성표', icon: <ScheduleOutlined /> } },
  { name: 'issues', list: boPath('/issues'), show: boPath('/issues/:id'), meta: { label: '이슈', icon: <ExclamationCircleOutlined /> } },
  { name: 'approvals', list: boPath('/approvals'), show: boPath('/approvals/:id'), meta: { label: '승인함', icon: <CheckSquareOutlined /> } },
  { name: 'audit', list: boPath('/audit'), meta: { label: '작업 기록', icon: <AuditOutlined /> } },
  { name: 'automation', list: boPath('/automation'), meta: { label: '자동화 후보', icon: <RobotOutlined /> } },
  { name: 'policies', list: boPath('/policies'), meta: { label: 'AI 할 일 정책', icon: <SafetyOutlined /> } },
]

export default function BackofficeApp() {
  return (
    <ConfigProvider locale={koKR} theme={{ token: { colorTextDescription: 'rgba(0, 0, 0, 0.65)', colorTextTertiary: 'rgba(0, 0, 0, 0.65)' } }}>
      <AntdApp>
        <Refine
          routerProvider={routerProvider}
          dataProvider={gatewayDataProvider('/api')}
          authProvider={authProvider}
          accessControlProvider={accessControlProvider}
          notificationProvider={useNotificationProvider}
          resources={resources}
          options={{ disableTelemetry: true, syncWithLocation: false, reactQuery: { clientConfig: queryClient } }}
        >
          <Routes>
            <Route
              element={
                <Authenticated key="bo-protected" fallback={<CatchAllNavigate to={boPath('/login')} />}>
                  <AppLayout />
                </Authenticated>
              }
            >
              <Route index element={<DashboardPage />} />
              <Route path="contents" element={<ContentListPage />} />
              <Route path="contents/:id" element={<ContentDetailPage />} />
              <Route path="statistics" element={<StatisticsPage />} />
              <Route path="monitoring" element={<MonitoringPage />} />
              <Route path="schedule" element={<SchedulePage />} />
              <Route path="issues" element={<IssueListPage />} />
              <Route path="issues/:id" element={<IssueDetailPage />} />
              <Route path="approvals" element={<ApprovalListPage />} />
              <Route path="approvals/:id" element={<ApprovalDetailPage />} />
              <Route path="audit" element={<AuditLogPage />} />
              <Route path="automation" element={<AutomationPage />} />
              <Route path="policies" element={<ToolPolicyPage />} />
              <Route path="notices" element={<NoticePage />} />
              <Route path="members" element={<MemberPage />} />
              <Route path="operator-tokens" element={<OperatorTokenPage />} />
              <Route path="inbox" element={<InboxPage />} />
              <Route path="*" element={<ErrorComponent />} />
            </Route>
            <Route
              element={
                <Authenticated key="bo-public" fallback={<Outlet />}>
                  <NavigateToResource resource="dashboard" />
                </Authenticated>
              }
            >
              <Route path="login" element={<LoginPage />} />
              <Route path="signup" element={<SignupPage />} />
            </Route>
          </Routes>
        </Refine>
      </AntdApp>
    </ConfigProvider>
  )
}
