import { execFile } from 'node:child_process';
import { fileURLToPath } from 'node:url';
import { promisify } from 'node:util';
import { setTimeout as sleep } from 'node:timers/promises';
import { adb } from './adb.mjs';
import { config } from './config.mjs';

const run = promisify(execFile);
const scripts = fileURLToPath(new URL('../../../scripts/', import.meta.url));
const SCRIPT_TIMEOUT_MILLIS = 10 * 60_000;

const runScript = (name, ...args) =>
  run('cmd.exe', ['/c', `${scripts}${name}`, ...args], { cwd: `${scripts}..`, timeout: SCRIPT_TIMEOUT_MILLIS });

export async function headUnitServerIsListening() {
  return /:5277\b/.test(await adb('shell', 'netstat -tln').catch(() => ''));
}

export async function startHeadUnitServer() {
  await runScript('emulator\\head-unit-server.bat');
}

const GONE_TIMEOUT_MILLIS = 60_000;

async function gone() {
  const deadline = Date.now() + GONE_TIMEOUT_MILLIS;
  while (Date.now() < deadline) {
    const devices = (await run(config.adb, ['devices'])).stdout;
    if (!devices.includes(config.serial)) return;
    await sleep(1_000);
  }
  throw new Error(`${config.serial} did not shut down`);
}

export async function restartEmulator() {
  await adb('emu', 'kill').catch(() => {});
  await gone();
  await runScript('emulator-super.bat', 'nobuild');
}
