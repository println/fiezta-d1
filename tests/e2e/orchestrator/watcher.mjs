import { execFile } from 'node:child_process';
import { appendFileSync, mkdirSync } from 'node:fs';
import { promisify } from 'node:util';
import { pathToFileURL } from 'node:url';
import { degradation, SUFFOCATION, withBaseline } from './health.mjs';

const run = promisify(execFile);
const ADB = process.env.ADB ?? 'adb';
const SERIAL = process.env.ANDROID_SERIAL ?? 'emulator-5554';
const INTERVAL_MILLIS = Number(process.env.WATCH_INTERVAL_SECONDS ?? 30) * 1000;
const APP = 'stream.qorvanel.media';
const ANDROID_AUTO = 'com.google.android.projection.gearhead';

const adb = async (...args) => (await run(ADB, ['-s', SERIAL, ...args], { maxBuffer: 64 * 1024 * 1024 })).stdout;
const shell = (command) => adb('shell', command);
const megabytes = (kb) => Math.round(kb / 1024);

async function pssMegabytes(packageName) {
  const dump = await shell(`dumpsys meminfo --package ${packageName}`);
  const totals = [...dump.matchAll(/TOTAL PSS:\s+(\d+)/g)].map((m) => Number(m[1]));
  return totals.length ? megabytes(totals.reduce((sum, kb) => sum + kb, 0)) : NaN;
}

async function sample() {
  const [meminfo, loadavg, uptime, appPssMb, androidAutoPssMb] = await Promise.all([
    shell('cat /proc/meminfo'), shell('cat /proc/loadavg'), shell('cat /proc/uptime'),
    pssMegabytes(APP), pssMegabytes(ANDROID_AUTO)
  ]);
  const [load1, load5] = loadavg.split(' ').map(Number);
  return {
    time: new Date().toISOString(),
    uptimeMin: Math.round(Number.parseFloat(uptime) / 60),
    memAvailableMb: megabytes(Number(meminfo.match(/MemAvailable:\s+(\d+)/)[1])),
    load1,
    load5,
    appPssMb,
    androidAutoPssMb
  };
}

async function suffocationSince(deviceTime) {
  const lines = await adb('logcat', '-d', '-t', deviceTime);
  return lines.split('\n').filter((line) => SUFFOCATION.test(line));
}

const deviceNow = async () => (await shell("date '+%m-%d %H:%M:%S.000'")).trim();

export class EmulatorWatcher {
  constructor(file) {
    this.file = file;
    this.label = 'setup';
    this.reasons = [];
    this.reset();
  }

  reset() {
    this.baseline = { appPssMb: NaN, androidAutoPssMb: NaN };
    this.reasons = [];
    this.logSince = null;
  }

  get degraded() {
    return this.reasons.length > 0;
  }

  async check() {
    try {
      const now = await sample();
      const since = this.logSince ?? await deviceNow();
      this.logSince = await deviceNow();
      this.lastSample = now;
      const found = degradation(now, this.baseline, await suffocationSince(since));
      if (found.length) this.reasons = found;
      this.write({ ...now, running: this.label, degraded: found.join('; ') });
    } catch (error) {
      this.write({ time: new Date().toISOString(), running: this.label, degraded: `unreachable: ${error.message.split('\n')[0]}` });
    }
  }

  settleBaseline() {
    if (this.lastSample) this.baseline = withBaseline(this.baseline, this.lastSample);
  }

  write(row) {
    console.log(`[emulator] ${Object.entries(row).filter(([, v]) => v !== '').map(([k, v]) => `${k}=${v}`).join(' ')}`);
    appendFileSync(this.file, `${JSON.stringify(row)}\n`);
  }

  start() {
    this.timer = setInterval(() => this.check(), INTERVAL_MILLIS);
    return this.check();
  }

  stop() {
    clearInterval(this.timer);
  }
}

export function watcherLogFile() {
  mkdirSync('logs', { recursive: true });
  return `logs/emulator-watch-${new Date().toISOString().replace(/[:.]/g, '-')}.jsonl`;
}

if (import.meta.url === pathToFileURL(process.argv[1]).href) {
  const file = watcherLogFile();
  console.log(`watching ${SERIAL} every ${INTERVAL_MILLIS / 1000}s, writing ${file}`);
  new EmulatorWatcher(file).start();
}
