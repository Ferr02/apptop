import { t } from '../i18n/i18n';

/** Message to show for a failed request: the server's own message when there is one. */
export function apiErrorMessage(err: any, fallback: string): string {
  if (err?.status === 0) return t('errors.noConnection');
  return err?.error?.message || fallback;
}
