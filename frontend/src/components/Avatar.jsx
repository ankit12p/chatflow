const PALETTE = [
  '#4f46e5', '#0ea5e9', '#10b981', '#f59e0b',
  '#ef4444', '#8b5cf6', '#ec4899', '#14b8a6',
]

function hashName(str) {
  let h = 0
  for (let i = 0; i < str.length; i++) {
    h = (h * 31 + str.charCodeAt(i)) | 0
  }
  return Math.abs(h)
}

export default function Avatar({ name = '?', src = null, size = 36, online = false }) {
  const initial = (name || '?').trim().charAt(0).toUpperCase() || '?'
  const bg = PALETTE[hashName(name || '?') % PALETTE.length]
  const fontSize = Math.max(12, Math.round(size * 0.42))

  return (
    <span
      className="avatar"
      style={{ width: size, height: size, fontSize, backgroundColor: src ? 'transparent' : bg }}
      aria-label={name}
    >
      {src ? (
        <img
          src={src}
          alt={name}
          onError={(e) => {
            e.currentTarget.style.display = 'none'
            e.currentTarget.parentElement.style.backgroundColor = bg
          }}
        />
      ) : (
        initial
      )}
      {online && <span className="avatar-online-dot" />}
    </span>
  )
}