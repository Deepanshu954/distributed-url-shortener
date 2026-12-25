import { useState } from 'react';
import { Link } from 'react-router-dom';
import { BarChart3, Check, Copy, ExternalLink, Link as LinkIcon, QrCode as QrIcon } from 'lucide-react';
import { QrCode } from '@/components/qr-code';
import { Button } from '@/components/ui/button';
import { Card, CardContent, CardHeader } from '@/components/ui/card';
import { useCopy } from '@/hooks/use-copy';
import type { LinkItem } from '@/hooks/use-links';
import { formatShortUrlDisplay, getDirectShortUrl } from '@/lib/short-url';

/** The link that was just created. */
export function CreatedLinkCard({ link }: { link: LinkItem }) {
  const [showQr, setShowQr] = useState(false);
  const { copied, copy } = useCopy();
  const url = getDirectShortUrl(link.shortCode, link.shortUrl);
  return (
    <Card className="w-full max-w-2xl mx-auto border-emerald-500/30 bg-emerald-500/5 shadow-xl text-left overflow-hidden animate-in fade-in slide-in-from-top-4 duration-300">
      <CardHeader className="pb-3 border-b border-emerald-500/20">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2 text-emerald-500 font-semibold text-sm">
            <Check className="h-4 w-4" /> Link Shortened Successfully!
          </div>
        </div>
      </CardHeader>
      <CardContent className="p-4 sm:p-6 space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 p-3 rounded-lg bg-background border border-border/80">
          <div className="flex items-center gap-3 overflow-hidden">
            <div className="hidden sm:flex h-10 w-10 rounded-lg bg-indigo-500/10 text-indigo-500 items-center justify-center shrink-0">
              <LinkIcon className="h-5 w-5" />
            </div>
            <div className="overflow-hidden">
              <a
                href={url}
                target="_blank"
                rel="noreferrer"
                className="font-bold text-lg text-primary hover:underline flex items-center gap-1.5"
              >
                <span className="break-all">{formatShortUrlDisplay(link.shortCode, link.shortUrl)}</span>
                <ExternalLink className="h-4 w-4 shrink-0 opacity-70" />
              </a>
              <p className="text-xs text-muted-foreground truncate" title={link.longUrl}>
                {link.longUrl}
              </p>
            </div>
          </div>

          <div className="flex items-center gap-2 shrink-0">
            <Button
              variant={copied === url ? 'default' : 'secondary'}
              size="sm"
              onClick={() => copy(url)}
              className="gap-1.5"
            >
              {copied === url ? <Check className="h-4 w-4" /> : <Copy className="h-4 w-4" />}
              {copied === url ? 'Copied' : 'Copy'}
            </Button>

            <Button
              variant="outline"
              size="sm"
              onClick={() => setShowQr(!showQr)}
              className="gap-1.5"
            >
              <QrIcon className="h-4 w-4" /> QR
            </Button>

            <Button variant="ghost" size="sm" asChild className="gap-1.5">
              <Link to={`/links/${link.shortCode}`}>
                <BarChart3 className="h-4 w-4" /> Stats
              </Link>
            </Button>
          </div>
        </div>

        {showQr && <QrCode url={url} code={link.shortCode} size={180} />}
      </CardContent>
    </Card>
  );
}
