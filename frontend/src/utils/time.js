// Human-friendly relative timestamps using the built-in Intl API.
// No dependencies. Falls back to locale date on very old browsers.

const rtf = new Intl.RelativeTimeFormat('en', { numeric: 'auto' })

/**
 * Turn an ISO timestamp into a chat-friendly string:
 *   < 60s    -> "just now"
 *   < 60min  -> "5 minutes ago"
 *   < 24h    -> "3 hours ago"
 *   < 7 days -> "yesterday" / "3 days ago"
 *   same year -> "Dec 20"
 *   older    -> "Dec 20, 2023"
 */
export function relativeTime(isoString) {
  if (!isoString) return ''
  const then = new Date(isoString)
  if (isNaN(then.getTime())) return ''

  const nowMs = Date.now()
  const diffSec = Math.round((then.getTime() - nowMs) / 1000)
  const absSec = Math.abs(diffSec)

  if (absSec < 60)   return 'just now'
  if (absSec < 3600) return rtf.format(Math.round(diffSec / 60), 'minute')
  if (absSec < 86400) return rtf.format(Math.round(diffSec / 3600), 'hour')
  if (absSec < 7 * 86400) return rtf.format(Math.round(diffSec / 86400), 'day')

  const sameYear = then.getFullYear() === new Date().getFullYear()
  return then.toLocaleDateString(undefined, {
    month: 'short',
    day: 'numeric',
    ...(sameYear ? {} : { year: 'numeric' }),
  })
}