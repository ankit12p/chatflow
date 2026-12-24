import { apiFetch } from './client.js'

export function getHistory(roomId, { page = 0, size = 100 } = {}) {
  const qs = new URLSearchParams({ page: String(page), size: String(size) })
  return apiFetch(`/api/rooms/${roomId}/messages?${qs.toString()}`)
}