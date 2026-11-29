// 삐삐서버 모드 manifest 생성기 (의존성 없음)
//
//   node make-manifest.mjs --base-url <URL> [--mods <폴더>] [--out manifest.json]
//                          [--news news.json] [--pack-version X] [--host H --port P]
//
// --mods 기본값: 서버 mods 폴더 (../../../mods). *.jar 만, *.bak* 등은 제외.
// --base-url: 각 jar 가 올라갈 위치. 예) https://github.com/OWNER/REPO/releases/download/modpack-latest
//             로컬 테스트용으로 폴더 경로(file:///C:/...)도 가능.
// --news: [{ "date": "2026-11-29", "title": "...", "body": "..." }] 형식 JSON 파일
import { mkdirSync, readFileSync, readdirSync, statSync, writeFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
import { dirname, join, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const args = {};
for (let i = 2; i < process.argv.length; i++) {
  const a = process.argv[i];
  if (a.startsWith('--')) args[a.slice(2)] = process.argv[i + 1]?.startsWith('--') ? true : process.argv[++i];
}

const modsDir = resolve(args.mods ?? join(here, '..', '..', '..', 'mods'));
const baseUrl = String(args['base-url'] ?? '').replace(/\/+$/, '');
if (!baseUrl) { console.error('--base-url 이 필요합니다'); process.exit(1); }
const out = resolve(args.out ?? join(here, '..', 'dist', 'manifest.json'));

const now = new Date();
const pad = (n) => String(n).padStart(2, '0');
const packVersion = args['pack-version'] ?? `${now.getFullYear()}.${pad(now.getMonth() + 1)}.${pad(now.getDate())}-${pad(now.getHours())}${pad(now.getMinutes())}`;

const mods = readdirSync(modsDir)
  .filter((f) => f.toLowerCase().endsWith('.jar'))
  .sort()
  .map((file) => {
    const buf = readFileSync(join(modsDir, file));
    return {
      file,
      url: `${baseUrl}/${encodeURIComponent(file)}`,
      sha1: createHash('sha1').update(buf).digest('hex'),
      size: statSync(join(modsDir, file)).size,
    };
  });

const news = args.news ? JSON.parse(readFileSync(resolve(args.news), 'utf8')) : [
  { date: `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`, title: `모드팩 ${packVersion} 업데이트`, body: mods.map((m) => '· ' + m.file).join('\n') },
];

const manifest = { packVersion, minecraft: '1.21.1', neoforge: '21.1.192', news, mods, config: [] };
if (args.host) manifest.server = { host: String(args.host), port: Number(args.port ?? 25565) };

mkdirSync(dirname(out), { recursive: true });
writeFileSync(out, JSON.stringify(manifest, null, 2) + '\n');
console.log(`manifest: ${out}`);
for (const m of mods) console.log(`  ${m.file}  ${m.size}B  ${m.sha1}`);
