import { Link, useNavigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'

export default function NavBar() {
  const { user, logout } = useAuth()
  const navigate = useNavigate()

  function onLogout() {
    logout()
    navigate('/login')
  }

  return (
    <nav className="navbar">
      <div className="navbar-brand">
        <Link to="/rooms">ChatFlow</Link>
        <Link to="/rooms" className="nav-link">Rooms</Link>
        <Link to="/dm" className="nav-link">DMs</Link>
        <Link to="/friends" className="nav-link">Friends</Link>
        <Link to="/users" className="nav-link">Find people</Link>
      </div>
      <div className="navbar-user">
        <span>{user?.displayName || user?.username}</span>
        <button onClick={onLogout}>Log out</button>
      </div>
    </nav>
  )
}