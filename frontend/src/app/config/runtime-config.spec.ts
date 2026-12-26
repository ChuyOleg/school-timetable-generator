import { normalizeApiBaseUrl } from './runtime-config';

describe('normalizeApiBaseUrl', () => {
  it('preserves an HTTPS domain, port, and API path', () => {
    expect(normalizeApiBaseUrl({ apiBaseUrl: 'https://scheduler-dev.example.com:8443/api/' }))
      .toBe('https://scheduler-dev.example.com:8443/api/');
  });

  it('adds a trailing slash when it is missing', () => {
    expect(normalizeApiBaseUrl({ apiBaseUrl: 'http://localhost:8080/api' }))
      .toBe('http://localhost:8080/api/');
  });

  it('rejects missing, empty, or relative API URLs', () => {
    expect(() => normalizeApiBaseUrl(null)).toThrowError(/apiBaseUrl/);
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: '  ' })).toThrowError(/non-empty/);
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: '/api/' })).toThrowError(/absolute HTTP or HTTPS/);
  });

  it('rejects unsupported protocols and URL credentials or suffixes', () => {
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: 'ftp://api.example.com/' })).toThrowError(/HTTP or HTTPS/);
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: 'https://user:password@api.example.com/' }))
      .toThrowError(/credentials/);
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: 'https://api.example.com/?token=secret' }))
      .toThrowError(/query string/);
  });
});
