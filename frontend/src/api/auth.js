import { apiFetch } from './client.js'

export function register(payload) {
  return apiFetch('/api/auth/register', { method: 'POST', body: payload })
}

export function login(payload) {
  return apiFetch('/api/auth/login', { method: 'POST', body: payload })
}

export function me() {
  return apiFetch('/api/auth/me')
}

export function updateProfile(payload) {
  return apiFetch('/api/auth/me', { method: 'PATCH', body: payload })
}