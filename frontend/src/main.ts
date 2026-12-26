import { platformBrowserDynamic } from '@angular/platform-browser-dynamic';

import { AppModule } from './app/app.module';
import { loadRuntimeConfiguration } from './app/config/runtime-config';

async function bootstrap(): Promise<void> {
  await loadRuntimeConfiguration();
  await platformBrowserDynamic().bootstrapModule(AppModule);
}

bootstrap().catch(err => {
  console.error('Application startup failed:', err);
  const root = document.querySelector('app-root');
  if (root) {
    root.textContent = 'The application could not load its runtime configuration.';
  }
});
