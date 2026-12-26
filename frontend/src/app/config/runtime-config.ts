import { Constants } from './constants';

export async function loadRuntimeConfiguration(): Promise<void> {
  const response = await fetch('/assets/runtime-config.json', { cache: 'no-store' });
  if (!response.ok) {
    throw new Error(`Runtime configuration request failed with HTTP ${response.status}`);
  }

  const runtimeConfig: unknown = await response.json();
  Constants.API_BASE_URL = normalizeApiBaseUrl(runtimeConfig);
}

export function normalizeApiBaseUrl(runtimeConfig: unknown): string {
  if (!runtimeConfig || typeof runtimeConfig !== 'object' || !('apiBaseUrl' in runtimeConfig)) {
    throw new Error('Runtime configuration must contain an apiBaseUrl string');
  }

  const apiBaseUrl = (runtimeConfig as { apiBaseUrl: unknown }).apiBaseUrl;
  if (typeof apiBaseUrl !== 'string' || apiBaseUrl.trim() === '') {
    throw new Error('Runtime configuration must contain a non-empty apiBaseUrl string');
  }

  const configuredApiBaseUrl = apiBaseUrl.trim();
  if (configuredApiBaseUrl.startsWith('/') && !configuredApiBaseUrl.startsWith('//')) {
    const sameOriginBaseUrl = new URL(configuredApiBaseUrl, 'http://same-origin.invalid');
    if (sameOriginBaseUrl.origin !== 'http://same-origin.invalid'
      || sameOriginBaseUrl.search
      || sameOriginBaseUrl.hash) {
      throw new Error('A relative runtime apiBaseUrl must be a same-origin absolute path without a query or fragment');
    }

    return sameOriginBaseUrl.pathname.endsWith('/')
      ? sameOriginBaseUrl.pathname
      : `${sameOriginBaseUrl.pathname}/`;
  }

  let parsedApiBaseUrl: URL;
  try {
    parsedApiBaseUrl = new URL(configuredApiBaseUrl);
  } catch {
    throw new Error('Runtime apiBaseUrl must be an absolute HTTP or HTTPS URL');
  }

  if (parsedApiBaseUrl.protocol !== 'http:' && parsedApiBaseUrl.protocol !== 'https:') {
    throw new Error('Runtime apiBaseUrl must use HTTP or HTTPS');
  }
  if (parsedApiBaseUrl.username || parsedApiBaseUrl.password || parsedApiBaseUrl.search || parsedApiBaseUrl.hash) {
    throw new Error('Runtime apiBaseUrl must not contain credentials, a query string, or a fragment');
  }

  return parsedApiBaseUrl.href.endsWith('/')
    ? parsedApiBaseUrl.href
    : `${parsedApiBaseUrl.href}/`;
}
