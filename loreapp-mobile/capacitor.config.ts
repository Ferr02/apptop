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
    SystemBars: { style: 'LIGHT' }
  }
};

export default config;
