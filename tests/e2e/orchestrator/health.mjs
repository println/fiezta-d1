export const LIMITS = {
  memAvailableMb: 1536,
  load5: 6,
  pssGrowth: 2
};

export const SUFFOCATION = /lowmemorykiller.*(stream\.qorvanel\.media|com\.google\.android\.projection\.gearhead)|ANR in (stream\.qorvanel\.media|com\.google\.android\.projection\.gearhead)/;

function grew(now, baseline) {
  return Number.isFinite(now) && Number.isFinite(baseline) && baseline > 0 && now > baseline * LIMITS.pssGrowth;
}

export function degradation(sample, baseline, suffocationLines = []) {
  const reasons = [];
  if (sample.memAvailableMb < LIMITS.memAvailableMb) reasons.push(`memory available ${sample.memAvailableMb} MB`);
  if (sample.load5 > LIMITS.load5) reasons.push(`load ${sample.load5}`);
  if (grew(sample.appPssMb, baseline.appPssMb)) reasons.push(`Fiezta at ${sample.appPssMb} MB, started at ${baseline.appPssMb} MB`);
  if (grew(sample.androidAutoPssMb, baseline.androidAutoPssMb)) {
    reasons.push(`Android Auto at ${sample.androidAutoPssMb} MB, started at ${baseline.androidAutoPssMb} MB`);
  }
  if (suffocationLines.length) reasons.push(`system: ${suffocationLines[0].trim()}`);
  return reasons;
}

export function withBaseline(baseline, sample) {
  return {
    appPssMb: Number.isFinite(baseline.appPssMb) ? baseline.appPssMb : sample.appPssMb,
    androidAutoPssMb: Number.isFinite(baseline.androidAutoPssMb) ? baseline.androidAutoPssMb : sample.androidAutoPssMb
  };
}
