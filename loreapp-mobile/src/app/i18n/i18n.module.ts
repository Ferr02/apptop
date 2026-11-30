import { inject, isDevMode, NgModule, provideAppInitializer } from '@angular/core';
import { provideTransloco, Translation, TranslocoLoader, TranslocoModule, TranslocoService } from '@jsverse/transloco';
import { provideTranslocoMessageformat } from '@jsverse/transloco-messageformat';
import { forkJoin, of } from 'rxjs';
import { currentLanguage, useTranslator } from './i18n';
import { DEFAULT_LANGUAGE, LANGUAGES } from './languages';

/** The texts travel inside the app, so there is nothing to download and nothing flashes untranslated. */
class BundledLoader implements TranslocoLoader {
  getTranslation(code: string) {
    return of((LANGUAGES.find(l => l.code === code)?.translation ?? {}) as Translation);
  }
}

@NgModule({
  exports: [TranslocoModule],
  providers: [
    provideTransloco({
      config: {
        availableLangs: LANGUAGES.map(l => l.code),
        defaultLang: currentLanguage,
        fallbackLang: DEFAULT_LANGUAGE,
        missingHandler: { useFallbackTranslation: true },
        prodMode: !isDevMode(),
      },
      loader: BundledLoader,
    }),
    provideTranslocoMessageformat(),   // plurals: {count, plural, one {# comment} other {# comments}}
    provideAppInitializer(() => {
      const transloco = inject(TranslocoService);
      useTranslator(transloco);
      document.documentElement.lang = currentLanguage;
      return forkJoin([transloco.load(DEFAULT_LANGUAGE), transloco.load(currentLanguage)]);
    }),
  ],
})
export class I18nModule {}
