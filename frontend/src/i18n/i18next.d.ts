import 'i18next'
import en from './en.json'

// Lets TypeScript check the keys passed to t()
declare module 'i18next' {
  interface CustomTypeOptions {
    defaultNS: 'translation'
    resources: { translation: typeof en }
  }
}
