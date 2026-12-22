import { Server, ShieldCheck, Zap } from 'lucide-react';
import { Card, CardDescription, CardHeader, CardTitle } from '@/components/ui/card';

const PARTS = [
  {
    icon: Server,
    color: 'text-indigo-500',
    title: 'Codes without a counter',
    text: 'Each server makes its own 40-bit IDs (time, server number, sequence). A reversible permutation turns them into 7-character codes that never collide and do not reveal their order.',
  },
  {
    icon: Zap,
    color: 'text-purple-500',
    title: 'Links spread over databases',
    text: 'A consistent-hash ring decides which PostgreSQL shard holds a code. Adding a third shard moves about a third of the links instead of nearly all of them.',
  },
  {
    icon: ShieldCheck,
    color: 'text-pink-500',
    title: 'Redirects that survive failures',
    text: 'Popular links are answered from Redis. If Redis, Kafka or a replica stops, circuit breakers route around it and redirects keep working.',
  },
];

export function HowItWorks() {
  return (
    <section className="pt-10 border-t border-border/50 text-left" aria-labelledby="how-it-works">
      <div className="mb-6 text-center">
        <h2 id="how-it-works" className="text-xl font-bold tracking-tight">How it works</h2>
        <p className="text-sm text-muted-foreground">
          The full system runs on Docker Compose. This demo is one free server with a Redis cache, so links are cleared when it restarts.{' '}
          <a className="underline hover:text-foreground" href="https://github.com/Deepanshu954/distributed-url-shortener#readme" target="_blank" rel="noreferrer">
            Read more on GitHub
          </a>
        </p>
      </div>
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
        {PARTS.map(({ icon: Icon, color, title, text }) => (
          <Card key={title} className="bg-card/50 border-border/60">
            <CardHeader className="pb-4">
              <Icon className={`h-5 w-5 mb-2.5 ${color}`} aria-hidden="true" />
              <CardTitle className="text-sm font-semibold">{title}</CardTitle>
              <CardDescription className="text-xs">{text}</CardDescription>
            </CardHeader>
          </Card>
        ))}
      </div>
    </section>
  );
}
