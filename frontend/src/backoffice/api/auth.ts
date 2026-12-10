import { http } from '@/backoffice/platform'
import type { DirectoryEntry, RoleView, SignupCommand, SignupView, TeamView, UserView } from './types'

export type MemberAction = 'approve' | 'suspend' | 'reactivate' | 'withdraw'

export const authApi = {
  me: () => http.get<UserView>('/api/auth/me'),
  users: () => http.get<UserView[]>('/api/auth/users'),
  roles: () => http.get<RoleView[]>('/api/auth/roles'),
  setRoles: (userId: number, roles: string[]) => http.put<null>(`/api/auth/users/${userId}/roles`, { roles }),
  setScopes: (userId: number, channels: string[]) => http.put<null>(`/api/auth/users/${userId}/scopes`, { channels }),
  signup: (command: SignupCommand) => http.post<SignupView>('/api/auth/signup', command),
  teams: () => http.get<TeamView[]>('/api/auth/teams'),
  directory: () => http.get<DirectoryEntry[]>('/api/auth/directory'),
  changeMember: (userId: number, action: MemberAction) => http.post<UserView>(`/api/auth/users/${userId}/${action}`),
  withdrawSelf: (password: string) => http.post<null>('/api/auth/me/withdraw', { password }),
}
