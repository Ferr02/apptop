import { ChangeDetectionStrategy, Component } from '@angular/core';

/**
 * The privacy policy. It is plain text in the template: when what the app collects, where it keeps it or who it passes it to
 * changes, this page has to change with it (and its date).
 */
@Component({
  selector: 'app-privacy',
  templateUrl: 'privacy.page.html',
  styleUrls: ['privacy.page.scss'],
  standalone: false,
  changeDetection: ChangeDetectionStrategy.Eager,
})
export class PrivacyPage {
  // The strip under the tab bar takes the flat colour of this page.
  ionViewWillEnter() { document.body.classList.add('flat-bg'); }
  ionViewWillLeave() { document.body.classList.remove('flat-bg'); }
}
