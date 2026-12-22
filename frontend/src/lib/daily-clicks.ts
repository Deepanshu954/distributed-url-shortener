export interface DayClicks {
  day: string;
  clicks: number;
}

/** The last `days` UTC days up to today, with zeros for the days the server left out. */
export function fillDays(daily: DayClicks[], days: number, now = new Date()): DayClicks[] {
  const clicksOn = new Map(daily.map((d) => [d.day, d.clicks]));
  return Array.from({ length: days }, (_, i) => {
    const date = new Date(Date.UTC(now.getUTCFullYear(), now.getUTCMonth(), now.getUTCDate() - (days - 1 - i)));
    const day = date.toISOString().slice(0, 10);
    return { day, clicks: clicksOn.get(day) ?? 0 };
  });
}
