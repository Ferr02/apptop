import type { CapacitorConfig } from '@capacitor/cli';

const config: CapacitorConfig = {
  appId: 'com.loreapp.app',
  appName: 'LoreApp',
  webDir: 'www',
  server: {
    androidScheme: 'http',
    cleartext: true
  },
  plugins: {
    // The app is always light: dark system-bar icons, even when the phone uses its dark theme.
    SystemBars: { style: 'LIGHT' },
    // When Firebase hands a notification to the running app (open, or in some cases in the background) Android shows
    // nothing by itself: this makes the plugin show it, so it never gets lost.
    PushNotifications: { presentationOptions: ['badge', 'sound', 'alert'] }
  }
};

export default config;
