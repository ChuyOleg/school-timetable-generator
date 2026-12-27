import { normalizeApiBaseUrl } from './runtime-config';

describe('normalizeApiBaseUrl', () => {
  it('preserves an HTTPS domain, port, and API path', () => {
    expect(normalizeApiBaseUrl({ apiBaseUrl: 'https://scheduler-dev.example.com:8443/api/' }))
      .toBe('https://scheduler-dev.example.com:8443/api/');
  });

  it('accepts and normalizes a same-origin absolute path for local development', () => {
    expect(normalizeApiBaseUrl({ apiBaseUrl: '/school-timetable-generator-api' }))
      .toBe('/school-timetable-generator-api/');
  });

  it('adds a trailing slash when it is missing', () => {
    expect(normalizeApiBaseUrl({ apiBaseUrl: 'http://api.example.com:8080/api' }))
      .toBe('http://api.example.com:8080/api/');
  });

  it('rejects missing, empty, or unsafe relative API URLs', () => {
    expect(() => normalizeApiBaseUrl(null)).toThrowError(/apiBaseUrl/);
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: '  ' })).toThrowError(/non-empty/);
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: 'api/' })).toThrowError(/absolute HTTP or HTTPS/);
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: '//api.example.com/' })).toThrowError(/absolute HTTP or HTTPS/);
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: '/api/?token=secret' })).toThrowError(/same-origin absolute path/);
  });

  it('rejects unsupported protocols and URL credentials or suffixes', () => {
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: 'ftp://api.example.com/' })).toThrowError(/HTTP or HTTPS/);
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: 'https://user:password@api.example.com/' }))
      .toThrowError(/credentials/);
    expect(() => normalizeApiBaseUrl({ apiBaseUrl: 'https://api.example.com/?token=secret' }))
      .toThrowError(/query string/);
  });
});
