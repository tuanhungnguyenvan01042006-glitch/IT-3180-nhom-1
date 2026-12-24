import { expectedVersions } from '../changes/changeApi.ts'
import type { Household, Resident } from './householdApi'

export function createHouseholdCloseCommand(household: Household, members: Resident[], reason: string, now = new Date(), endMonth?: string) {
  const effectiveOn = new Intl.DateTimeFormat('en-CA', {
    timeZone: 'Asia/Ho_Chi_Minh',
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
  }).format(now)
  const body = {
    effectiveOn,
    ...(endMonth ? { endMonth } : {}),
    reason: reason.trim(),
    expectedVersions: expectedVersions([household], members),
  }
  return {
    path: `/api/households/${household.id}/close`,
    body,
    signature: JSON.stringify({ id: household.id, body }),
  }
}
