import { spawn } from 'node:child_process';
import { readdirSync } from 'node:fs';
import { headUnitServerIsListening, restartEmulator, startHeadUnitServer } from '../lib/emulator.mjs';
import { EmulatorWatcher, watcherLogFile } from './watcher.mjs';

const VOICE = 'tests/e2e/voice.test.mjs';
const SUITE = readdirSync('tests/e2e')
  .filter((name) => name.endsWith('.test.mjs'))
  .map((name) => `tests/e2e/${name}`)
  .filter((file) => file !== VOICE);

function runFile(file) {
  return new Promise((resolve) => {
    const child = spawn(process.execPath, ['--test', '--test-concurrency=1', '--test-force-exit', file], { stdio: 'inherit' });
    child.on('exit', (code, signal) => {
      console.log(`[orchestrator] ${file} exited with code ${code}${signal ? `, signal ${signal}` : ''}`);
      resolve(code === 0);
    });
  });
}

async function restart(watcher, reasons) {
  console.log(`[orchestrator] emulator degraded (${reasons.join('; ')}), restarting it`);
  watcher.label = 'restart';
  await restartEmulator();
  watcher.reset();
  await watcher.check();
}

async function headUnitServerOn() {
  if (await headUnitServerIsListening()) return;
  console.log('[orchestrator] head unit server is off, turning it on');
  await startHeadUnitServer();
  if (!await headUnitServerIsListening()) throw new Error('the head unit server is not listening after being turned on');
}

const files = process.argv.length > 2 ? process.argv.slice(2) : SUITE;
const watcher = new EmulatorWatcher(watcherLogFile());
console.log('[orchestrator] restarting the emulator before the run');
await restartEmulator();
await watcher.start();
const results = [];

async function prepare() {
  await watcher.check();
  if (watcher.degraded) await restart(watcher, watcher.reasons);
  await headUnitServerOn();
}

async function runPrepared(file) {
  await prepare();
  watcher.label = file;
  const passed = await runFile(file);
  await watcher.check();
  watcher.settleBaseline();
  return passed;
}

for (const file of files) {
  let passed = false;
  let retried = false;
  try {
    passed = await runPrepared(file);
    if (!passed && watcher.degraded) {
      retried = true;
      passed = await runPrepared(file);
    }
  } catch (error) {
    console.log(`[orchestrator] ${file} could not run: ${error.message.split('\n')[0]}`);
  }
  results.push({ file, passed, retried });
}
watcher.stop();

console.log('\n[orchestrator] results');
for (const { file, passed, retried } of results) {
  console.log(`  ${passed ? '✔' : '✖'} ${file}${retried ? ' (run again after an emulator restart)' : ''}`);
}
process.exit(results.every((r) => r.passed) ? 0 : 1);
