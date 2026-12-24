import { useEffect, useState } from 'react'
import { listMembers, addMember, removeMember } from '../api/rooms.js'
import { searchUsers } from '../api/users.js'

export default function MembersModal({ roomId, isOwner, onClose }) {
  const [members, setMembers] = useState([])
  const [loading, setLoading] = useState(true)
  const [error, setError] = useState(null)
  const [busy, setBusy] = useState(new Set())

  const [query, setQuery] = useState('')
  const [searchResults, setSearchResults] = useState([])
  const [searching, setSearching] = useState(false)

  async function loadMembers() {
    setLoading(true)
    setError(null)
    try {
      const data = await listMembers(roomId)
      setMembers(data)
    } catch (err) {
      setError(err.message || 'Failed to load members')
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => { loadMembers() }, [roomId])

  useEffect(() => {
    const trimmed = query.trim()
    if (!trimmed) { setSearchResults([]); return }
    const timer = setTimeout(async () => {
      setSearching(true)
      try {
        const data = await searchUsers(trimmed, { page: 0, size: 10 })
        setSearchResults(data.content)
      } catch (err) {
        setSearchResults([])
      } finally {
        setSearching(false)
      }
    }, 300)
    return () => clearTimeout(timer)
  }, [query])

  async function onAdd(user) {
    setBusy(prev => new Set(prev).add(user.id))
    setError(null)
    try {
      await addMember(roomId, user.id)
      await loadMembers()
      setSearchResults(prev => prev.filter(u => u.id !== user.id))
    } catch (err) {
      setError(err.message || 'Failed to add member')
    } finally {
      setBusy(prev => { const n = new Set(prev); n.delete(user.id); return n })
    }
  }

  async function onRemove(userId) {
    setBusy(prev => new Set(prev).add(userId))
    setError(null)
    try {
      await removeMember(roomId, userId)
      await loadMembers()
    } catch (err) {
      setError(err.message || 'Failed to remove member')
    } finally {
      setBusy(prev => { const n = new Set(prev); n.delete(userId); return n })
    }
  }

  const existingIds = new Set(members.map(m => m.userId))
  const filteredResults = searchResults.filter(u => !existingIds.has(u.id))

  return (
    <div className="modal-overlay" onClick={onClose}>
      <div className="modal-panel" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h2>Members ({members.length})</h2>
          <button className="modal-close" onClick={onClose}>✕</button>
        </div>

        {error && <div className="error">{error}</div>}

        {isOwner && (
          <div className="modal-section">
            <h3>Add member</h3>
            <input
              type="text"
              placeholder="Search by username or display name"
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              className="modal-search"
              autoFocus
            />
            {searching && <p className="muted">Searching...</p>}
            {!searching && query.trim() && filteredResults.length === 0 && (
              <p className="muted">No new users match &quot;{query.trim()}&quot;.</p>
            )}
            {filteredResults.length > 0 && (
              <ul className="search-result-list">
                {filteredResults.map((u) => (
                  <li key={u.id} className="search-result-row">
                    <div className="user-search-avatar">
                      {(u.displayName || u.username)[0].toUpperCase()}
                    </div>
                    <div className="user-search-info">
                      <div className="user-search-name">{u.displayName || u.username}</div>
                      <div className="user-search-username">@{u.username}</div>
                    </div>
                    <button
                      className="btn-primary"
                      disabled={busy.has(u.id)}
                      onClick={() => onAdd(u)}
                    >
                      {busy.has(u.id) ? '...' : 'Add'}
                    </button>
                  </li>
                ))}
              </ul>
            )}
          </div>
        )}

        <div className="modal-section">
          <h3>Current members</h3>
          {loading && <p className="muted">Loading...</p>}
          {!loading && members.length === 0 && (
            <p className="muted">No members.</p>
          )}
          {!loading && members.length > 0 && (
            <ul className="member-list">
              {members.map((m) => (
                <li key={m.userId} className="member-row">
                  <div className="user-search-avatar">
                    {(m.displayName || m.username)[0].toUpperCase()}
                  </div>
                  <div className="user-search-info">
                    <div className="user-search-name">
                      {m.displayName || m.username}
                      {m.role === 'OWNER' && <span className="member-role-badge">Owner</span>}
                    </div>
                    <div className="user-search-username">@{m.username}</div>
                  </div>
                  {isOwner && m.role !== 'OWNER' && (
                    <button
                      className="btn-danger-outline"
                      disabled={busy.has(m.userId)}
                      onClick={() => onRemove(m.userId)}
                    >
                      {busy.has(m.userId) ? '...' : 'Remove'}
                    </button>
                  )}
                </li>
              ))}
            </ul>
          )}
        </div>
      </div>
    </div>
  )
}