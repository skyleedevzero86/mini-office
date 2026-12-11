import { useEffect, useState } from 'react'
import { Link, NavLink, Outlet, useLocation } from 'react-router'
import { useSignedIn } from '@/lib/signedIn'
import { BO_BASE, boPath } from '@/backoffice/routes'

type NavItem = { to: string; label: string; end?: boolean; also?: string[] }

const nav: { group: string; items: NavItem[] }[] = [
  { group: '데이터 통합 관리', items: [
    { to: '/notices', label: '공지사항' },
    { to: '/', label: '대시보드', end: true },
    { to: '/monitoring', label: '모니터링' },
    { to: '/migration', label: '이관' },
    { to: '/statistics', label: '콘텐츠 통계' },
  ] },
  { group: '작품 관리', items: [
    { to: '/titles', label: '작품 목록', also: ['/explore'] },
    { to: '/duplicates', label: '중복일 수 있는 작품' },
  ] },
  { group: '인물 관리', items: [
    { to: '/person-review', label: '인물 검토', also: ['/people'] },
  ] },
  { group: '콘텐츠 관계 관리', items: [
    { to: '/relations', label: '등록 후보 작품' },
  ] },
]

const titles: Record<string, string> = {
  '/': '대시보드',
  '/titles': '작품 목록',
  '/statistics': '콘텐츠 통계',
  '/monitoring': '모니터링',
  '/migration': '이관',
  '/notices': '공지사항',
  '/person-review': '인물 검토',
  '/duplicates': '중복일 수 있는 작품',
  '/relations': '등록 후보 작품',
}

export function Layout() {
  const location = useLocation()
  const [menuOpen, setMenuOpen] = useState(false)
  const signedIn = useSignedIn()

  useEffect(() => {
    setMenuOpen(false)
  }, [location.pathname])


  const pageTitle = titles[location.pathname] ?? (location.pathname.startsWith('/titles/') || location.pathname.startsWith('/explore/') ? '작품 상세'
    : location.pathname.startsWith('/people/') ? '인물'
    : location.pathname.startsWith('/migration/') ? '이관 작업 상세' : '')
  const parentPath = location.pathname.startsWith('/titles/') || location.pathname.startsWith('/explore') ? '/titles' : location.pathname.startsWith('/people/') ? '/person-review' : location.pathname.startsWith('/migration/') ? '/migration' : location.pathname
  const group = nav.find((g) => g.items.some((item) => item.to === parentPath))
  const crumbs = [
    '처음',
    ...(group ? [group.group] : []),
    ...(parentPath !== location.pathname ? [titles[parentPath]] : []),
    pageTitle,
  ].filter(Boolean)

  return (
    <div className="shell">
      <div className={menuOpen ? 'nav-backdrop open' : 'nav-backdrop'} onClick={() => setMenuOpen(false)} aria-hidden />
      <aside id="side-menu" className={menuOpen ? 'sidebar open' : 'sidebar'}>
        <Link to="/" className="brand" aria-label="첫 화면으로 가기">
          <div className="brand-mark">CM</div>
          <div>
            <div className="brand-name">Content Meta</div>
            <div className="brand-sub">영상 메타데이터 콘솔</div>
          </div>
        </Link>
        <nav className="nav">
          {nav.map((g) => (
            <div key={g.group}>
              <div className="nav-group">{g.group}</div>
              {g.items.map((item) => (
                <NavLink
                  key={item.to}
                  to={item.to}
                  end={item.end}
                  className={({ isActive }) => (isActive || item.also?.some((p) => location.pathname.startsWith(p)) ? 'active' : '')}
                >
                  <span className="dot" />
                  {item.label}
                </NavLink>
              ))}
            </div>
          ))}
          <div className="nav-account">
            {signedIn ? (
              <Link to={BO_BASE} className="nav-account-link">백오피스로 가기</Link>
            ) : (
              <Link to={boPath('/login')} className="nav-account-link login">로그인</Link>
            )}
          </div>
        </nav>
        <div className="sidebar-foot">
          <span>Copyright © 2026 궁금하면 500원</span>
          <span className="tmdb-note">작품과 인물 정보는 <a href="https://www.themoviedb.org" target="_blank" rel="noreferrer">TMDB</a>에서 가져옵니다. 이 서비스는 TMDB API를 쓰지만 TMDB의 보증이나 인증을 받지 않았습니다.</span>
        </div>
      </aside>
      <div className="main">
        <header className="topbar">
          <button
            type="button"
            className="menu-toggle"
            aria-label={menuOpen ? '메뉴 닫기' : '메뉴 열기'}
            aria-expanded={menuOpen}
            aria-controls="side-menu"
            onClick={() => setMenuOpen((v) => !v)}
          >
            <span />
            <span />
            <span />
          </button>
          <nav className="crumbs" aria-label="현재 위치">
            {crumbs.map((crumb, index) => (
              <span key={`${crumb}-${index}`} className={index === crumbs.length - 1 ? 'crumb current' : 'crumb'} aria-current={index === crumbs.length - 1 ? 'page' : undefined}>
                {crumb}
              </span>
            ))}
          </nav>
        </header>
        <main className="content">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
