import { registerLocaleData } from '@angular/common';
import localeEnGb from '@angular/common/locales/en-GB';
import { bootstrapApplication } from '@angular/platform-browser';
import { App } from './app/app';
import { appConfig } from './app/app.config';

// Enables UK formats for the date pipe: {{ value | date }} → "12 Nov 2026"
registerLocaleData(localeEnGb);

bootstrapApplication(App, appConfig).catch((error) => console.error(error));
