# Privacy policy

> The text the user can read in Profile → gear → **Política de privacitat** (`/tabs/privacy`).

**Status:** Draft. Not reviewed by a lawyer.

The text is **in English** (the rest of the app is in Catalan) and is in [privacy.page.html](../../loreapp-mobile/src/app/pages/privacy/privacy.page.html). **It describes what the code does**:
change it (and its date) when the app collects new data, uses a new provider or changes what happens on deletion or backups.

## Before publishing the app

- Say **who is responsible** (name or organisation) and give a **contact address**. Today it only says "the team that manages LoreApp".
- Publish it also at a **public web address** (the app stores ask for one) and let the user accept it when registering.
- Serve the API over **HTTPS**. Today it is plain HTTP, so the text deliberately does not claim encryption in transit.
- Section 11 promises to warn about important changes: there is no automatic way to do it yet.
- Have it reviewed (age limit of 14, legal bases, international transfers, providers' terms).
- Put back a section on **providers** (Google Cloud, Cloudinary, Firebase, Gmail, Apple iTunes Search) and transfers outside the EEA: it was removed on 27 November 2026, and the GDPR (art. 13) asks to say who receives the data.
