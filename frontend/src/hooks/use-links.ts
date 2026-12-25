import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { api } from '@/lib/api';

export interface LinkItem {
  shortCode: string;
  shortUrl: string;
  longUrl: string;
  createdAt: string;
  expiresAt: string | null;
  customAlias?: boolean;
  /** Returned once, on creation. Kept only in this browser; needed to edit or delete. */
  manageToken?: string | null;
}

// The links created in this browser, with their manage tokens. There are no
// accounts, and the server does not list other people's links.
export const getLocalLinks = (): LinkItem[] => {
  try {
    return JSON.parse(localStorage.getItem('my_shortened_links') || '[]');
  } catch {
    return [];
  }
};

export const saveLocalLink = (link: LinkItem) => {
  try {
    const list = getLocalLinks();
    const previous = list.find((l) => l.shortCode === link.shortCode);
    // Responses after creation carry no token: keep the one saved at creation.
    const merged = { ...link, manageToken: link.manageToken ?? previous?.manageToken ?? null };
    const updated = [merged, ...list.filter((l) => l.shortCode !== link.shortCode)].slice(0, 100);
    localStorage.setItem('my_shortened_links', JSON.stringify(updated));
  } catch (err) {
    console.error('Failed to save to localStorage', err);
  }
};

export const removeLocalLink = (code: string) => {
  try {
    const list = getLocalLinks();
    localStorage.setItem('my_shortened_links', JSON.stringify(list.filter((l) => l.shortCode !== code)));
  } catch (err) {
    console.error('Failed to remove from localStorage', err);
  }
};

/** Error text for edit/delete failures; 403 means this browser lacks the link's token. */
export const manageErrorMessage = (err: unknown, fallback: string): string => {
  const status = (err as { response?: { status?: number } }).response?.status;
  return status === 403 ? 'Only the browser that created this link can change it' : fallback;
};

/** X-Manage-Token header for a link created in this browser, if any. */
export const manageHeaders = (code: string): Record<string, string> => {
  const token = getLocalLinks().find((l) => l.shortCode === code)?.manageToken;
  return token ? { 'X-Manage-Token': token } : {};
};

export const useLink = (code: string) => {
  return useQuery({
    queryKey: ['link', code],
    queryFn: async () => {
      const { data } = await api.get<LinkItem>(`/api/links/${code}`);
      return data;
    },
    enabled: !!code,
  });
};

export const useCreateLink = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (payload: {
      longUrl: string;
      customAlias?: string;
      ttlSeconds?: number;
      expiresAt?: string;
      idempotencyKey?: string;
    }) => {
      const { idempotencyKey, ...rest } = payload;
      const headers: Record<string, string> = {};
      if (idempotencyKey) {
        headers['Idempotency-Key'] = idempotencyKey;
      }
      const { data } = await api.post<LinkItem>('/api/shorten', rest, { headers });
      saveLocalLink(data);
      return data;
    },
    onSuccess: () => {
      queryClient.invalidateQueries({ queryKey: ['links'] });
    },
  });
};

export const useUpdateLink = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async ({
      code,
      ...payload
    }: {
      code: string;
      longUrl?: string;
      ttlSeconds?: number;
      expiresAt?: string;
    }) => {
      const { data } = await api.put<LinkItem>(`/api/links/${code}`, payload, { headers: manageHeaders(code) });
      saveLocalLink(data);
      return data;
    },
    onSuccess: (_, variables) => {
      queryClient.invalidateQueries({ queryKey: ['links'] });
      queryClient.invalidateQueries({ queryKey: ['link', variables.code] });
    },
  });
};

export const useDeleteLink = () => {
  const queryClient = useQueryClient();

  return useMutation({
    mutationFn: async (code: string) => {
      try {
        await api.delete(`/api/links/${code}`, { headers: manageHeaders(code) });
      } catch (err) {
        // Already gone (expired, or deleted in another browser): only our own list still has it.
        if ((err as { response?: { status?: number } }).response?.status !== 404) throw err;
      }
      removeLocalLink(code);
    },
    onSuccess: (_, code) => {
      queryClient.invalidateQueries({ queryKey: ['links'] });
      queryClient.invalidateQueries({ queryKey: ['link', code] });
    },
  });
};
