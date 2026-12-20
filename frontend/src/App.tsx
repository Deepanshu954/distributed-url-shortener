import { lazy, Suspense } from 'react';
import { HashRouter, Routes, Route, Navigate } from 'react-router-dom';
import { NavBar } from '@/components/nav-bar';
import { Toaster } from '@/components/ui/sonner';

import Landing from '@/pages/landing';

// The landing page ships in the main bundle; the other pages (and recharts,
// which only the link page uses) load on demand.
const Dashboard = lazy(() => import('@/pages/dashboard'));
const LinkDetail = lazy(() => import('@/pages/link-detail'));
const RedirectHandler = lazy(() => import('@/pages/redirect-handler'));
const NotFound = lazy(() => import('@/pages/not-found'));

function PageLoading() {
  return (
    <div className="flex justify-center py-24" role="status" aria-label="Loading page">
      <div className="h-8 w-8 animate-spin rounded-full border-2 border-indigo-500 border-t-transparent" />
    </div>
  );
}

import { ErrorBoundary } from '@/components/error-boundary';

export default function App() {
  return (
    <ErrorBoundary>
      <HashRouter>
        <div className="min-h-screen flex flex-col bg-background font-sans antialiased selection:bg-indigo-500 selection:text-white">
          <NavBar />
          <main className="flex-1">
            <Suspense fallback={<PageLoading />}>
            <Routes>
              <Route path="/" element={<Landing />} />
              <Route path="/dashboard" element={<Dashboard />} />
              <Route path="/links/new" element={<Navigate to="/" replace />} />
              <Route path="/links/:code" element={<LinkDetail />} />
              <Route path="/:code" element={<RedirectHandler />} />
              <Route path="*" element={<NotFound />} />
            </Routes>
            </Suspense>
          </main>
          <footer className="py-6 border-t border-border/40 mt-auto text-center text-sm text-muted-foreground bg-muted/20">
            <div className="container mx-auto px-4">
              <p className="flex items-center justify-center gap-2 flex-wrap text-xs">
                <span>TinyScale Distributed Engine</span>
                <span>•</span>
                <span>40-bit Snowflake IDs</span>
                <span>•</span>
                <span>Murmur3 Consistent Hash Ring</span>
                <span>•</span>
                <a
                  href="https://github.com/Deepanshu954/distributed-url-shortener"
                  className="font-medium underline hover:text-foreground"
                  target="_blank"
                  rel="noreferrer"
                >
                  GitHub
                </a>
              </p>
            </div>
          </footer>
          <Toaster position="top-right" richColors />
        </div>
      </HashRouter>
    </ErrorBoundary>
  );
}
