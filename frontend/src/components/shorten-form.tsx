import { useState } from 'react';
import { useForm } from 'react-hook-form';
import { zodResolver } from '@hookform/resolvers/zod';
import { ArrowRight, ChevronDown, ChevronUp } from 'lucide-react';
import { toast } from 'sonner';
import { z } from 'zod';
import { Button } from '@/components/ui/button';
import { Card, CardContent } from '@/components/ui/card';
import { Input } from '@/components/ui/input';
import { useCreateLink, type LinkItem } from '@/hooks/use-links';
import { aliasSchema, normalizeUrl } from '@/lib/validators';

const formSchema = z.object({
  longUrl: z
    .string()
    .min(1, 'Please enter a web address to shorten')
    .max(8192, 'URL is too long')
    .refine((val) => {
      try {
        const u = new URL(normalizeUrl(val));
        return u.protocol === 'http:' || u.protocol === 'https:';
      } catch {
        return false;
      }
    }, 'Invalid web address (e.g. google.com or https://example.com)'),
  customAlias: aliasSchema.optional().or(z.literal('')),
  ttl: z.string().optional(),
});

type FormValues = {
  longUrl: string;
  customAlias?: string;
  ttl?: string;
};

/** Long URL, optional alias and expiry. */
export function ShortenForm({ onCreated }: { onCreated: (link: LinkItem) => void }) {
  const [showAdvanced, setShowAdvanced] = useState(false);
  const createLink = useCreateLink();
  const {
    register,
    handleSubmit,
    reset,
    formState: { errors, isSubmitting },
  } = useForm<FormValues>({
    resolver: zodResolver(formSchema),
    defaultValues: {
      longUrl: '',
      customAlias: '',
      ttl: 'none',
    },
  });

  const onSubmit = async (data: FormValues) => {
    try {
      const payload: { longUrl: string; customAlias?: string; ttlSeconds?: number } = {
        longUrl: normalizeUrl(data.longUrl),
      };

      if (data.customAlias && data.customAlias.trim()) {
        payload.customAlias = data.customAlias.trim();
      }

      if (data.ttl === '1h') payload.ttlSeconds = 3600;
      else if (data.ttl === '24h') payload.ttlSeconds = 86400;
      else if (data.ttl === '7d') payload.ttlSeconds = 604800;
      else if (data.ttl === '30d') payload.ttlSeconds = 2592000;

      const idempotencyKey = typeof crypto !== 'undefined' && crypto.randomUUID
        ? crypto.randomUUID()
        : String(Date.now());

      // One key per submit: automatic retries (e.g. while the API wakes up) can't create duplicates.
      const newLink = await createLink.mutateAsync({ ...payload, idempotencyKey });
      onCreated(newLink);
      toast.success('Short link generated successfully!');
      reset();
    } catch (err: unknown) {
      const error = err as { response?: { data?: { error?: string }; status?: number } };
      const msg = error.response?.data?.error || 'Failed to shorten URL. Please check input.';
      toast.error(msg);
    }
  };

  return (
    <Card className="w-full max-w-2xl mx-auto shadow-2xl border-indigo-500/20 bg-card/80 backdrop-blur-sm">
      <CardContent className="p-4 sm:p-6 space-y-4">
        <form onSubmit={handleSubmit(onSubmit)} className="space-y-3">
          <div className="flex flex-col sm:flex-row gap-2">
            <Input
              type="text"
              aria-label="Long URL"
              placeholder="Paste your long link here (e.g. https://github.com)..."
              className="h-14 text-base sm:text-lg bg-background/80 border-border/80 focus-visible:ring-2 focus-visible:ring-indigo-500 px-4"
              {...register('longUrl')}
            />
            <Button
              type="submit"
              size="lg"
              className="h-14 px-8 text-base font-semibold shrink-0 bg-linear-to-r from-indigo-600 to-purple-600 hover:from-indigo-500 hover:to-purple-500 text-white shadow-lg shadow-indigo-500/25"
              disabled={isSubmitting}
            >
              {isSubmitting ? 'Shortening...' : 'Shorten'}
              <ArrowRight className="ml-2 h-5 w-5" />
            </Button>
          </div>

          {errors.longUrl && (
            <p className="text-sm text-destructive text-left px-1 font-medium">{errors.longUrl.message}</p>
          )}

          {/* Advanced Options Toggle */}
          <div className="text-left">
            <button
              type="button"
              aria-expanded={showAdvanced}
              onClick={() => setShowAdvanced(!showAdvanced)}
              className="inline-flex items-center gap-1 text-xs text-muted-foreground hover:text-foreground font-medium transition-colors"
            >
              {showAdvanced ? <ChevronUp className="h-3.5 w-3.5" /> : <ChevronDown className="h-3.5 w-3.5" />}
              {showAdvanced ? 'Hide advanced settings' : 'Custom alias & expiration options'}
            </button>
          </div>

          {showAdvanced && (
            <div className="pt-2 border-t border-border/50 grid grid-cols-1 sm:grid-cols-2 gap-3 text-left">
              <div>
                <label htmlFor="custom-alias" className="text-xs font-semibold text-muted-foreground mb-1 block">
                    Custom alias (optional)
                </label>
                <Input
                  id="custom-alias"
                  type="text"
                  placeholder="e.g. my-project-v2"
                  className="h-10 text-sm bg-background/50"
                  {...register('customAlias')}
                />
                {errors.customAlias && (
                  <p className="text-xs text-destructive mt-1">{errors.customAlias.message}</p>
                )}
              </div>

              <div>
                <label htmlFor="expiry" className="text-xs font-semibold text-muted-foreground mb-1 block">
                    Expires
                </label>
                <select
                  id="expiry"
                  className="w-full h-10 rounded-md border border-input bg-background/50 px-3 py-1 text-sm shadow-xs focus-visible:outline-hidden focus-visible:ring-1 focus-visible:ring-ring"
                  {...register('ttl')}
                >
                  <option value="none">Never expires</option>
                  <option value="1h">1 Hour</option>
                  <option value="24h">24 Hours</option>
                  <option value="7d">7 Days</option>
                  <option value="30d">30 Days</option>
                </select>
              </div>
            </div>
          )}
        </form>
      </CardContent>
    </Card>
  );
}
