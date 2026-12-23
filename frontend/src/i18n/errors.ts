import { ApiError } from '../services/api'
import en from './en.json'

type ErrorKey = keyof typeof en.errors

/** The translation key for an error of an API call, to be used as t(errorKey(err)). */
export function errorKey(error: unknown): `errors.${ErrorKey}` {
  if (error instanceof ApiError) {
    return error.code && error.code in en.errors
      ? `errors.${error.code as ErrorKey}`
      : 'errors.UNKNOWN'
  }
  // fetch() throws a TypeError if there is no answer at all
  return error instanceof TypeError ? 'errors.NETWORK' : 'errors.UNKNOWN'
}
