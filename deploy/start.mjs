import { spawn } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { mkdirSync, readdirSync, copyFileSync, existsSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';

const dataDir = process.env.APP_DATA_DIR || '/data';
const uploadDir = join(dataDir, 'uploads');
mkdirSync(uploadDir, { recursive: true });
for (const filename of readdirSync('/app/deploy/book-covers')) {
  const target = join(uploadDir, filename);
  if (!existsSync(target)) copyFileSync(join('/app/deploy/book-covers', filename), target);
}
const secretFile = join(dataDir, '.jwt-secret');
if (!process.env.JWT_SECRET) {
  if (!existsSync(secretFile)) writeFileSync(secretFile, randomBytes(48).toString('hex'), { mode: 0o600 });
  process.env.JWT_SECRET = readFileSync(secretFile, 'utf8').trim();
}
const env = {
  ...process.env,
  SPRING_PROFILES_ACTIVE: 'railway',
  UPLOAD_DIR: uploadDir,
  SERVER_URL: '/api',
  JAVA_TOOL_OPTIONS: process.env.JAVA_TOOL_OPTIONS || '-XX:MaxRAMPercentage=55 -XX:+ExitOnOutOfMemoryError',
};
const backend = spawn('java', ['-jar', '/app/backend.jar', '--server.port=8081', '--server.address=127.0.0.1'], { env, stdio: 'inherit' });
const frontend = spawn(process.execPath, ['/app/server.js'], {
  env: { ...process.env, PORT: process.env.PORT || '3000', HOSTNAME: '0.0.0.0' },
  stdio: 'inherit',
});
let stopping = false;
function stop(code = 0) {
  if (stopping) return;
  stopping = true;
  backend.kill('SIGTERM');
  frontend.kill('SIGTERM');
  setTimeout(() => process.exit(code), 1000);
}
for (const child of [backend, frontend]) {
  child.on('error', (error) => { console.error(error.message); stop(1); });
  child.on('exit', (code) => { if (!stopping) stop(code || 1); });
}
process.on('SIGTERM', () => stop(0));
process.on('SIGINT', () => stop(0));
