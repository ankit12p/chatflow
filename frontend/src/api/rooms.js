import { apiFetch } from './client.js'

export function listPublicRooms() {
  return apiFetch('/api/rooms')
}

export function listMyRooms() {
  return apiFetch('/api/rooms/mine')
}

export function createRoom(payload) {
  return apiFetch('/api/rooms', { method: 'POST', body: payload })
}

export function joinRoom(roomId) {
  return apiFetch(`/api/rooms/${roomId}/join`, { method: 'POST' })
}

export function getRoom(roomId) {
  return apiFetch(`/api/rooms/${roomId}`)
}

export function listMembers(roomId) {
  return apiFetch(`/api/rooms/${roomId}/members`)
}

export function getOnlineUsers(roomId) {
  return apiFetch(`/api/rooms/${roomId}/online`)
}