import { lazy, Suspense } from 'react'
import { BrowserRouter, Route, Routes } from 'react-router'
import { Layout } from './components/Layout'
import { DashboardPage } from './pages/DashboardPage'
import { MigrationPage } from './pages/MigrationPage'
import { MigrationRunPage } from './pages/MigrationRunPage'
import { MonitoringPage } from './pages/MonitoringPage'
import { NotFoundPage } from './pages/NotFoundPage'
import { StatisticsPage } from './pages/StatisticsPage'
import { TitleDetailPage } from './pages/TitleDetailPage'
import { NoticeListPage } from './pages/NoticeListPage'
import { PersonPage } from './pages/PersonPage'
import { DuplicateTitlePage } from '@/pages/DuplicateTitlePage'
import { PersonReviewPage } from '@/pages/PersonReviewPage'
import { RelationCandidatePage } from '@/pages/RelationCandidatePage'
import { TmdbTitlePage } from './pages/TmdbTitlePage'
import { TitleListPage } from './pages/TitleListPage'

const BackofficeApp = lazy(() => import('./backoffice/BackofficeApp'))

export function App() {
  return (
    <BrowserRouter>
      <Routes>
        <Route path="bo/*" element={<Suspense fallback={null}><BackofficeApp /></Suspense>} />
        <Route element={<Layout />}>
          <Route index element={<DashboardPage />} />
          <Route path="notices" element={<NoticeListPage />} />
          <Route path="titles" element={<TitleListPage />} />
          <Route path="titles/:titleId" element={<TitleDetailPage />} />
          <Route path="explore/:kind/:tmdbId" element={<TmdbTitlePage />} />
          <Route path="people/:tmdbId" element={<PersonPage />} />
          <Route path="person-review" element={<PersonReviewPage />} />
          <Route path="duplicates" element={<DuplicateTitlePage />} />
          <Route path="relations" element={<RelationCandidatePage />} />
          <Route path="statistics" element={<StatisticsPage />} />
          <Route path="monitoring" element={<MonitoringPage />} />
          <Route path="migration" element={<MigrationPage />} />
          <Route path="migration/:runId" element={<MigrationRunPage />} />
          <Route path="*" element={<NotFoundPage />} />
        </Route>
      </Routes>
    </BrowserRouter>
  )
}
