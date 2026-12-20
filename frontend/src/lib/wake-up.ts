import type { AxiosError, AxiosInstance, InternalAxiosRequestConfig } from 'axios';
import { toast } from 'sonner';

/**
 * The demo API runs on a free host that sleeps when idle. While it wakes
 * (about 1-2 minutes) its edge answers 502/503/504 or drops the connection.
 * These helpers retry such failures with backoff and tell the visitor what
 * is happening, instead of showing an error.
 */

/** Total time to keep retrying before giving up. */
export const WAKE_BUDGET_MS = 150_000;
const DELAYS_MS = [2_000, 4_000, 8_000, 15_000];
const TOAST_ID = 'api-waking-up';

type RetryableConfig = InternalAxiosRequestConfig & { __wakeStartedAt?: number; __wakeAttempt?: number };

/** True for failures that mean "the server is not up yet", not "the request was wrong". */
export function isWakingUp(error: AxiosError): boolean {
  if (!error.response) return error.code !== 'ERR_CANCELED';
  return [502, 503, 504].includes(error.response.status);
}

export function nextDelay(attempt: number): number {
  return DELAYS_MS[Math.min(attempt, DELAYS_MS.length - 1)];
}

const sleep = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

/** Registers the retry interceptor; must run before any other error interceptor. */
export function retryWhileWakingUp(api: AxiosInstance, now: () => number = Date.now): void {
  api.interceptors.response.use(
    (response) => {
      toast.dismiss(TOAST_ID);
      return response;
    },
    async (error: AxiosError) => {
      const config = error.config as RetryableConfig | undefined;
      if (!config || !isWakingUp(error)) return Promise.reject(error);

      config.__wakeStartedAt ??= now();
      const attempt = config.__wakeAttempt ?? 0;
      const delay = nextDelay(attempt);
      if (now() - config.__wakeStartedAt + delay > WAKE_BUDGET_MS) {
        toast.dismiss(TOAST_ID);
        return Promise.reject(error);
      }

      toast.loading('Waking up the free demo server… this can take about a minute.', { id: TOAST_ID });
      config.__wakeAttempt = attempt + 1;
      await sleep(delay);
      return api.request(config);
    },
  );
}

/** Fire-and-forget request so the server starts waking as soon as the page opens. */
export function warmUp(baseUrl: string | undefined): void {
  if (!baseUrl) return;
  fetch(`${baseUrl.replace(/\/+$/, '')}/actuator/health/liveness`, { mode: 'no-cors' }).catch(() => {
    /* best effort */
  });
}
