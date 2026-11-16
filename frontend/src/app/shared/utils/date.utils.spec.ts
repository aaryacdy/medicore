import { fromIsoDate, shortTime, toIsoDate } from './date.utils';

describe('date utils', () => {
  it('formats a local date as yyyy-MM-dd without shifting to UTC', () => {
    // 12 Nov 2026 at 00:30 local time must stay the 12th
    expect(toIsoDate(new Date(2026, 10, 12, 0, 30))).toBe('2026-11-12');
  });

  it('pads single-digit months and days', () => {
    expect(toIsoDate(new Date(2026, 0, 5))).toBe('2026-01-05');
  });

  it('parses an ISO date to local midnight', () => {
    const date = fromIsoDate('2026-11-12');
    expect(date.getFullYear()).toBe(2026);
    expect(date.getMonth()).toBe(10);
    expect(date.getDate()).toBe(12);
    expect(date.getHours()).toBe(0);
  });

  it('round-trips toIsoDate(fromIsoDate(x)) === x', () => {
    expect(toIsoDate(fromIsoDate('1990-04-12'))).toBe('1990-04-12');
  });

  it('shortens Java LocalTime strings to HH:mm', () => {
    expect(shortTime('09:30:00')).toBe('09:30');
    expect(shortTime(null)).toBe('');
  });
});
