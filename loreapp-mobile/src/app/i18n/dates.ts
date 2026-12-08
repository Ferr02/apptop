import { currentLanguage } from './i18n';
import { LANGUAGES } from './languages';

/** Every date the app shows goes through here, so it follows the chosen language. */
const locale = LANGUAGES.find(l => l.code === currentLanguage)!.locale;

export function formatDate(date: Date | string, options: Intl.DateTimeFormatOptions): string {
  return new Date(date).toLocaleDateString(locale, options);
}

/** "today", "3 days ago", "8 months ago": how long since an event's day. */
export function formatAgo(date: string, now = new Date()): string {
  const [year, month, day] = date.split('-').map(Number);
  const days = Math.round((Date.UTC(now.getFullYear(), now.getMonth(), now.getDate()) - Date.UTC(year, month - 1, day)) / 86_400_000);
  const relative = new Intl.RelativeTimeFormat(locale, { numeric: 'auto' });
  if (Math.abs(days) < 31) return capitalize(relative.format(-days, 'day'));
  if (Math.abs(days) < 365) return capitalize(relative.format(-Math.round(days / 30.44), 'month'));
  return capitalize(relative.format(-Math.floor(days / 365.25) || -1, 'year'));
}

export function formatTime(date: Date | string): string {
  return new Date(date).toLocaleTimeString(locale, { hour: '2-digit', minute: '2-digit' });
}

/** "31/12 18:30": when a vote or a nickname ends. */
export function formatDayAndTime(date: Date | string): string {
  return `${formatDate(date, { day: '2-digit', month: '2-digit' })} ${formatTime(date)}`;
}

export function capitalize(text: string): string {
  return text.charAt(0).toUpperCase() + text.slice(1);
}

/** The twelve month names, January first. */
export function monthNames(style: 'long' | 'short'): string[] {
  // 'LLLL' form (the month on its own): asking for the month alone gives "gener", not "de gener".
  const format = new Intl.DateTimeFormat(locale, { month: style });
  return Array.from({ length: 12 }, (_, month) => capitalize(format.format(new Date(2024, month, 1)).replace('.', '')));
}
