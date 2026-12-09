export type Registration = { username: string; fullName: string; password: string }

export async function registerAccount(data: Registration): Promise<void> {
  let response: Response
  try {
    response = await fetch('/api/accounts/register', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(data),
    })
  } catch {
    throw new Error('Không nhận được phản hồi từ máy chủ. Yêu cầu có thể đã được gửi; vui lòng liên hệ Ban quản trị nếu không chắc chắn.')
  }
  if (response.status === 409) throw new Error('Tên đăng nhập đã tồn tại. Vui lòng chọn tên khác.')
  if (response.status === 400) throw new Error('Thông tin chưa hợp lệ. Vui lòng kiểm tra lại các trường.')
  if (!response.ok) throw new Error('Không thể hoàn tất đăng ký lúc này. Vui lòng thử lại sau.')
}
