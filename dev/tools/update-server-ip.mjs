// run.bat 이 서버를 켜기 직전에 실행: 이 PC의 현재 IP를 server.properties 의 server-ip 에 넣는다.
// 공인 IP를 직접 받는 PC면 그 IP, 공유기 안(사설 IP)이거나 알 수 없으면 빈 값(모든 주소로 열림).
// node dev/tools/update-server-ip.mjs [server.properties 경로]
import { createSocket } from 'node:dgram';
import { readFileSync, writeFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const file = process.argv[2] ?? fileURLToPath(new URL('../../server.properties', import.meta.url));

/** 인터넷으로 나갈 때 쓰는 내 주소 (UDP connect 는 경로만 정하고 아무것도 보내지 않음). Hamachi·VMware 주소는 걸리지 않는다. */
function outgoingIp() {
  return new Promise(resolve => {
    const socket = createSocket('udp4');
    const done = ip => { try { socket.close(); } catch {} resolve(ip); };
    socket.once('error', () => done(''));
    socket.connect(53, '8.8.8.8', () => done(socket.address().address));
  });
}

const isLocal = ip => /^(0\.|10\.|127\.|169\.254\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.|100\.(6[4-9]|[7-9]\d|1[01]\d|12[0-7])\.)/.test(ip);

const found = await outgoingIp();
const ip = found && !isLocal(found) ? found : '';
const text = readFileSync(file, 'latin1');
const before = text.match(/^server-ip=(.*?)\r?$/m);
if (!before) throw new Error('server-ip 줄이 없습니다: ' + file);
if (before[1] === ip) console.log(`[IP] 그대로: ${ip || '(모든 주소)'}`);
else {
  writeFileSync(file, text.replace(/^server-ip=[^\r\n]*/m, 'server-ip=' + ip), 'latin1');
  console.log(`[IP] 변경: ${before[1] || '(모든 주소)'} -> ${ip || '(모든 주소)'}`);
}
