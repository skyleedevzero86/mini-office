import type { AccessRules } from './platform'

export const ACCESS_RULES: AccessRules = {
  contents: { list: 'content:read', show: 'content:read' },
  statistics: { list: 'content:read' },
  monitoring: { list: 'content:read' },
  schedule: { list: 'schedule:read' },
  issues: { list: 'issue:read', show: 'issue:read' },
  approvals: { list: null, show: null },
  audit: { list: 'audit:read' },
  automation: { list: 'audit:read' },
  policies: { list: 'policy:write' },
  members: { list: 'policy:write' },
  'operator-tokens': { list: 'policy:write' },
  inbox: { list: null },
  notices: { list: null },
}
