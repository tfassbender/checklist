import i18n from 'i18next'
import { initReactI18next } from 'react-i18next'
import en from './en.json'
import de from './de.json'

export const LANGUAGES = ['en', 'de'] as const
export type Language = (typeof LANGUAGES)[number]

const LANGUAGE_KEY = 'checklist-language'

// "typeof en" makes the build fail if a text is missing in one of the languages
const resources: Record<Language, { translation: typeof en }> = {
  en: { translation: en },
  de: { translation: de },
}

function isLanguage(value: string | null): value is Language {
  return LANGUAGES.some(language => language === value)
}

/** The saved choice, otherwise the first supported language of the browser, otherwise English. */
function initialLanguage(): Language {
  const saved = localStorage.getItem(LANGUAGE_KEY)
  if (isLanguage(saved)) return saved
  return (
    navigator.languages
      .map(language => language.split('-')[0].toLowerCase())
      .find(isLanguage) ?? 'en'
  )
}

export function changeLanguage(language: Language) {
  localStorage.setItem(LANGUAGE_KEY, language)
  i18n.changeLanguage(language)
}

i18n.on('languageChanged', language => {
  // for screen readers and the browser's offer to translate the page
  document.documentElement.lang = language
})

i18n.use(initReactI18next).init({
  resources,
  lng: initialLanguage(),
  fallbackLng: 'en',
  interpolation: { escapeValue: false }, // React escapes already
})

export default i18n
