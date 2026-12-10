export type Registration = { username: string; fullName: string; phoneNumber: string; password: string }

export async function registerAccount(data: Registration): Promise<void> {
  try {
    await api('/api/accounts/register', 'POST', data)
  } catch (error) {
    if (error instanceof TypeError) throw new Error('Không nhận được phản hồi từ máy chủ. Yêu cầu có thể đã được gửi; vui lòng liên hệ Ban quản trị nếu không chắc chắn.')
    throw error
  }
}
import { api } from './accountApi'
