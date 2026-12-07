// QA1 Load Test (k6): Verifies 6-level Backward & Forward Trace < 2000ms on 200k lots / 2M events
// Run: docker run --rm --network host -i grafana/k6 run - < scripts/qa1_k6_trace_load.js

import http from 'k6/http';
import { check, sleep } from 'k6';

export const options = {
  vus: 10,
  duration: '30s',
  thresholds: {
    http_req_duration: ['p(95)<2000'], // QA1 target: < 2 seconds across 6 process levels
    http_req_failed: ['rate<0.01'],
  },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';

export function setup() {
  const loginRes = http.post(
    `${BASE_URL}/api/v1/auth/token`,
    JSON.stringify({ username: 'admin', password: 'admin123' }),
    { headers: { 'Content-Type': 'application/json' } }
  );
  check(loginRes, { 'JWT login succeeded': (r) => r.status === 200 });
  const token = loginRes.json('accessToken');

  // Fetch sample lots to trace
  const lotsRes = http.get(`${BASE_URL}/api/v1/lots?size=50`, {
    headers: { Authorization: `Bearer ${token}` },
  });
  const lots = lotsRes.json('content') || [];
  return { token, lotIds: lots.map((l) => l.id) };
}

export default function (data) {
  if (!data.lotIds || data.lotIds.length === 0) return;
  const lotId = data.lotIds[Math.floor(Math.random() * data.lotIds.length)];
  const headers = { Authorization: `Bearer ${data.token}` };

  const backRes = http.get(`${BASE_URL}/api/v1/lots/${lotId}/trace/backward?maxDepth=6`, { headers });
  check(backRes, {
    'backward trace 200': (r) => r.status === 200,
    'backward trace < 2000ms': (r) => r.timings.duration < 2000,
  });

  const fwdRes = http.get(`${BASE_URL}/api/v1/lots/${lotId}/trace/forward?maxDepth=6`, { headers });
  check(fwdRes, {
    'forward trace 200': (r) => r.status === 200,
    'forward trace < 2000ms': (r) => r.timings.duration < 2000,
  });

  sleep(0.2);
}
