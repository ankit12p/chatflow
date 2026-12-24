import { Navigate } from 'react-router-dom'
import { useAuth } from '../context/AuthContext.jsx'
import NavBar from './NavBar.jsx'

export default function ProtectedRoute({ children }) {
  const { isAuthenticated } = useAuth()
  if (!isAuthenticated) return <Navigate to="/login" replace />
  return (
    <>
      <NavBar />
      {children}
    </>
  )
}