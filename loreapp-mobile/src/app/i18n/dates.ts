import { currentLanguage } from './i18n';
import { LANGUAGES } from './languages';

/** Every date the app shows goes through here, so it follows the chosen language. */
const locale = LANGUAGES.find(l => l.code === currentLanguage)!.locale;

export function formatDate(date: Date | string, options: Intl.DateTimeFormatOptions): string {
  return new Date(date).toLocaleDateString(locale, options);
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
