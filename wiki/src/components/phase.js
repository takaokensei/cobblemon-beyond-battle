export function phase(time) {
  const t=time%4;
  return {open:t>.2 && t<56/30, power:t>.4 && t<=1.6,
    reach:Math.min(1,Math.max(0,(t-.4)/.2)),
    back:Math.min(1,Math.max(0,(t-1.6)/.2)),impact:t>=.6 && t<1.8};
}
