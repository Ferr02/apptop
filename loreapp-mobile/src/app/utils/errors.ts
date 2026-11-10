/** Message to show for a failed request: the server's own message when there is one. */
export function apiErrorMessage(err: any, fallback: string): string {
  if (err?.status === 0) return 'No es pot connectar amb el servidor (revisa el cable i que el backend estiga en marxa)';
  return err?.error?.message || fallback;
}
