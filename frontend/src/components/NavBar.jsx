import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'
import { updateProfile } from '../api/auth.js'
import Avatar from './Avatar.jsx'

export default function NavBar() {
  const { user, token, setAuth, logout } = useAuth()
  const navigate = useNavigate()

  const [editing, setEditing] = useState(false)
  const [displayName, setDisplayName] = useState('')
  const [avatarUrl, setAvatarUrl] = useState('')
  const [saving, setSaving] = useState(false)
  const [error, setError] = useState(null)

  function openEditor() {
    setDisplayName(user?.displayName || user?.username || '')
    setAvatarUrl(user?.avatarUrl || '')
    setError(null)
    setEditing(true)
  }

  async function onSave(e) {
    e.preventDefault()
    setSaving(true)
    setError(null)
    try {
      const updated = await updateProfile({
        displayName: displayName.trim() || undefined,
        avatarUrl: avatarUrl.trim(),
      })
      setAuth({ token, user: updated })
      setEditing(false)
    } catch (err) {
      setError(err.message || 'Failed to update profile')
    } finally {
      setSaving(false)
    }
  }

  function onLogout() {
    logout()
    navigate('/login')
  }

  const label = user?.displayName || user?.username || 'User'

  return (
    <>
      <nav className="navbar">
        <div className="navbar-brand">
          <Link to="/rooms">ChatFlow</Link>
          <Link to="/rooms" className="nav-link">Rooms</Link>
          <Link to="/dm" className="nav-link">DMs</Link>
          <Link to="/friends" className="nav-link">Friends</Link>
          <Link to="/users" className="nav-link">Find people</Link>
        </div>
        <div className="navbar-user">
          <button
            type="button"
            onClick={openEditor}
            title="Edit profile"
            style={{ display: 'inline-flex', alignItems: 'center', gap: '0.5rem' }}
          >
            <Avatar name={label} src={user?.avatarUrl} size={24} />
            <span>{label}</span>
          </button>
          <button type="button" onClick={onLogout}>Log out</button>
        </div>
      </nav>

      {editing && (
        <div className="modal-backdrop" onClick={() => setEditing(false)}>
          <div className="modal-card" onClick={(e) => e.stopPropagation()}>
            <h3>Edit Profile</h3>
            <form onSubmit={onSave} className="create-room-form">
              <label className="checkbox-label" style={{ flexDirection: 'column', alignItems: 'stretch' }}>
                <span>Display name</span>
                <input
                  type="text"
                  value={displayName}
                  onChange={(e) => setDisplayName(e.target.value)}
                  minLength={1}
                  maxLength={100}
                  required
                />
              </label>
              <label className="checkbox-label" style={{ flexDirection: 'column', alignItems: 'stretch' }}>
                <span>Avatar URL</span>
                <input
                  type="text"
                  value={avatarUrl}
                  onChange={(e) => setAvatarUrl(e.target.value)}
                  maxLength={500}
                  placeholder="https://example.com/avatar.png"
                />
              </label>
              {error && <div className="error">{error}</div>}
              <div style={{ display: 'flex', gap: '0.5rem' }}>
                <button type="submit" disabled={saving}>
                  {saving ? 'Saving...' : 'Save'}
                </button>
                <button type="button" onClick={() => setEditing(false)} disabled={saving}>
                  Cancel
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </>
  )
}