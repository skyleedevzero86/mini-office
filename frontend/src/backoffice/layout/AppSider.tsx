import { useThemedLayoutContext, type RefineThemedLayoutSiderProps } from '@refinedev/antd'
import { useMenu, type TreeMenuItem } from '@refinedev/core'
import { Drawer, Grid, Layout, Menu, theme, type MenuProps } from 'antd'
import { useMemo } from 'react'
import { Link } from 'react-router'
import { ACCESS_RULES } from '@/backoffice/accessRules'
import { hasPerm, usePermission } from '@/backoffice/platform'

type MenuItem = Required<MenuProps>['items'][number]

function labelOf(item: TreeMenuItem): string {
  return item.label ?? (item.meta?.label as string | undefined) ?? item.name
}

function toItems(items: TreeMenuItem[], perms: readonly string[]): MenuItem[] {
  return items
    .filter((item) => hasPerm(perms, ACCESS_RULES[item.name]?.list))
    .map((item) => {
      const icon = item.icon ?? (item.meta?.icon as React.ReactNode)
      if (item.children.length > 0) {
        return { key: item.key, icon, label: labelOf(item), children: toItems(item.children, perms) }
      }
      return { key: item.key, icon, label: <Link to={item.route ?? ''}>{labelOf(item)}</Link> }
    })
}

export function AppSider({ Title }: RefineThemedLayoutSiderProps) {
  const { token } = theme.useToken()
  const { siderCollapsed, setSiderCollapsed, mobileSiderOpen, setMobileSiderOpen } = useThemedLayoutContext()
  const { menuItems, selectedKey, defaultOpenKeys } = useMenu()
  const { perms } = usePermission()
  const screens = Grid.useBreakpoint()
  const items = useMemo(() => toItems(menuItems, perms), [menuItems, perms])
  const menu = (onPick?: () => void) => (
    <Menu
      mode="inline"
      selectedKeys={selectedKey ? [selectedKey] : []}
      defaultOpenKeys={defaultOpenKeys}
      items={items}
      onClick={onPick}
      style={{ border: 'none' }}
    />
  )

  if (screens.md === false) {
    return (
      <Drawer
        placement="left"
        width={260}
        open={mobileSiderOpen}
        onClose={() => setMobileSiderOpen(false)}
        title={Title && <Title collapsed={false} />}
        styles={{ body: { padding: 0 } }}
      >
        {menu(() => setMobileSiderOpen(false))}
      </Drawer>
    )
  }

  return (
    <Layout.Sider
      collapsible
      collapsed={siderCollapsed}
      onCollapse={setSiderCollapsed}
      breakpoint="lg"
      width={200}
      theme="light"
      style={{
        background: token.colorBgContainer,
        borderRight: `1px solid ${token.colorBorderSecondary}`,
        position: 'sticky',
        top: 0,
        height: '100vh',
        overflow: 'auto',
      }}
    >
      <div style={{ height: 64, display: 'flex', alignItems: 'center', justifyContent: siderCollapsed ? 'center' : 'flex-start', padding: siderCollapsed ? 0 : '0 20px' }}>
        {Title && <Title collapsed={siderCollapsed} />}
      </div>
      {menu()}
    </Layout.Sider>
  )
}
