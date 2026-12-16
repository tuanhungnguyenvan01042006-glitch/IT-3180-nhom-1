import { request } from '../api.ts'
import { householdApi, type Household, type Resident } from '../households/householdApi.ts'

export type ChangeType = 'ADD' | 'MOVE_IN' | 'MOVE_OUT' | 'TRANSFER' | 'HEAD_CHANGE' | 'SPLIT'
export type ChangeState = { residentId: string; householdId: string; householdCode: string; apartmentId: string; headResidentId: string; status: string; relationship: string }
export type Change = {
  id: string; operationId: string; residentId: string; residentName: string | null; type: ChangeType; effectiveOn: string
  fromHouseholdId: string | null; toHouseholdId: string | null; recordedBy: string; actorDisplayName: string
  recordedAt: string; reason: string; before: ChangeState | null; after: ChangeState
}
export type ChangePage = { items: Change[]; page: number; size: number; totalElements: number; totalPages: number }
export type Operation = { operationId: string; affectedResidentIds: string[]; sourceHouseholdId: string | null; targetHouseholdId: string | null }
export function expectedVersions(households: Household[], residents: Resident[]) {
  return Object.fromEntries([...households.map(h => [`household:${h.id}`, h.version]), ...residents.map(r => [`resident:${r.id}`, r.version])])
}
export async function allHouseholds(signal?: AbortSignal) {
  const first = await householdApi.list(0, signal)
  const items = [...first.items]
  for (let page = 1; page < first.totalPages; page++) items.push(...(await householdApi.list(page, signal)).items)
  return items
}
export const changeApi = {
  list: (page: number, filters: Record<string, string>, signal?: AbortSignal) => {
    const query = new URLSearchParams({ page: String(page), size: '10', sort: 'recordedAt,desc' })
    for (const [key, value] of Object.entries(filters)) if (value) query.set(key, value)
    return request<ChangePage>(`/api/resident-changes?${query}`, 'GET', undefined, signal)
  },
  execute: (path: string, body: Record<string, unknown>, key: string) =>
    request<Operation>(path, 'POST', body, undefined, { 'Idempotency-Key': key }),
}

/** Keeps the exact request after a lost response, even if the database version advances. */
export class PendingChange {
  private pending: { signature: string; path: string; body: Record<string, unknown>; key: string } | null = null
  async prepare(signature: string, build: () => Promise<{ path: string; body: Record<string, unknown> }>) {
    if (this.pending?.signature === signature) return this.pending
    const command = await build()
    this.pending = { ...command, signature, key: crypto.randomUUID() }
    return this.pending
  }
  clear() { this.pending = null }
}
