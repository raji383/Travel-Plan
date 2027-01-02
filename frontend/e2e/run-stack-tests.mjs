import { spawn } from 'node:child_process';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import { waitForDevStack } from './wait-for-stack.mjs';

await waitForDevStack();

const frontendRoot = path.resolve(path.dirname(fileURLToPath(import.meta.url)), '..');
const child = spawn(
  process.execPath,
  ['--test', '--test-concurrency=1', 'e2e/stack-auth.test.mjs', 'e2e/journey.test.mjs'],
  {
    cwd: frontendRoot,
    env: process.env,
    stdio: 'inherit',
  },
);

child.on('exit', (code, signal) => {
  if (signal) {
    process.kill(process.pid, signal);
  } else {
    process.exitCode = code ?? 1;
  }
});
