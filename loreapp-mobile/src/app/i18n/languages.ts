import en from './translations/en.json';
import ca from './translations/ca.json';

/**
 * The languages of the app. To add one: copy translations/en.json to translations/<code>.json, translate it and add a
 * line here (and the server's messages_<code>.properties). See docs/features/languages.md.
 */
export const LANGUAGES = [
  { code: 'en', name: 'English', locale: 'en-GB', translation: en },
  { code: 'ca', name: 'Valencià', locale: 'ca-ES', translation: ca },
];

/** The base language: it has every text, and is what shows when another one lacks it. */
export const DEFAULT_LANGUAGE = 'en';
