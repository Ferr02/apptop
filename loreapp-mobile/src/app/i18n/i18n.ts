import { TranslocoService } from '@jsverse/transloco';
import { DEFAULT_LANGUAGE, LANGUAGES } from './languages';

const STORAGE_KEY = 'language';

/** The language chosen in Settings; if none was, the phone's; if the app does not have it, the base one. */
function detectLanguage(): string {
  const known = (code?: string | null) => LANGUAGES.find(l => l.code === code)?.code;
  return known(localStorage.getItem(STORAGE_KEY))
    ?? known(navigator.language?.slice(0, 2).toLowerCase())
    ?? DEFAULT_LANGUAGE;
}

/** Fixed while the app runs: changing it reloads the app, so nothing keeps text of the previous one. */
export const currentLanguage = detectLanguage();

export function setLanguage(code: string) {
  localStorage.setItem(STORAGE_KEY, code);
  window.location.reload();
}

let service: TranslocoService | null = null;

export function useTranslator(transloco: TranslocoService) {
  service = transloco;
}

/** A text from TypeScript. In templates use the `transloco` pipe. */
export function t(key: string, params?: Record<string, unknown>): string {
  return service ? service.translate(key, params) : key;
}
