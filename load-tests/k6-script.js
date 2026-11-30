import http from 'k6/http';
import { check } from 'k6';

export const options = {
  scenarios: {
    concurrent_submissions: {
      executor: 'per-vu-iterations',
      vus: 200,
      iterations: 1,
      maxDuration: '45s',
    },
  },
  thresholds: {
    http_req_failed: ['rate<0.01'],
    http_req_duration: ['p(95)<3000'],
  },
};

export default function () {
  const response = http.post('http://localhost:8080/api/v1/jobs', JSON.stringify({
    jobType: 'REPORT_GENERATION',
    payload: { loadTest: true, virtualUser: __VU },
    priority: 5,
    maxAttempts: 3,
  }), { headers: { 'Content-Type': 'application/json' } });

  check(response, {
    'submission accepted': (res) => res.status === 201,
    'job ID returned': (res) => Boolean(res.json('id')),
  });
}
