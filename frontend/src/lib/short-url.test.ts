import { afterEach, describe, expect, it, vi } from 'vitest';
import { getDirectShortUrl } from './short-url';

describe('getDirectShortUrl', () => {
  afterEach(() => {
    vi.unstubAllEnvs();
  });

  it('uses the host returned by the API', () => {
    expect(getDirectShortUrl('aB3xK9q', 'https://tinyscale.me/aB3xK9q')).toBe('https://tinyscale.me/aB3xK9q');
  });

  it('falls back to the configured API host when the frontend is hosted separately', () => {
    vi.stubEnv('VITE_API_BASE_URL', 'https://tinyscale-api.onrender.com/');
    expect(getDirectShortUrl('aB3xK9q')).toBe('https://tinyscale-api.onrender.com/aB3xK9q');
  });

  it('falls back to the current host when no API host is configured', () => {
    vi.stubEnv('VITE_API_BASE_URL', '');
    // Dev ports (3000/5173) are dropped: redirects go through the nginx gateway on port 80.
    expect(getDirectShortUrl('aB3xK9q')).toBe(`${window.location.protocol}//${window.location.hostname}/aB3xK9q`);
  });
});
