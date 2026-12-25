// Redirect load test for TinyScale (https://k6.io).
//
// Measures throughput, latency percentiles and errors for GET /{code}.
// Run it against a deployment you control, from a separate machine if possible:
//
//   1. Start the cluster with the rate limiter off, otherwise one load generator
//      (one IP) is limited to 100 redirects/min and you only measure 429s:
//        RATELIMIT_ENABLED=false docker compose -f docker/docker-compose.yml up -d --build
//   2. Run:
//        k6 run -e BASE_URL=http://localhost -e RATE=200 -e DURATION=5m -e LINKS=50 scripts/load-tests/k6-redirect.js
//   3. Record the machine, settings and k6 summary (docs/load-test.md has the last recorded run).
//
// The thresholds below are targets that make the run pass or fail; they are not results.

import http from 'k6/http';
import { check, fail } from 'k6';

const BASE_URL = __ENV.BASE_URL || 'http://localhost';
const LINKS = Number(__ENV.LINKS || 50);

export const options = {
  scenarios: {
    warmup: {
      executor: 'constant-arrival-rate',
      rate: Math.max(1, Math.floor(Number(__ENV.RATE || 200) / 4)),
      timeUnit: '1s',
      duration: __ENV.WARMUP || '30s',
      preAllocatedVUs: 20,
      maxVUs: 200,
      tags: { phase: 'warmup' },
    },
    redirects: {
      executor: 'constant-arrival-rate',
      rate: Number(__ENV.RATE || 200),
      timeUnit: '1s',
      duration: __ENV.DURATION || '5m',
      startTime: __ENV.WARMUP || '30s',
      preAllocatedVUs: 50,
      maxVUs: 500,
      tags: { phase: 'measure' },
    },
  },
  thresholds: {
    'http_req_failed{phase:measure}': [`rate<${__ENV.MAX_FAILED || 0.01}`],
    'http_req_duration{phase:measure}': [`p(95)<${__ENV.MAX_P95_MS || 250}`],
    checks: ['rate>0.999'],
  },
  summaryTrendStats: ['avg', 'p(50)', 'p(95)', 'p(99)', 'max'],
};

// Create the links to redirect to (needs the rate limiter off, see above).
export function setup() {
  const codes = [];
  for (let i = 0; i < LINKS; i++) {
    const res = http.post(`${BASE_URL}/api/shorten`, JSON.stringify({ longUrl: `https://example.com/load/${i}` }), {
      headers: { 'Content-Type': 'application/json' },
    });
    if (res.status !== 201) fail(`setup: POST /api/shorten returned ${res.status}: ${res.body}`);
    codes.push(res.json('shortCode'));
  }
  return { codes };
}

export default function (data) {
  const code = data.codes[Math.floor(Math.random() * data.codes.length)];
  const res = http.get(`${BASE_URL}/${code}`, { redirects: 0 });
  check(res, { 'status is 302': (r) => r.status === 302 });
}
