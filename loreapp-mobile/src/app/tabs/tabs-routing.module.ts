import { NgModule } from '@angular/core';
import { RouterModule, Routes } from '@angular/router';
import { TabsPage } from './tabs.page';

const routes: Routes = [
  {
    path: '',
    component: TabsPage,
    children: [
      {
        path: 'tab1',
        loadChildren: () => import('../tab1/tab1.module').then(m => m.Tab1PageModule)
      },
      {
        path: 'memories',
        loadChildren: () => import('../pages/memories/memories.module').then(m => m.MemoriesPageModule)
      },
      {
        path: 'group',
        loadChildren: () => import('../group/group.module').then(m => m.GroupPageModule)
      },
      {
        path: 'tab3',
        loadChildren: () => import('../tab3/tab3.module').then(m => m.Tab3PageModule)
      },
      {
        path: 'settings',
        loadChildren: () => import('../pages/settings/settings.module').then(m => m.SettingsPageModule)
      },
      {
        path: 'privacy',
        loadChildren: () => import('../pages/privacy/privacy.module').then(m => m.PrivacyPageModule)
      },
      {
        path: 'member/:groupId/:userId',
        loadChildren: () => import('../pages/member-profile/member-profile.module').then(m => m.MemberProfilePageModule)
      },
      {
        path: 'event/:id',
        loadChildren: () => import('../pages/event-detail/event-detail.module').then(m => m.EventDetailPageModule)
      },
      {
        path: '',
        redirectTo: '/tabs/tab1',
        pathMatch: 'full'
      }
    ]
  }
];

@NgModule({
  imports: [RouterModule.forChild(routes)],
})
export class TabsPageRoutingModule {}
