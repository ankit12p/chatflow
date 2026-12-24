import { apiFetch } from './client.js'

export function listFriends() {
  return apiFetch('/api/friends')
}

export function addFriend(userId) {
  return apiFetch(`/api/friends/${userId}`, { method: 'POST' })
}

export function removeFriend(userId) {
  return apiFetch(`/api/friends/${userId}`, { method: 'DELETE' })
}

export function getSuggestions(limit = 6) {
  return apiFetch(`/api/friends/suggestions?limit=${limit}`)
}