import { useSyncExternalStore } from 'react'
import { session } from '@/backoffice/platform/session'

const signedIn = () => session.get() !== null

export function useSignedIn(): boolean {
  return useSyncExternalStore(session.subscribe, signedIn, () => false)
}
