import { request, ApiError } from './api.ts'
export { ApiError }
export type Account = { id: number; username: string; full_name: string; status: string; roles: string[] }

export async function api<T>(path: string, method = 'GET', body?: unknown): Promise<T> {
  try {
    return await request<T>(path, method, body)
  } catch (error) {
    if (error instanceof ApiError && path === '/api/auth/login' && error.status === 401) {
      throw new ApiError(401, error.code, 'Tài khoản hoặc mật khẩu không hợp lệ, hoặc tài khoản chưa được cấp quyền.')
    }
    if (error instanceof ApiError && path === '/api/accounts/register' && error.status === 409) {
      throw new ApiError(409, error.code, 'Tên đăng nhập đã tồn tại.')
    }
    throw error
  }
}
