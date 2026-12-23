import { useTranslation } from 'react-i18next'
import { changeLanguage, LANGUAGES } from '../i18n'

const LANGUAGE_NAMES = { en: 'English', de: 'Deutsch' }

export default function LanguageSwitch() {
  const { t, i18n } = useTranslation()

  return (
    <div
      role="group"
      aria-label={t('header.language')}
      className="flex rounded-lg bg-gray-100 dark:bg-gray-700 p-1"
    >
      {LANGUAGES.map(language => (
        <button
          key={language}
          type="button"
          onClick={() => changeLanguage(language)}
          aria-pressed={i18n.language === language}
          className={`flex-1 py-2 px-3 rounded-md text-sm font-medium transition-colors
            ${
              i18n.language === language
                ? 'bg-white dark:bg-gray-600 text-gray-900 dark:text-gray-100 shadow-sm'
                : 'text-gray-600 dark:text-gray-400'
            }`}
        >
          {LANGUAGE_NAMES[language]}
        </button>
      ))}
    </div>
  )
}
