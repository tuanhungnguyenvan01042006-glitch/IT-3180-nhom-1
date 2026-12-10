import type { Resident, ResidentDraft } from './householdApi'

export const relationshipLabels: Record<Resident['relationship'], string> = {
  HEAD: 'Chủ hộ',
  SPOUSE: 'Vợ/chồng',
  CHILD: 'Con cái',
  PARENT: 'Cha/mẹ',
  SIBLING: 'Anh/chị/em',
  GRANDPARENT: 'Ông/bà',
  GRANDCHILD: 'Cháu',
  OTHER: 'Khác',
}

export const memberRelationships: ResidentDraft['relationship'][] = [
  'SPOUSE', 'CHILD', 'PARENT', 'SIBLING', 'GRANDPARENT', 'GRANDCHILD', 'OTHER',
]
