import { BarChart3, Clock, Globe, MousePointerClick } from 'lucide-react';
import { Card, CardContent, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';
import type { LinkStats } from '@/hooks/use-stats';
import { fillDays } from '@/lib/daily-clicks';

const DAYS = 30;
const dayLabel = (day: string) =>
  new Intl.DateTimeFormat('default', { day: 'numeric', month: 'short', timeZone: 'UTC' }).format(new Date(`${day}T00:00:00Z`));

/** One bar per day. Plain elements: a chart library would be the largest part of the page. */
function DailyBars({ daily }: { daily: LinkStats['daily'] }) {
  const days = fillDays(daily, DAYS);
  const max = Math.max(1, ...days.map((d) => d.clicks));
  return (
    <figure>
      <div className="flex justify-between text-xs text-muted-foreground mb-1"><span>{max}</span></div>
      <ol className="flex items-end gap-[3px] h-36 border-b border-t border-border/60" aria-label={`Clicks per day, last ${DAYS} days`}>
        {days.map(({ day, clicks }) => (
          <li key={day} className="flex-1 h-full flex items-end group" title={`${dayLabel(day)}: ${clicks}`}>
            <span className="sr-only">{`${dayLabel(day)}: ${clicks} clicks`}</span>
            <span
              aria-hidden="true"
              className={`w-full rounded-t-sm ${clicks ? 'bg-indigo-500 group-hover:bg-purple-500' : 'bg-muted'}`}
              style={{ height: clicks ? `${Math.max(4, (clicks / max) * 100)}%` : '2px' }}
            />
          </li>
        ))}
      </ol>
      <figcaption className="flex justify-between text-xs text-muted-foreground mt-1.5">
        <span>{dayLabel(days[0].day)}</span>
        <span>Today (UTC)</span>
      </figcaption>
    </figure>
  );
}

export function StatsChart({ stats }: { stats: LinkStats }) {
  return (
    <div className="space-y-4">
      <div className="grid grid-cols-2 gap-3">
        <Card className="p-4 bg-card/60 border-border/80">
          <div className="flex items-center gap-2 text-indigo-500 mb-1">
            <MousePointerClick className="h-4 w-4" aria-hidden="true" />
            <span className="text-xs font-semibold text-muted-foreground">Total clicks</span>
          </div>
          <p className="text-2xl sm:text-3xl font-extrabold text-foreground">{stats.clickCount}</p>
        </Card>
        <Card className="p-4 bg-card/60 border-border/80">
          <div className="flex items-center gap-2 text-purple-500 mb-1">
            <Globe className="h-4 w-4" aria-hidden="true" />
            <span className="text-xs font-semibold text-muted-foreground">Last referrer</span>
          </div>
          <p className="text-sm font-semibold truncate text-foreground mt-1" title={stats.lastReferrer || undefined}>
            {stats.lastReferrer || 'None (opened directly)'}
          </p>
        </Card>
      </div>

      <Card className="bg-card/80 border-border/80">
        <CardHeader className="pb-2">
          <CardTitle className="text-base font-bold flex items-center gap-2">
            <BarChart3 className="h-4 w-4 text-indigo-500" aria-hidden="true" />
            Clicks per day
          </CardTitle>
          <CardDescription className="text-xs flex items-center gap-1.5 mt-1">
            <Clock className="h-3.5 w-3.5" aria-hidden="true" />
            {stats.lastClickAt
              ? `Last click: ${new Intl.DateTimeFormat('default', { dateStyle: 'medium', timeStyle: 'short' }).format(new Date(stats.lastClickAt))}`
              : 'No clicks yet'}
          </CardDescription>
        </CardHeader>
        <CardContent>
          <DailyBars daily={stats.daily} />
        </CardContent>
      </Card>
    </div>
  );
}
