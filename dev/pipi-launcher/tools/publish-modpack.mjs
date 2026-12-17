// 삐삐서버 모드팩 자동 업데이트 (의존성 없음)
//
//   node publish-modpack.mjs [--dry-run] [--yes]
//
// 1) make-manifest.mjs 로 서버 mods 폴더 + client-mods.json 기준 manifest.json 생성
// 2) GitHub 릴리스(modpack-latest)와 비교해서 새로 생기거나 바뀐 jar 만 올리고
// 3) manifest.json 교체, 목록에서 빠진 예전 jar 삭제
// 4) 친구들이 받는 주소에서 다시 받아 sha1 확인
//
// 로그인: 이 PC 의 Git 로그인(Git Credential Manager)을 실행할 때만 빌려 쓴다. 저장·출력하지 않음.
// --dry-run: 무엇을 할지만 보여주고 GitHub 는 건드리지 않음.
import { spawnSync } from 'node:child_process';
import { createHash } from 'node:crypto';
import { readFileSync, statSync } from 'node:fs';
import { dirname, join, resolve } from 'node:path';
import { createInterface } from 'node:readline/promises';
import { fileURLToPath } from 'node:url';

const OWNER = 'ppappiko';
const REPO = 'ppippi_server';
const TAG = 'modpack-latest';
const BASE_URL = `https://github.com/${OWNER}/${REPO}/releases/download/${TAG}`;
const API = `https://api.github.com/repos/${OWNER}/${REPO}`;

const here = dirname(fileURLToPath(import.meta.url));
const modsDir = resolve(join(here, '..', '..', '..', 'mods'));
const manifestPath = resolve(join(here, '..', 'dist', 'manifest.json'));
const dryRun = process.argv.includes('--dry-run');
const autoYes = process.argv.includes('--yes');

const fail = (msg) => { console.error('\n[실패] ' + msg); process.exit(1); };
const sha = (algo, buf) => createHash(algo).update(buf).digest('hex');

// ── 1. manifest 생성
console.log('== 1. 모드 목록(manifest) 만들기');
// 접속 주소(server.host)도 같이 유지: 화이트리스트가 켜져 있을 때만 server.properties 의 현재 IP (dev/tools/publish-server-ip.mjs 와 같은 규칙)
const props = readFileSync(join(modsDir, '..', 'server.properties'), 'latin1');
const prop = (key) => props.match(new RegExp(`^${key}=(.*?)\\r?$`, 'm'))?.[1].trim() ?? '';
const address = prop('white-list') === 'true' && prop('server-ip') ? ['--host', prop('server-ip'), '--port', prop('server-port') || '25565'] : [];
const gen = spawnSync(process.execPath, [join(here, 'make-manifest.mjs'), '--base-url', BASE_URL, ...address], { stdio: 'inherit' });
if (gen.status !== 0) fail('manifest 를 만들지 못했습니다');
const manifestBuf = readFileSync(manifestPath);
const manifest = JSON.parse(manifestBuf.toString('utf8'));

// 우리 릴리스에서 받는 모드 (Modrinth 등 외부 주소는 제외)
const ours = manifest.mods.filter((m) => m.url.startsWith(BASE_URL + '/'));
for (const m of ours) {
  const p = join(modsDir, m.file);
  if (statSync(p).size !== m.size) fail(`${m.file} 크기가 manifest 와 다릅니다`);
}

// ── 2. 릴리스 상태 확인
console.log('\n== 2. GitHub 릴리스 확인');
let token = null;
function getToken() {
  if (token) return token;
  const r = spawnSync('git', ['credential', 'fill'], { input: 'protocol=https\nhost=github.com\n\n', encoding: 'utf8' });
  const m = /^password=(.+)$/m.exec(r.stdout ?? '');
  if (r.status !== 0 || !m) fail('이 PC 의 GitHub 로그인을 찾지 못했습니다. 서버 코드를 GitHub 에 올릴 때처럼 git 로그인을 먼저 해 주세요.');
  token = m[1].trim();
  return token;
}
async function gh(method, url, body, contentType) {
  const headers = { 'User-Agent': 'pipi-modpack-publisher', Accept: 'application/vnd.github+json', 'X-GitHub-Api-Version': '2022-11-28' };
  if (method !== 'GET' || token) headers.Authorization = 'Bearer ' + getToken();
  if (contentType) headers['Content-Type'] = contentType;
  const res = await fetch(url, { method, headers, body });
  if (!res.ok) {
    const t = await res.text();
    if (res.status === 401 || res.status === 403) fail(`GitHub 권한 오류(${res.status}). 이 저장소에 쓰기 권한이 있는 계정으로 git 로그인돼 있는지 확인해 주세요.\n${t.slice(0, 300)}`);
    fail(`GitHub ${method} ${url} → ${res.status}\n${t.slice(0, 300)}`);
  }
  return res.status === 204 ? null : res.json();
}

const release = await gh('GET', `${API}/releases/tags/${TAG}`).catch(() => null);
if (!release) fail(`${OWNER}/${REPO} 에 '${TAG}' 릴리스가 없습니다`);
const assets = new Map(release.assets.map((a) => [a.name, a]));

// 같은 파일인지: GitHub 가 주는 sha256 digest 가 있으면 그걸로, 없으면 크기로
function sameFile(asset, buf) {
  if (!asset) return false;
  if (asset.digest?.startsWith('sha256:')) return asset.digest.slice(7) === sha('sha256', buf);
  return asset.size === buf.length;
}

const uploads = [];
for (const m of ours) {
  const buf = readFileSync(join(modsDir, m.file));
  if (!sameFile(assets.get(m.file), buf)) uploads.push({ name: m.file, buf, type: 'application/java-archive', replace: assets.get(m.file) });
}
// manifest 는 만들 때마다 packVersion(시각)이 바뀌므로, 모드 목록·소식·주소가 같으면 그대로 둔다
let manifestChanged = !sameFile(assets.get('manifest.json'), manifestBuf);
if (manifestChanged && assets.has('manifest.json') && !process.argv.includes('--force-manifest')) {
  const remote = await fetch(`${BASE_URL}/manifest.json?t=${Date.now()}`).then((r) => (r.ok ? r.json() : null)).catch(() => null);
  const key = (m) => JSON.stringify({ mods: m?.mods, news: m?.news, config: m?.config ?? [], server: m?.server ?? null });
  if (remote && key(remote) === key(manifest)) manifestChanged = false;
}
const keep = new Set([...ours.map((m) => m.file), 'manifest.json']);
const deletes = release.assets.filter((a) => !keep.has(a.name) && a.name.toLowerCase().endsWith('.jar'));

console.log(`릴리스: ${release.html_url}`);
console.log('\n올릴 모드 :', uploads.length ? '' : '(없음)');
for (const u of uploads) console.log(`  + ${u.name}  ${(u.buf.length / 1048576).toFixed(2)}MB${u.replace ? '  (같은 이름 교체)' : ''}`);
console.log('지울 모드 :', deletes.length ? '' : '(없음)');
for (const d of deletes) console.log(`  - ${d.name}`);
console.log('manifest  :', manifestChanged ? '교체' : '그대로');
console.log(`최신 소식 : [${manifest.news[0].date}] ${manifest.news[0].title}`);
const today = new Date(Date.now() - new Date().getTimezoneOffset() * 60000).toISOString().slice(0, 10);
if (uploads.length && manifest.news[0].date !== today) console.log('            ! 오늘 날짜 소식이 없어요. 알릴 내용이 있으면 N 을 누르고 "업데이트 소식.txt" 맨 위에 적은 뒤 다시 실행하세요.');
const external = manifest.mods.length - ours.length;
if (external) console.log(`외부 모드 : ${external}개 (Modrinth 등에서 직접 받음, 올리지 않음)`);

if (!uploads.length && !deletes.length && !manifestChanged) { console.log('\n바뀐 것이 없습니다. 이미 최신이에요.'); process.exit(0); }
if (dryRun) { console.log('\n(--dry-run: 여기까지만 보여주고 GitHub 는 건드리지 않았습니다)'); process.exit(0); }

if (!autoYes) {
  const rl = createInterface({ input: process.stdin, output: process.stdout });
  const ans = (await rl.question('\n위 내용으로 GitHub 에 올릴까요? (Y/N) ')).trim().toLowerCase();
  rl.close();
  if (ans !== 'y' && ans !== 'yes' && ans !== 'ㅛ') { console.log('취소했습니다. GitHub 는 바뀌지 않았어요.'); process.exit(0); }
}

// ── 3. 올리기: 새 jar → manifest → 예전 jar 삭제 (중간에 받는 친구도 깨지지 않는 순서)
console.log('\n== 3. 올리는 중');
getToken();
const uploadUrl = release.upload_url.replace(/\{.*\}$/, '');
async function upload(name, buf, type, existing) {
  if (existing) await gh('DELETE', `${API}/releases/assets/${existing.id}`);
  await gh('POST', `${uploadUrl}?name=${encodeURIComponent(name)}`, buf, type);
  console.log(`  올림: ${name}`);
}
for (const u of uploads) await upload(u.name, u.buf, u.type, u.replace);
if (manifestChanged) await upload('manifest.json', manifestBuf, 'application/json', assets.get('manifest.json'));
for (const d of deletes) { await gh('DELETE', `${API}/releases/assets/${d.id}`); console.log(`  지움: ${d.name}`); }

// ── 4. 확인: 친구들이 받는 주소에서 직접 받아 sha1 비교
console.log('\n== 4. 확인 (친구들이 받는 주소에서 다시 받기)');
let bad = 0;
async function check(name, url, want) {
  for (let i = 0; i < 5; i++) {
    const res = await fetch(url + (url.includes('?') ? '&' : '?') + 't=' + Date.now());
    if (res.ok) {
      const got = sha('sha1', Buffer.from(await res.arrayBuffer()));
      if (got === want) { console.log(`  OK  ${name}`); return; }
    }
    await new Promise((r) => setTimeout(r, 3000));
  }
  bad++;
  console.log(`  !!  ${name} 를 받지 못했거나 내용이 다릅니다`);
}
await check('manifest.json', `${BASE_URL}/manifest.json`, sha('sha1', manifestBuf));
for (const m of manifest.mods) await check(m.file, m.url, m.sha1);

if (bad) fail(`${bad}개 확인 실패. 잠시 뒤 다시 실행해 보세요.`);
console.log(`\n업데이트 완료! 모드팩 ${manifest.packVersion} — 친구들은 다음에 플레이를 누르면 자동으로 받아요.`);
