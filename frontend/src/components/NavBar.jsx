import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'
import { updateProfile } from '../api/auth.js'
import Avatar from './Avatar.jsx'

const PRESET_AVATARS = [
  { label: 'Spark', value: 'data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="32" fill="%234f46e5"/><path fill="%23fff" d="M32 12l5.2 14.2L51 31.5l-13.8 5.3L32 51l-5.2-14.2L13 31.5l13.8-5.3z"/></svg>' },
  { label: 'Wave', value: 'data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="32" fill="%230ea5e9"/><circle cx="24" cy="28" r="4" fill="%23fff"/><circle cx="40" cy="28" r="4" fill="%23fff"/><path fill="none" stroke="%23fff" stroke-width="4" stroke-linecap="round" d="M21 40c3.5 4.5 18.5 4.5 22 0"/></svg>' },
  { label: 'Emerald', value: 'data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="32" fill="%2310b981"/><polygon points="32,14 48,44 16,44" fill="%23fff"/></svg>' },
  { label: 'Sunset', value: 'data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="32" fill="%23f59e0b"/><circle cx="32" cy="32" r="14" fill="%23fff"/></svg>' },
  { label: 'Berry', value: 'data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="32" fill="%23ec4899"/><rect x="20" y="20" width="24" height="24" rx="8" fill="%23fff"/></svg>' },
  { label: 'Violet', value: 'data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 64 64"><rect width="64" height="64" rx="32" fill="%238b5cf6"/><path fill="%23fff" d="M32 15l15 17-15 17-15-17z"/></svg>' },
]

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

  function handleFileChange(e) {
    const file = e.target.files?.[0]
    if (!file) return
    if (file.size > 350 * 1024) {
      setError('Please choose an image under 350 KB or use a preset/URL.')
      return
    }
    const reader = new FileReader()
    reader.onload = () => {
      if (typeof reader.result === 'string') {
        setAvatarUrl(reader.result)
        setError(null)
      }
    }
    reader.readAsDataURL(file)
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
  const previewName = displayName.trim() || label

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
            title="Edit profile & icon"
            className="profile-chip-btn"
          >
            <Avatar name={label} src={user?.avatarUrl} size={26} />
            <span>{label}</span>
          </button>
          <button type="button" onClick={onLogout}>Log out</button>
        </div>
      </nav>

      {editing && (
        <div className="modal-backdrop" onClick={() => setEditing(false)}>
          <div className="modal-card profile-modal" onClick={(e) => e.stopPropagation()}>
            <div className="profile-modal-header">
              <Avatar name={previewName} src={avatarUrl.trim() || null} size={52} />
              <div>
                <h3>Edit Profile</h3>
                <p className="muted" style={{ margin: 0 }}>@{user?.username}</p>
              </div>
            </div>

            <form onSubmit={onSave} className="profile-form">
              <label className="profile-field">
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

              <div className="profile-field">
                <span>Choose a profile icon</span>
                <div className="preset-avatar-grid">
                  {PRESET_AVATARS.map((preset) => {
                    const active = avatarUrl === preset.value
                    return (
                      <button
                        key={preset.label}
                        type="button"
                        className={`preset-avatar-btn ${active ? 'active' : ''}`}
                        onClick={() => setAvatarUrl(preset.value)}
                        title={preset.label}
                      >
                        <img src={preset.value} alt={preset.label} />
                      </button>
                    )
                  })}
                  <button
                    type="button"
                    className={`preset-avatar-btn ${!avatarUrl ? 'active' : ''}`}
                    onClick={() => setAvatarUrl('')}
                    title="Initials fallback"
                  >
                    <span className="preset-initials">{(previewName[0] || 'U').toUpperCase()}</span>
                  </button>
                </div>
              </div>

              <label className="profile-field">
                <span>Upload image file (optional)</span>
                <input type="file" accept="image/*" onChange={handleFileChange} />
              </label>

              <label className="profile-field">
                <span>Or paste image URL</span>
                <input
                  type="text"
                  value={avatarUrl.startsWith('data:image/') ? '' : avatarUrl}
                  onChange={(e) => setAvatarUrl(e.target.value)}
                  maxLength={500}
                  placeholder={avatarUrl.startsWith('data:image/') ? 'Uploaded image selected' : 'https://example.com/avatar.png'}
                />
              </label>

              {error && <div className="error">{error}</div>}
              <div className="profile-actions">
                <button type="submit" className="btn-primary" disabled={saving}>
                  {saving ? 'Saving...' : 'Save profile'}
                </button>
                <button type="button" className="btn-secondary" onClick={() => setEditing(false)} disabled={saving}>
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