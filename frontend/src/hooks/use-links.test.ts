import { describe, it, expect, beforeEach } from 'vitest';
import { getLocalLinks, manageHeaders, saveLocalLink } from './use-links';

const link = { shortCode: 'abc1234', shortUrl: 'https://s/abc1234', longUrl: 'https://a.example', createdAt: '2026-01-01T00:00:00Z', expiresAt: null };

describe('local links and manage tokens', () => {
  beforeEach(() => localStorage.clear());

  it('keeps the token from creation when later responses carry none', () => {
    saveLocalLink({ ...link, manageToken: 'secret' });
    saveLocalLink({ ...link, longUrl: 'https://b.example' }); // e.g. an update response
    expect(getLocalLinks()[0]).toMatchObject({ longUrl: 'https://b.example', manageToken: 'secret' });
    expect(manageHeaders('abc1234')).toEqual({ 'X-Manage-Token': 'secret' });
  });

  it('sends no header for links created elsewhere', () => {
    expect(manageHeaders('unknown')).toEqual({});
  });
});
