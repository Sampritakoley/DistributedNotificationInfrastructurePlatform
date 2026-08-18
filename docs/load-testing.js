import http from 'k6/http';
import { check, sleep } from 'k6';
import { uuidv4 } from 'https://jslib.k6.io/k6-utils/1.4.0/index.js';

export const options = {
    stages: [
        { duration: '30s', target: 100 },  // Ramp up to 100 users over 30 seconds
        { duration: '1m', target: 500 },   // Spike to 500 users
        { duration: '30s', target: 0 },    // Ramp down
    ],
    thresholds: {
        http_req_duration: ['p(95)<200'], // 95% of requests must complete below 200ms
        http_req_failed: ['rate<0.01'],   // Error rate should be less than 1%
    },
};

export default function () {
    const url = 'http://localhost:8080/api/v1/notifications';
    const payload = JSON.stringify({
        idempotencyKey: uuidv4(),
        recipient: 'user_' + Math.floor(Math.random() * 1000000) + '@example.com',
        channel: 'EMAIL',
        priority: 'MEDIUM',
        templateId: 'WELCOME',
        payload: {
            "name": "Load Tester"
        }
    });

    const params = {
        headers: {
            'Content-Type': 'application/json',
        },
    };

    const res = http.post(url, payload, params);

    check(res, {
        'is status 202': (r) => r.status === 202,
    });
    
    // Simulate real user delay
    sleep(0.1);
}
