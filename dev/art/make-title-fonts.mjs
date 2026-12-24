// 칭호 명패 글꼴: node dev/art/make-title-fonts.mjs  (pictures first: TitleBadges.java)
import fs from 'node:fs';
const A = new URL('../pipi-travel/assets/', import.meta.url), ids = ['rich', 'power', 'warden', 'sorrow', 'ahamkara'], ch = n => String.fromCharCode(n);
const write = (p, providers) => { fs.mkdirSync(new URL(p.replace(/[^/]*$/, ''), A), { recursive: true });
  fs.writeFileSync(new URL(p, A), JSON.stringify({ providers }, null, 1).replace(/[\uE000-\uF8FF]/g, c => '\\u' + c.charCodeAt(0).toString(16)) + '\n'); };
write('minecraft/font/default.json', ids.map((id, i) => ({ type: 'bitmap', file: `pipitravel:font/title_${id}_s.png`, height: 10, ascent: 8, chars: [ch(0xE7A0 + i)] })));
const advances = {}; for (let b = 0; b < 9; b++) { advances[ch(0xE900 + b)] = 1 << b; advances[ch(0xE910 + b)] = -(1 << b); }
write('pipitravel/font/title.json', [{ type: 'space', advances }, ...ids.map((id, i) => ({ type: 'bitmap', file: `pipitravel:font/title_${id}.png`, height: 43, ascent: 43, chars: Array.from({ length: 12 }, (_, f) => ch(0xE800 + i * 16 + f)) }))]);
