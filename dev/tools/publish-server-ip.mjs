// run.bat 이 서버를 켜기 직전에 실행: server.properties 의 server-ip 를 GitHub 모드팩 manifest.json 의 server.host 에 올린다.
// 런처는 플레이를 누를 때 이 값을 읽어 접속 주소로 쓴다. 모드 목록과 jar 는 건드리지 않는다.
// 화이트리스트(white-list=true)가 꺼져 있으면 올리지 않는다. 실패해도 서버는 그대로 켜진다.
// node dev/tools/publish-server-ip.mjs [--dry-run]
import { spawnSync } from 'node:child_process';
import { readFileSync } from 'node:fs';

const API = 'https://api.github.com/repos/ppappiko/ppippi_server';
const NAME = 'manifest.json', TEMP = 'manifest-next.json';
const stop = msg => { console.log('[런처 주소] ' + msg); process.exit(0); };

try {
  const props = readFileSync(new URL('../../server.properties', import.meta.url), 'latin1');
  const prop = key => props.match(new RegExp(`^${key}=(.*?)\\r?$`, 'm'))?.[1].trim() ?? '';
  const host = prop('server-ip'), port = Number(prop('server-port')) || 25565;
  if (!host) stop('공인 IP를 찾지 못해 올리지 않았습니다');
  if (prop('white-list') !== 'true') stop('화이트리스트가 꺼져 있어 IP를 올리지 않았습니다');

  let token = '';
  const call = async (method, url, { body, accept = 'application/vnd.github+json', type } = {}) => {
    const headers = { 'User-Agent': 'pipi-modpack-publisher', Accept: accept };
    if (token) headers.Authorization = 'Bearer ' + token;
    if (type) headers['Content-Type'] = type;
    const res = await fetch(url, { method, headers, body, signal: AbortSignal.timeout(15000) });
    if (!res.ok) throw new Error(`GitHub ${method} ${res.status}`);
    return res;
  };
  // 이 PC 의 Git 로그인을 빌려 쓴다 (저장·출력하지 않음, 로그인 창도 띄우지 않음)
  const login = spawnSync('git', ['credential', 'fill'], { input: 'protocol=https\nhost=github.com\n\n', encoding: 'utf8', timeout: 15000,
    env: { ...process.env, GIT_TERMINAL_PROMPT: '0', GCM_INTERACTIVE: 'never' } });
  token = /^password=(.+)$/m.exec(login.stdout ?? '')?.[1].trim() ?? '';
  if (!token) throw new Error('이 PC의 GitHub 로그인을 찾지 못했습니다');
  // 로그인한 채로 읽어야 한다: 로그인 없는 조회는 GitHub 가 1분쯤 지난 내용을 준다
  const release = await (await call('GET', `${API}/releases/tags/modpack-latest`)).json();
  // 지난번에 이름 바꾸기 직전에 끊겼다면 임시 파일만 남아 있다
  const old = release.assets.find(a => a.name === NAME), left = release.assets.find(a => a.name === TEMP);
  const source = old ?? left;
  if (!source) throw new Error('manifest.json 이 릴리스에 없습니다');
  const manifest = await (await call('GET', source.url, { accept: 'application/octet-stream' })).json();
  if (!Array.isArray(manifest.mods) || !manifest.mods.length) throw new Error('받은 모드 목록이 비어 있습니다');
  if (old && left && !process.argv.includes('--dry-run')) await call('DELETE', left.url);   // 지난번에 남은 임시 파일
  if (old && manifest.server?.host === host && manifest.server?.port === port) stop(`이미 최신 (${host})`);
  const from = manifest.server?.host ?? '런처 기본값';
  if (process.argv.includes('--dry-run')) stop(`(미리보기) ${from} -> ${host}`);

  // 새 파일을 먼저 올린 뒤 바꿔치기: 중간에 끊겨도 모드 목록이 사라지지 않는다
  manifest.server = { host, port };
  const rename = (asset, name) => call('PATCH', asset.url, { body: JSON.stringify({ name }), type: 'application/json' });
  if (!old) await rename(left, NAME);
  const next = await (await call('POST', `${release.upload_url.replace(/\{.*\}$/, '')}?name=${TEMP}`,
    { body: JSON.stringify(manifest, null, 2) + '\n', type: 'application/json' })).json();
  await call('DELETE', source.url);
  await rename(next, NAME);
  console.log(`[런처 주소] 변경: ${from} -> ${host}`);
} catch (e) {
  console.log('[런처 주소] 올리지 못했습니다 (서버는 그대로 켜집니다): ' + e.message);
}
