// 삐삐서버 모드 manifest 생성기 (의존성 없음)
//
//   node make-manifest.mjs --base-url <URL> [--mods <폴더>] [--out manifest.json]
//                          [--news news.json] [--pack-version X] [--host H --port P]
//
// --mods 기본값: 서버 mods 폴더 (../../../mods). *.jar 만, *.bak* 등은 제외.
// --base-url: 각 jar 가 올라갈 위치. 예) https://github.com/OWNER/REPO/releases/download/modpack-latest
//             로컬 테스트용으로 폴더 경로(file:///C:/...)도 가능.
// --client-mods: 우리 릴리스에 올리지 않고 외부 주소에서 받는 모드 목록 (기본: ../client-mods.json, 없으면 무시)
//             서버 mods 폴더에도 있는 모드(서버·클라이언트 둘 다 필요)는 sha1 이 같은지 확인하고 이 주소로 받게 함
//             [{ "file", "url", "sha1", "size" }] — 예) Modrinth CDN 주소의 JourneyMap
// --news: 런처 소식 글 (기본: 저장소 맨 위의 "업데이트 소식.txt", 형식은 그 파일 첫머리 참고. 없으면 모드 목록을 소식으로)
import { existsSync, mkdirSync, readFileSync, readdirSync, statSync, writeFileSync } from 'node:fs';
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

const clientModsFile = resolve(args['client-mods'] ?? join(here, '..', 'client-mods.json'));
const clientMods = existsSync(clientModsFile) ? JSON.parse(readFileSync(clientModsFile, 'utf8')) : [];
for (const m of clientMods) {
  for (const k of ['file', 'url', 'sha1', 'size'])
    if (m[k] === undefined || m[k] === '') throw new Error(`client-mods: '${m.file ?? '?'}' 에 ${k} 가 없습니다`);
  const local = mods.findIndex((x) => x.file === m.file);
  if (local >= 0) {
    if (mods[local].sha1 !== String(m.sha1).toLowerCase() || mods[local].size !== Number(m.size)) throw new Error(`client-mods: '${m.file}' 이 서버 mods 폴더의 파일과 다릅니다 (sha1/size)`);
    mods.splice(local, 1);
  }
  mods.push({ file: m.file, url: m.url, sha1: String(m.sha1).toLowerCase(), size: Number(m.size), external: true });
}

// "[날짜] 제목" 아래에 내용이 이어지는 글. # 로 시작하는 줄은 무시하고 위에서부터 5개만 쓴다
function parseNews(buf) {
  let text = buf.toString('utf8');
  if (text.includes('\uFFFD')) text = new TextDecoder('euc-kr').decode(buf);   // 메모장에서 ANSI 로 저장한 경우
  const items = [];
  for (const line of text.replace(/^\uFEFF/, '').split(/\r?\n/)) {
    if (line.startsWith('#')) continue;
    const head = /^\[(\d{4}-\d{2}-\d{2})\]\s*(.+)$/.exec(line.trim());
    if (head) items.push({ date: head[1], title: head[2], body: [] });
    else if (items.length) items.at(-1).body.push(line.trimEnd().replace(/^\s*-\s+/, '· '));
    else if (line.trim()) throw new Error(`소식 파일: "[2026-12-16] 제목" 줄이 먼저 와야 합니다 → ${line}`);
  }
  if (!items.length) throw new Error('소식 파일에 "[2026-12-16] 제목" 형식의 소식이 없습니다');
  return items.slice(0, 5).map((n) => ({ ...n, body: n.body.join('\n').trim() }));
}
const newsFile = resolve(args.news ?? join(here, '..', '..', '..', '업데이트 소식.txt'));
if (args.news && !existsSync(newsFile)) throw new Error(`소식 파일이 없습니다: ${newsFile}`);
const news = existsSync(newsFile) ? parseNews(readFileSync(newsFile)) : [
  { date: `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`, title: `모드팩 ${packVersion} 업데이트`, body: mods.map((m) => '· ' + m.file).join('\n') },
];

const manifest = { packVersion, minecraft: '1.21.1', neoforge: '21.1.192', news, mods: mods.map(({ external, ...m }) => m), config: [] };
if (args.host) manifest.server = { host: String(args.host), port: Number(args.port ?? 25565) };

mkdirSync(dirname(out), { recursive: true });
writeFileSync(out, JSON.stringify(manifest, null, 2) + '\n');
console.log(`manifest: ${out}`);
for (const m of mods) console.log(`  ${m.file}  ${m.size}B  ${m.sha1}${m.external ? '  (외부)' : ''}`);
