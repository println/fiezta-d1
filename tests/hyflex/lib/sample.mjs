import { adb, shell, Logcat } from '../../e2e/lib/adb.mjs';
import { pageSession } from '../../e2e/lib/devtools.mjs';

export const PACKAGE = 'proto.media.hyflex.sample';
const ACTIVITY = `${PACKAGE}/.SampleActivity`;
const APK = 'app/samples/hyflex/build/outputs/apk/debug/hyflex-sample-debug.apk';

export const escape = (text) => text.replace(/[.*+?^${}()|[\]\\/]/g, '\\$&');

export class Sample {
  static async start({ path = '/lab' } = {}) {
    await adb('install', '-r', APK);
    await shell(`am force-stop ${PACKAGE}`);
    const sample = new Sample(new Logcat(['HyflexSample']));
    await shell(`am start -n ${ACTIVITY}`);
    const ready = await sample.logcat.waitFor(/HyflexSample: lab (http\S+)/);
    sample.origin = ready.match(/lab (http\S+)/)[1];
    await sample.waitFor(`url NEW_DOCUMENT ${escape(sample.origin)}/lab$`);
    await sample.waitFor('loading false');
    if (path !== '/lab') await sample.open(path);
    return sample;
  }

  constructor(logcat) {
    this.logcat = logcat;
    this.page = null;
  }

  mark() {
    return this.logcat.mark();
  }

  waitFor(message, { from = 0, timeout = 30_000 } = {}) {
    return this.logcat.waitFor(new RegExp(`HyflexSample: ${message}`), { from, timeout });
  }

  events(from) {
    return this.logcat.since(from).map((line) => line.split('HyflexSample: ')[1]).filter(Boolean);
  }

  async command(name, argument) {
    const extra = argument === undefined ? '' : ` --es argument '${argument}'`;
    const from = this.mark();
    await shell(`am start -n ${ACTIVITY} --es command ${name}${extra}`);
    await this.waitFor(`command ${name}`, { from });
    return from;
  }

  async open(path) {
    this.closePage();
    const from = await this.command('open', path);
    await this.waitFor(`url (NEW_DOCUMENT|RELOAD) ${escape(this.origin + path)}$`, { from });
    await this.waitFor('loading false', { from });
    return from;
  }

  async evaluate(expression, options) {
    if (!this.page) this.page = await pageSession(/127\.0\.0\.1/, PACKAGE);
    return this.page.evaluate(expression, options);
  }

  closePage() {
    this.page?.close();
    this.page = null;
  }

  async stop() {
    this.closePage();
    this.logcat.stop();
    await shell(`am force-stop ${PACKAGE}`);
  }
}
