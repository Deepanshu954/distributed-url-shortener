import { useState } from 'react';
import { CreatedLinkCard } from '@/components/created-link-card';
import { HowItWorks } from '@/components/how-it-works';
import { RecentLinks } from '@/components/recent-links';
import { ShortenForm } from '@/components/shorten-form';
import { getLocalLinks, type LinkItem } from '@/hooks/use-links';

export default function Landing() {
  const [created, setCreated] = useState<LinkItem | null>(null);
  const recent = getLocalLinks(); // the form has stored a new link before it reports it

  return (
    <div className="flex flex-col items-center justify-center min-h-[calc(100vh-4rem)] text-center px-4 py-12 sm:py-20 relative overflow-hidden">
      {/* Background glow */}
      <div className="absolute top-1/4 left-1/2 -translate-x-1/2 -translate-y-1/2 w-[600px] h-[350px] bg-gradient-to-tr from-indigo-500/10 via-purple-500/15 to-pink-500/10 blur-[120px] pointer-events-none rounded-full" />

      <div className="max-w-4xl space-y-10 relative z-10 w-full">
        <div className="space-y-4">
          <h1 className="text-4xl sm:text-6xl md:text-7xl font-extrabold tracking-tight leading-[1.1]">
            Shorten a link. <br />
            <span className="bg-gradient-to-r from-indigo-500 via-purple-500 to-pink-500 bg-clip-text text-transparent">
              Count every click.
            </span>
          </h1>
          <p className="text-lg sm:text-xl text-muted-foreground max-w-2xl mx-auto">
            7-character links with click statistics, QR codes and optional expiry. No account needed.
          </p>
        </div>
        <ShortenForm onCreated={setCreated} />
        {created && <CreatedLinkCard key={created.shortCode} link={created} />}
        {recent.length > 0 && <RecentLinks links={recent} />}
        <HowItWorks />
      </div>
    </div>
  );
}
