import { useAuth } from '../context/AuthContext.jsx'

export default function Dashboard() {
  const { user, logout } = useAuth()
  return (
    <div className="auth-page">
      <h1>ChatFlow</h1>
      <p>
        Welcome, <strong>{user?.displayName || user?.username}</strong>.
      </p>
      <p style={{ color: '#555', fontSize: '0.9rem' }}>
        Room list lands here in the next stage.
      </p>
      <button onClick={logout}>Log out</button>
    </div>
  )
}