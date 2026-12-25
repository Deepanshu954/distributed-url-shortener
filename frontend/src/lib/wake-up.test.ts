import { describe, expect, it, vi } from 'vitest';
import axios, { AxiosError, type AxiosAdapter, type InternalAxiosRequestConfig } from 'axios';
import { isWakingUp, nextDelay, retryWhileWakingUp, WAKE_BUDGET_MS } from './wake-up';

vi.mock('sonner', () => ({ toast: { loading: vi.fn(), dismiss: vi.fn() } }));

const errorWith = (status?: number) => {
  const config = { headers: {} } as InternalAxiosRequestConfig;
  const response = status ? ({ status, data: {}, headers: {}, config, statusText: '' } as never) : undefined;
  return new AxiosError('x', status ? undefined : 'ERR_NETWORK', config, null, response);
};

describe('wake-up retries', () => {
  it('treats gateway errors and dropped connections as waking up, not client errors', () => {
    expect(isWakingUp(errorWith(502))).toBe(true);
    expect(isWakingUp(errorWith(503))).toBe(true);
    expect(isWakingUp(errorWith())).toBe(true);
    expect(isWakingUp(errorWith(400))).toBe(false);
    expect(isWakingUp(errorWith(429))).toBe(false);
  });

  it('backs off and caps the delay', () => {
    expect([0, 1, 2, 3, 9].map(nextDelay)).toEqual([2000, 4000, 8000, 15000, 15000]);
  });

  it('retries until the server answers', async () => {
    vi.useFakeTimers();
    let calls = 0;
    const adapter: AxiosAdapter = async (config) => {
      calls += 1;
      if (calls < 3) throw new AxiosError('down', undefined, config, null, { status: 502, data: {}, headers: {}, config, statusText: '' });
      return { status: 201, data: { ok: true }, headers: {}, config, statusText: 'Created' };
    };
    const api = axios.create({ adapter });
    retryWhileWakingUp(api);
    const pending = api.post('/api/shorten', {});
    await vi.runAllTimersAsync();
    await expect(pending).resolves.toMatchObject({ status: 201 });
    expect(calls).toBe(3);
    vi.useRealTimers();
  });

  it('gives up once the time budget is spent', async () => {
    let clock = 0;
    const adapter: AxiosAdapter = async (config) => {
      clock += WAKE_BUDGET_MS;
      throw new AxiosError('down', undefined, config, null, { status: 502, data: {}, headers: {}, config, statusText: '' });
    };
    const api = axios.create({ adapter });
    retryWhileWakingUp(api, () => clock);
    await expect(api.get('/x')).rejects.toMatchObject({ response: { status: 502 } });
  });
});
