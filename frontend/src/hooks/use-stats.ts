import { useQuery } from '@tanstack/react-query';
import { api } from '@/lib/api';

export interface LinkStats {
  shortCode: string;
  clickCount: number;
  lastClickAt?: string | null;
  lastReferrer?: string | null;
  /** UTC days with clicks in the last 30 days, oldest first. */
  daily: { day: string; clicks: number }[];
}

/** `live` asks again every 10 seconds, while the page is visible. */
export const useLinkStats = (code: string, { live = false } = {}) =>
  useQuery({
    queryKey: ['stats', code],
    queryFn: async () => (await api.get<LinkStats>(`/api/links/${code}/stats`)).data,
    enabled: !!code,
    staleTime: 10_000,
    refetchInterval: live ? 10_000 : false,
  });
