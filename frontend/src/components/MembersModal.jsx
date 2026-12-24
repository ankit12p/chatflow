import { useEffect, useState } from 'react'
import { addMember, listMembers, removeMember } from '../api/rooms.js'
import { apiFetch } from '../api/client.js'
import Avatar from './Avatar.jsx'

export default function MembersModal({ room, currentUser, onClose, onMembersChanged }) {
  const [members, setMembers] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [query, setQuery] = useState('')
  const [results, setResults] = useState([])
  const [searching, setSearching] = useState(false)
  const [busyId, setBusyId] = useState(null)

  const isOwner = members.some(
    (m) => m.username === currentUser?.username && m.role === 'OWNER'
  ) || room?.createdByUsername === currentUser?.username

  async function loadMembers() {
    setLoading(true)
    setError(null)
    try {
      const data = await listMembers(room.id)
      setMembers(data)
    } catch (err) {
      setError(err.message || 'Failed to load members')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    if (room?.id) {
      loadMembers()
    }
  }, [room?.id])

  useEffect(() => {
    if (!isOwner) return
    let active = true
    setSearching(true)
    const timer = setTimeout(() => {
      const qs = new URLSearchParams({ q: query.trim(), page: '0', size: '10' })
      apiFetch(`/api/users/search?${qs.toString()}`)
        .then((page) => {
          if (active) setResults(page?.content || [])
        })
        .catch(() => {
          if (active) setResults([])
        })
        .finally(() => {
          if (active) setSearching(false)
        })
    }, 200)
    return () => {
      active = false
      clearTimeout(timer)
    }
  }, [query, isOwner])

  async function handleAdd(userId) {
    setBusyId(userId)
    setError(null)
    try {
      await addMember(room.id, userId)
      await loadMembers()
      onMembersChanged?.()
    } catch (err) {
      setError(err.message || 'Failed to add member')
    } finally {
      setBusyId(null)
    }
  }

  async function handleRemove(userId) {
    setBusyId(userId)
    setError(null)
    try {
      await removeMember(room.id, userId)
      await loadMembers()
      onMembersChanged?.()
    } catch (err) {
      setError(err.message || 'Failed to remove member')
    } finally {
      setBusyId(null)
    }
  }

  const memberIds = new Set(members.map((m) => m.userId))

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal-card profile-modal" onClick={(e) => e.stopPropagation()}>
        <div className="profile-modal-header" style={{ justifyContent: 'space-between' }}>
          <div>
            <h3>Room Members</h3>
            <p className="muted" style={{ margin: 0 }}>{room?.name}</p>
          </div>
          <button type="button" className="btn-secondary" onClick={onClose}>Close</button>
        </div>

        {error && <div className="error">{error}</div>}

        {isOwner && (
          <div className="profile-field" style={{ marginBottom: '1rem' }}>
            <span>Add member by username or name</span>
            <input
              type="text"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="Search users..."
            />
            {searching && <span className="muted">Searching...</span>}
            {!searching && results.length > 0 && (
              <div style={{ display: 'flex', flexDirection: 'column', gap: '0.35rem', marginTop: '0.35rem' }}>
                {results.slice(0, 5).map((u) => {
                  const already = memberIds.has(u.id)
                  return (
                    <div
                      key={u.id}
                      style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem' }}
                    >
                      <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                        <Avatar name={u.displayName || u.username} src={u.avatarUrl} size={26} />
                        <span>{u.displayName || u.username} (@{u.username})</span>
                      </div>
                      <button
                        type="button"
                        className="btn-secondary"
                        disabled={already || busyId === u.id}
                        onClick={() => handleAdd(u.id)}
                      >
                        {already ? 'Member' : busyId === u.id ? 'Adding...' : 'Add'}
                      </button>
                    </div>
                  )
                })}
              </div>
            )}
          </div>
        )}

        <div className="profile-field">
          <span>Members ({members.length})</span>
          {loading ? (
            <p className="muted">Loading members...</p>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '0.45rem', maxHeight: '220px', overflowY: 'auto' }}>
              {members.map((m) => (
                <div
                  key={m.userId}
                  style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', gap: '0.5rem' }}
                >
                  <div style={{ display: 'flex', alignItems: 'center', gap: '0.5rem' }}>
                    <Avatar name={m.displayName || m.username} size={28} />
                    <span>{m.displayName || m.username}</span>
                    {m.role === 'OWNER' && <span className="badge">Owner</span>}
                  </div>
                  {isOwner && m.role !== 'OWNER' && (
                    <button
                      type="button"
                      className="btn-secondary"
                      disabled={busyId === m.userId}
                      onClick={() => handleRemove(m.userId)}
                    >
                      {busyId === m.userId ? 'Removing...' : 'Remove'}
                    </button>
                  )}
                </div>
              ))}
            </div>
          )}
        </div>
      </div>
    </div>
  )
}