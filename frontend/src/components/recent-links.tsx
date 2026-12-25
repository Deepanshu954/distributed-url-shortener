import { Link } from 'react-router-dom';
import { BarChart3, Check, Copy, ExternalLink } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { useCopy } from '@/hooks/use-copy';
import type { LinkItem } from '@/hooks/use-links';
import { formatShortUrlDisplay, getDirectShortUrl } from '@/lib/short-url';

/** The last three links created in this browser. */
export function RecentLinks({ links }: { links: LinkItem[] }) {
  const { copied, copy } = useCopy();
  return (
    <div className="pt-4 w-full max-w-2xl mx-auto text-left space-y-3">
      <div className="flex items-center justify-between">
        <h2 className="text-base font-bold tracking-tight">Your Recent Links</h2>
        <Link to="/dashboard" className="text-xs text-primary hover:underline font-medium">
          View All in Dashboard →
        </Link>
      </div>
      <div className="space-y-2">
        {links.slice(0, 3).map((link) => {
          const url = getDirectShortUrl(link.shortCode, link.shortUrl);
            const isCopied = copied === url;
          return (
            <div
              key={link.shortCode}
              className="flex items-center justify-between p-3.5 rounded-lg border border-border/80 bg-card hover:border-border transition-colors text-card-foreground shadow-xs"
            >
              <div className="flex flex-col overflow-hidden mr-3">
                <a
                  href={url}
                  target="_blank"
                  rel="noreferrer"
                  className="font-semibold text-primary text-sm hover:underline flex items-center gap-1.5"
                >
                  <span className="break-all">{formatShortUrlDisplay(link.shortCode, link.shortUrl)}</span>
                  <ExternalLink className="h-3 w-3 shrink-0 opacity-70" />
                </a>
                <span className="text-xs text-muted-foreground truncate mt-0.5" title={link.longUrl}>
                  {link.longUrl}
                </span>
              </div>
              <div className="flex items-center gap-1.5 shrink-0">
                <Button
                  variant={isCopied ? 'default' : 'outline'}
                  size="sm"
                  onClick={() => copy(url)}
                  aria-label={`Copy ${link.shortCode}`}
                  className="h-8 px-2.5 text-xs gap-1"
                >
                  {isCopied ? <Check className="h-3.5 w-3.5" /> : <Copy className="h-3.5 w-3.5" />}
                  <span className="hidden sm:inline">{isCopied ? 'Copied' : 'Copy'}</span>
                </Button>
                <Button variant="ghost" size="sm" asChild className="h-8 px-2.5 text-xs">
                  <Link to={`/links/${link.shortCode}`} aria-label={`Statistics of ${link.shortCode}`}>
                    <BarChart3 className="h-3.5 w-3.5" />
                  </Link>
                </Button>
              </div>
            </div>
          );
        })}
      </div>
    </div>
  );
}
