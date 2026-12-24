import { apiFetch } from './client.js'

export function listConversations() {
  return apiFetch('/api/dm/conversations')
}

export function getHistory(username, { page = 0, size = 100 } = {}) {
  const qs = new URLSearchParams({ page: String(page), size: String(size) })
  return apiFetch(`/api/dm/${encodeURIComponent(username)}/messages?${qs.toString()}`)
}