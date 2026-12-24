import { apiFetch } from './client.js'

export function searchUsers(q, { page = 0, size = 10 } = {}) {
  const qs = new URLSearchParams({ q, page: String(page), size: String(size) })
  return apiFetch(`/api/users/search?${qs.toString()}`)
}