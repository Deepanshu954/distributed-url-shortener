import { describe, expect, it } from 'vitest';
import { fillDays } from './daily-clicks';

describe('fillDays', () => {
  it('fills the gaps and ends today, in UTC', () => {
    const now = new Date('2026-03-01T23:30:00-05:00'); // already 2 March in UTC
    expect(fillDays([{ day: '2026-02-28', clicks: 4 }, { day: '2026-01-01', clicks: 9 }], 4, now)).toEqual([
      { day: '2026-02-27', clicks: 0 },
      { day: '2026-02-28', clicks: 4 },
      { day: '2026-03-01', clicks: 0 },
      { day: '2026-03-02', clicks: 0 },
    ]);
  });
});
