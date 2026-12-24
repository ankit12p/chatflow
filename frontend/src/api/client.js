// Central fetch wrapper. Reads token from localStorage.
// VITE_API_URL if set (production), otherwise empty (dev uses Vite proxy).

const API_BASE = import.meta.env.VITE_API_URL || ''
const STORAGE_KEY = 'chatflow.auth'

function readToken() {
  try {
    const raw = localStorage.getItem(STORAGE_KEY)
    return raw ? JSON.parse(raw).token : null
  } catch {
    return null
  }
}

export async function apiFetch(path, { method = 'GET', body, headers = {} } = {}) {
  const token = readToken()
  const finalHeaders = {
    'Content-Type': 'application/json',
    ...headers,
  }
  if (token) finalHeaders.Authorization = `Bearer ${token}`

  const res = await fetch(`${API_BASE}${path}`, {
    method,
    headers: finalHeaders,
    body: body === undefined ? undefined : JSON.stringify(body),
  })

  if (res.status === 204) return null

  const text = await res.text()
  let data = null
  try {
    data = text ? JSON.parse(text) : null
  } catch {
    data = { error: text }
  }

  if (!res.ok) {
    const error = new Error(data?.error || `Request failed (${res.status})`)
    error.status = res.status
    error.body = data
    throw error
  }
  return data
}

export { API_BASE }