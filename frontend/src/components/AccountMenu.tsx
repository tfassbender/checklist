import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useAuth } from '../hooks/useAuth'
import { errorKey } from '../i18n/errors'
import ConfirmDialog from './ConfirmDialog'
import LanguageSwitch from './LanguageSwitch'

const MENU_ITEM_CLASS = `w-full text-left px-3 py-3 rounded-lg text-sm
  text-gray-700 dark:text-gray-300 hover:bg-gray-100 dark:hover:bg-gray-700`

export default function AccountMenu() {
  const { t } = useTranslation()
  const { username, logout, logoutAll } = useAuth()
  const [isOpen, setIsOpen] = useState(false)
  const [showLogoutAllConfirm, setShowLogoutAllConfirm] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const menuRef = useRef<HTMLDivElement>(null)

  // close the menu with a click outside of it or Escape
  useEffect(() => {
    if (!isOpen) return
    const handlePointerDown = (e: PointerEvent) => {
      if (!menuRef.current?.contains(e.target as Node)) setIsOpen(false)
    }
    const handleKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setIsOpen(false)
    }
    document.addEventListener('pointerdown', handlePointerDown)
    document.addEventListener('keydown', handleKeyDown)
    return () => {
      document.removeEventListener('pointerdown', handlePointerDown)
      document.removeEventListener('keydown', handleKeyDown)
    }
  }, [isOpen])

  const handleLogoutAll = async () => {
    setShowLogoutAllConfirm(false)
    try {
      await logoutAll()
    } catch (err) {
      setError(err)
      setIsOpen(true)
    }
  }

  return (
    <div ref={menuRef} className="relative">
      <button
        onClick={() => {
          setError(null)
          setIsOpen(!isOpen)
        }}
        className="btn-icon text-gray-600 dark:text-gray-400"
        title={t('header.account')}
        aria-expanded={isOpen}
      >
        <svg
          className="w-5 h-5"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d="M20 21v-2a4 4 0 0 0-4-4H8a4 4 0 0 0-4 4v2" />
          <circle cx="12" cy="7" r="4" />
        </svg>
      </button>

      {isOpen && (
        <div className="card absolute right-0 mt-2 w-64 p-2 shadow-lg">
          <p className="px-3 py-2 text-sm font-medium break-words text-gray-900 dark:text-gray-100">
            {username}
          </p>
          <LanguageSwitch />
          {error !== null && (
            <p className="px-3 pt-2 text-sm text-red-600 dark:text-red-400">
              {t(errorKey(error))}
            </p>
          )}
          <button onClick={logout} className={`${MENU_ITEM_CLASS} mt-1`}>
            {t('header.logout')}
          </button>
          <button
            onClick={() => {
              setIsOpen(false)
              setShowLogoutAllConfirm(true)
            }}
            className={MENU_ITEM_CLASS}
          >
            {t('header.logoutAll')}
          </button>
        </div>
      )}

      <ConfirmDialog
        isOpen={showLogoutAllConfirm}
        title={t('header.logoutAll')}
        message={t('header.logoutAllMessage')}
        confirmText={t('header.logout')}
        onConfirm={handleLogoutAll}
        onCancel={() => setShowLogoutAllConfirm(false)}
      />
    </div>
  )
}
