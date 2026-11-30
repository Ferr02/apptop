import { Injectable } from '@angular/core';
import { ActionSheetController } from '@ionic/angular/lazy';
import { GroupService } from './group.service';
import { t } from '../i18n/i18n';

const STORAGE_KEY = 'selectedGroupId';

/**
 * The groups of the user and which one is selected. The Timeline and the Group tab share it, so
 * choosing a group in one is choosing it in the other.
 */
@Injectable({ providedIn: 'root' })
export class SelectedGroupService {
  groups: any[] = [];
  selected: any = null;
  loaded = false;
  connectionError = false;

  constructor(private groupService: GroupService, private actionSheetCtrl: ActionSheetController) {}

  /** Loads the groups again and keeps the selection if that group still exists (otherwise the first one). */
  refresh(done?: () => void) {
    this.groupService.getMyGroups().subscribe({
      next: (groups) => {
        this.connectionError = false;
        this.loaded = true;
        this.groups = groups;
        const wantedId = this.selected?.id ?? Number(localStorage.getItem(STORAGE_KEY));
        this.selected = groups.find(g => g.id === wantedId) ?? groups[0] ?? null;
        if (this.selected) localStorage.setItem(STORAGE_KEY, String(this.selected.id));
        done?.();
      },
      error: () => {
        this.connectionError = true;
        this.loaded = true;
        done?.();
      }
    });
  }

  select(group: any) {
    this.selected = group;
    localStorage.setItem(STORAGE_KEY, String(group.id));
  }

  /** Shows the list of groups; resolves to true if a different group was chosen. */
  async pick(onCreate?: () => void): Promise<boolean> {
    let changed = false;
    const sheet = await this.actionSheetCtrl.create({
      header: t('groups.choose'),
      buttons: [
        ...this.groups.map(g => ({
          text: g.id === this.selected?.id ? `✓ ${g.name}` : g.name,
          handler: () => {
            changed = g.id !== this.selected?.id;
            this.select(g);
          }
        })),
        ...(onCreate ? [{ text: t('groups.createNewOption'), handler: () => { setTimeout(onCreate); } }] : []),
        { text: t('common.cancel'), role: 'cancel' }
      ]
    });
    await sheet.present();
    await sheet.onDidDismiss();
    return changed;
  }

  /** Replaces a group (for example with its new photo) in the list and in the selection. */
  update(group: any) {
    this.groups = this.groups.map(g => (g.id === group.id ? group : g));
    if (this.selected?.id === group.id) this.selected = group;
  }

  reset() {
    this.groups = [];
    this.selected = null;
    this.loaded = false;
    this.connectionError = false;
  }
}
