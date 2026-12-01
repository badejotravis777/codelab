// Runs the functions in ../api on your own computer, the way Vercel runs them online.
//
//   npm run dev:api      (reads the settings from .env.local; see SETUP.md)
//   npm run dev          (in a second terminal; the website forwards /api/... requests here)

import http from 'node:http';
import submit from '../api/submit.js';
import regrade from '../api/regrade.js';
import resetPassword from '../api/reset-password.js';

const routes = {
  '/api/submit': submit,
  '/api/regrade': regrade,
  '/api/reset-password': resetPassword,
};

const port = Number(process.env.API_PORT ?? 3001);

http.createServer((req, res) => {
  const handler = routes[new URL(req.url, 'http://localhost').pathname];
  if (handler) return handler(req, res);
  res.statusCode = 404;
  res.end('Not found');
}).listen(port, '127.0.0.1', () => {
  console.log(`CodeLab API running on http://127.0.0.1:${port}/api/...`);
});
