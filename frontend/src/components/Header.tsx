import { useAuth } from '../hooks/useAuth'
import AccountMenu from './AccountMenu'
import ThemeToggle from './ThemeToggle'

export default function Header() {
  const { username } = useAuth()

  return (
    <header className="sticky top-0 z-10 bg-white dark:bg-gray-800 border-b border-gray-200 dark:border-gray-700">
      <div className="max-w-4xl mx-auto px-4 h-14 flex items-center justify-between">
        <div className="flex items-center gap-2">
          <svg
            className="w-6 h-6 text-primary-600"
            viewBox="0 0 24 24"
            fill="none"
            stroke="currentColor"
            strokeWidth="2"
            strokeLinecap="round"
            strokeLinejoin="round"
          >
            <rect x="3" y="3" width="18" height="18" rx="2" ry="2" />
            <path d="M9 12l2 2 4-4" />
          </svg>
          <span className="font-semibold text-lg">Checklist</span>
        </div>

        <div className="flex items-center gap-2">
          <span className="text-sm text-gray-600 dark:text-gray-400 hidden sm:inline">
            {username}
          </span>
          <ThemeToggle />
          <AccountMenu />
        </div>
      </div>
    </header>
  )
}
