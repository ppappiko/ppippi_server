// 펫 이동 효과음 미리듣기 (게임과 같은 방식):
// - 걷기: 펫 걷기 애니메이션 한 바퀴(len 초, make-pet-anims.mjs 의 walk 길이)에 맞춰, 바퀴 안의 위치(at 0~1)에서 바닐라 사운드 이벤트를 재생한다.
//   PipiFacilities RideSounds 와 같은 Cue 구조(at, 이벤트, 볼륨, 피치, every = N바퀴마다)라서 그대로 Java 로 옮긴다.
// - 탑승: 이미 게임에 들어가 있는 RideSounds 세트(8종)를 그대로 옮겨 와 같이 들어본다.
// 리듬은 실제 동물의 걸음걸이를, 소리는 펫 컨셉의 상징 소리를 크게 싣는다 (발소리는 받침).
// 출력: dev/art/pet-step-preview.html (로컬 확인용, 바닐라 소리 파일이 들어 있어 외부 배포 금지)
import fs from "node:fs";
import path from "node:path";
const ASSETS = path.join(process.env.APPDATA, ".minecraft/assets");
const ix = JSON.parse(fs.readFileSync(path.join(ASSETS, "indexes/17.json"), "utf8")).objects;
const obj = k => { const h = ix[k].hash; return path.join(ASSETS, "objects", h.slice(0, 2), h); };
const SJ = JSON.parse(fs.readFileSync(obj("minecraft/sounds.json"), "utf8"));

// 펫 사이즈 순서 무관. len = 걷기 애니메이션 길이(초). cues: [at, event, volume, pitch, every]
// fly: true 면 발소리 없이 날갯소리만 (공중에 떠 있는 펫).
export const PETS = {
  sparrow: { name: "짱새", lv: 1, len: .7, cue: "총총 짹! 총총 짹짹", real: "참새는 두 발을 모아 깡충 뛰고, 다니는 내내 짹짹 지저귄다.",
    walk: [[0, "entity.parrot.step", .3, 1.7], [.2, "entity.parrot.step", .25, 1.75], [.45, "entity.parrot.ambient", .35, 1.9], [.9, "entity.parrot.ambient", .3, 2, 2]] },
  cat: { name: "검은고양이", lv: 1, len: .8, cue: "(사뿐) … 골골골", real: "고양이는 말랑한 발바닥 패드로 소리 없이 걷는다. 대신 기분 좋은 골골송이 깔린다.",
    walk: [[0, "block.wool.step", .12, 1.5], [.5, "block.wool.step", .1, 1.4], [.2, "entity.cat.purr", .35, 1, 3], [.6, "entity.cat.ambient", .2, 1.2, 7]] },
  rabbit: { name: "마토", lv: 2, len: .7, cue: "톡-띠용! 톡-띠용!", real: "앞발이 톡 닿고 강한 뒷발이 땅을 차서 몸이 통 튀어 오른다. 그 튕김이 띠용.",
    walk: [[0, "block.grass.step", .15, 1.5], [.08, "entity.rabbit.jump", .5, 1.1], [.1, "entity.slime.squish_small", .45, 1.8]] },
  fox: { name: "레디", lv: 1, len: .8, cue: "타닥타닥 킁킁 캥!", real: "여우는 대각선 두 발을 거의 동시에 딛는 가벼운 트롯. 코를 땅에 대고 킁킁거리다 가끔 캥 운다.",
    walk: [[0, "entity.wolf.step", .2, 1.5], [.5, "entity.wolf.step", .2, 1.55], [.3, "entity.fox.sniff", .4, 1.1, 2], [.7, "entity.fox.ambient", .3, 1.2, 5]] },
  redpanda: { name: "바라", lv: 1, len: .9, cue: "폭신폭신 … 끼잉", real: "레서판다는 털 덮인 발바닥 전체로 느긋하게 딛고, 가는 목소리로 끼잉 운다.",
    walk: [[0, "entity.panda.step", .3, 1.35], [.5, "block.moss.step", .3, 1.2], [.7, "entity.panda.ambient", .3, 1.7, 4]] },
  otter: { name: "해달수", lv: 2, len: .8, cue: "철벅철벅 퐁퐁 똑", real: "해달은 젖은 몸으로 둥글게 로핑하며 다녀서 걸음마다 물이 튀고 물방울이 떨어진다.",
    walk: [[0, "entity.axolotl.splash", .25, 1.4], [.15, "block.wet_grass.step", .3, 1.2], [.55, "block.bubble_column.bubble_pop", .35, 1.3], [.8, "block.pointed_dripstone.drip_water", .35, 1.3, 2]] },
  tortoise: { name: "딱지", lv: 3, len: .7, fly: true, cue: "푸덕 … 드르륵 돌 갈림", real: "아기 바위 용: 짧은 돌 날개를 빠르게 치고, 날 때마다 바위 몸이 서로 갈리며 덜그럭거린다.",
    walk: [[0, "entity.ender_dragon.flap", .22, 1.6], [.5, "entity.ender_dragon.flap", .18, 1.7], [.3, "block.stone.step", .3, .7, 2], [.75, "block.gravel.step", .2, .8, 3]] },
  raccoon: { name: "피토", lv: 3, len: .8, cue: "부스럭 달그락달그락", real: "손재주 너구리: 다니면서 주머니 속 잡동사니가 계속 달그락거리고 낙엽을 뒤적인다.",
    walk: [[0, "block.cherry_leaves.step", .25, 1.1], [.5, "block.grass.step", .2, 1.2], [.2, "item.bundle.insert", .4, 1.4], [.7, "item.bundle.remove_one", .35, 1.6, 2]] },
  mole: { name: "두류", lv: 2, len: .8, cue: "파바박 흙 파기 … 찍", real: "두더지는 삽 같은 앞발로 흙을 파헤치며 나아가서 걸음보다 흙 긁는 소리가 크다.",
    walk: [[0, "item.brush.brushing.gravel", .45, 1.3], [.5, "block.gravel.step", .35, 1.3], [.75, "block.gravel.step", .25, 1.5], [.4, "entity.rabbit.ambient", .2, 1.9, 5]] },
  thundersheep: { name: "썬더쉽", lv: 2, len: 1, cue: "폭신 … 파지직!", real: "번개 양: 두꺼운 털이 발소리를 먹고, 털에 모인 전기가 걸음마다 파지직 튄다.",
    walk: [[0, "block.wool.step", .35, .9], [.5, "block.wool.step", .3, .95], [.1, "block.copper_bulb.turn_on", .35, 1.8], [.6, "block.copper_bulb.turn_on", .3, 2, 2], [.3, "entity.sheep.ambient", .25, 1.3, 6]] },
  moonbear: { name: "달투", lv: 3, len: 1.2, cue: "쿠웅 ✧ 쿠웅 ✧", real: "달곰: 곰처럼 발바닥 전체로 무겁게 딛고, 발이 닿을 때마다 달빛 결정이 맑게 울린다.",
    walk: [[0, "entity.polar_bear.step", .5, .8], [.5, "entity.polar_bear.step", .45, .85], [.05, "block.amethyst_block.chime", .45, .9], [.55, "block.amethyst_block.chime", .4, 1.1]] },
  ferret: { name: "장꾸펫", lv: 1, len: .8, cue: "통통통 깍깍깍!", real: "장난꾸러기 족제비: 등을 활처럼 말고 통통 튀며 신나면 깍깍 웃는 소리(도킹)를 낸다.",
    walk: [[0, "entity.wolf.step", .2, 1.8], [.15, "entity.wolf.step", .15, 1.9], [.5, "entity.wolf.step", .2, 1.8], [.3, "entity.chicken.ambient", .3, 1.9, 2]] },
  angelpig: { name: "천사픽", lv: 2, len: .9, fly: true, cue: "포르르 날개 ✧ 꾸잉", real: "천사 돼지는 하늘을 난다. 깃털 날개가 부드럽게 포르르 치고, 천사 종소리와 작은 꿀꿀이 섞인다.",
    walk: [[0, "entity.parrot.fly", .35, 1.1], [.5, "entity.parrot.fly", .3, 1.15], [.25, "block.note_block.chime", .25, 1.3, 2], [.75, "entity.pig.ambient", .25, 1.4, 4]] },
  frog: { name: "가마", lv: 2, len: .8, cue: "철퍽 … 개굴", real: "개구리는 뒷다리로 뛰어 젖은 배와 발이 철퍽 내려앉고, 목주머니로 개굴 운다.",
    walk: [[0, "entity.frog.step", .5, 1], [.05, "entity.slime.squish_small", .3, 1.2], [.5, "entity.frog.ambient", .35, 1.1, 3]] },
  sunlizard: { name: "파로", lv: 3, len: .6, cue: "사사삭 타닥타닥 🔥", real: "태양 도마뱀: 몸을 흔들며 빠르게 종종걸음 치고, 지나간 자리마다 불꽃이 타닥 튄다.",
    walk: [[0, "block.sand.step", .2, 1.4], [.5, "block.sand.step", .2, 1.5], [.1, "block.campfire.crackle", .55, 1.3], [.6, "block.campfire.crackle", .45, 1.5], [.3, "block.lava.pop", .15, 1.6, 3]] },
  vampbat: { name: "블벳", lv: 1, len: .7, fly: true, cue: "파다닥 파다닥 끽", real: "박쥐 날개는 가죽 막이라 얇고 빠르게 펄럭이고, 높은 소리로 끽끽 운다.",
    walk: [[0, "entity.phantom.flap", .25, 2], [.5, "entity.phantom.flap", .22, 2.1], [.3, "entity.bat.ambient", .15, 1.3, 4]] },
  cow: { name: "젖소", lv: 2, len: 1.4, cue: "뚜벅 딸랑 … 뚜벅 딸랑", real: "젖소는 무거운 발굽으로 천천히 딛고, 목에 건 워낭이 걸음마다 딸랑 울린다.",
    walk: [[0, "entity.cow.step", .5, 1], [.5, "entity.cow.step", .45, 1], [.08, "block.note_block.cow_bell", .4, 1], [.58, "block.note_block.cow_bell", .35, .9]] },
  squirrel: { name: "도토리", lv: 1, len: .5, cue: "토도독 … 딱 (도토리)", real: "다람쥐는 짧게 연달아 튀고 멈춘다. 볼에 문 도토리가 가끔 딱 부딪힌다.",
    walk: [[0, "block.wood.step", .2, 1.7], [.25, "block.wood.step", .18, 1.8], [.5, "block.note_block.xylophone", .2, 1.4, 3], [.7, "entity.fox.ambient", .15, 1.9, 6]] },
  beaver: { name: "댐돌이", lv: 1, len: 1, cue: "철벅 … 탁! 사각사각", real: "비버는 젖은 물갈퀴 발로 뒤뚱 걷고, 넓적한 꼬리로 바닥을 탁 치며 나무를 갉는다.",
    walk: [[0, "block.wet_grass.step", .3, 1], [.5, "block.wet_grass.step", .3, 1.05], [.7, "block.mud.step", .5, .8, 2], [.3, "block.wood.hit", .25, 1.6, 3]] },
  woodpecker: { name: "딱따구", lv: 1, len: .55, cue: "총총 따다다다닥!", real: "딱따구리는 땅에서는 깡충 뛰고, 1초에 10~20번 나무를 두드리는 드럼 소리를 낸다.",
    walk: [[0, "entity.parrot.step", .25, 1.2], ...[.3, .38, .46, .54, .62, .7].map((a, i) => [a, "block.wood.hit", .35 - i * .03, 1.8, 2])] },
  hedgehog: { name: "뾰족", lv: 1, len: .5, cue: "토도도도 바스락 킁", real: "고슴도치는 짧은 다리로 종종걸음 치고, 가시가 낙엽에 스치며 코를 킁킁거린다.",
    walk: [[0, "entity.armadillo.step", .25, 1.4], [.5, "entity.armadillo.step", .25, 1.45], [.2, "block.cherry_leaves.step", .3, 1.6], [.7, "entity.fox.sniff", .3, 1.6, 2]] },
  hermitcrab: { name: "집게", lv: 1, len: .6, cue: "딸깍딸깍딸깍 드르륵", real: "소라게는 딱딱한 다리 끝이 여러 번 딸깍이고, 등에 진 껍데기가 바닥에 끌린다.",
    walk: [...[0, .17, .33, .5, .67, .83].map((a, i) => [a, "block.comparator.click", .2, i % 2 ? 1.9 : 1.6]), [.4, "entity.turtle.shamble_baby", .4, 1.4, 2]] },
  monkey: { name: "망고", lv: 1, len: .7, cue: "툭툭 … 우끼끼!", real: "원숭이는 손과 발로 네 박자를 짚고, 장난스럽게 우끼끼 소리를 낸다.",
    walk: [[0, "block.wool.step", .25, 1.3], [.25, "block.wood.step", .15, 1.3], [.5, "block.wool.step", .25, 1.35], [.6, "entity.ocelot.ambient", .3, 1.6, 3]] },
  hamster: { name: "토실", lv: 1, len: .45, cue: "쪼르르 바스락 찍", real: "햄스터는 아주 빠른 종종걸음으로 다니고 볼주머니 속 해바라기씨가 바스락거린다.",
    walk: [[0, "block.wool.step", .15, 2], [.25, "block.wool.step", .13, 2], [.5, "block.wool.step", .15, 2], [.75, "block.wool.step", .13, 2], [.4, "item.bundle.insert", .25, 1.9, 2], [.6, "entity.rabbit.ambient", .15, 2, 5]] },
  ostrich: { name: "깃털이", lv: 2, len: .8, cue: "쿵쿵 푸드덕 … 꽥!", real: "타조는 두 발가락 큰 발로 성큼성큼 무겁게 딛고, 큰 깃털이 흔들리며 가끔 꽥 운다.",
    walk: [[0, "entity.chicken.step", .5, .7], [.5, "entity.chicken.step", .5, .72], [.2, "entity.parrot.fly", .25, .8, 2], [.7, "entity.chicken.ambient", .3, .6, 5]] },
  bee: { name: "꿀벌찌", lv: 2, len: .6, fly: true, cue: "붕붕붕 ~ 끈적", real: "벌은 1초에 200번 넘게 날개를 쳐서 웅웅 소리가 끊이지 않는다. 몸에 묻은 꿀이 끈적인다.",
    walk: [[0, "entity.bee.loop", .3, 1.25, 3], [.5, "block.honey_block.step", .15, 1.4, 2]] },
  beetle: { name: "기사단장", lv: 2, len: .7, cue: "척척척 철컹!", real: "기사 딱정벌레: 다리 여섯 개가 행진하듯 척척 딛고, 갑옷 같은 등껍질이 철컹인다.",
    walk: [[0, "entity.silverfish.step", .25, .8], [.33, "entity.silverfish.step", .25, .85], [.66, "entity.silverfish.step", .25, .8], [.05, "item.armor.equip_iron", .4, 1.3]] },
  penguin: { name: "펭이", lv: 2, len: .7, cue: "뽁! 뽁! 뽁! 뽁!", real: "펭귄은 몸을 좌우로 흔들며 뒤뚱 걷고, 넓적한 발바닥이 뽁 하고 붙었다 떨어진다.",
    walk: [[0, "entity.item.pickup", .35, 1.1], [.5, "entity.item.pickup", .35, .95], [.02, "block.snow.step", .3, 1.2], [.52, "block.snow.step", .3, 1.3], [.8, "entity.parrot.fly", .15, 1.3, 3]] },
  owl: { name: "밤눈", lv: 2, len: .7, cue: "(톡 … 톡) 부-엉", real: "부엉이는 날개 깃털이 톱니 모양이라 소리 없이 움직인다. 들리는 건 낮은 부-엉뿐.",
    walk: [[0, "entity.parrot.step", .15, .9], [.5, "entity.parrot.step", .12, .9], [.2, "block.note_block.flute", .3, .6, 4], [.55, "block.note_block.flute", .3, .5, 4]] },
  clockfox: { name: "톱니", lv: 2, len: .8, cue: "철컥 째깍 철컥 째깍", real: "태엽 여우: 걸음마다 금속 관절이 철컥이고, 몸속 태엽이 일정한 박자로 째깍인다.",
    walk: [[0, "block.copper.step", .35, 1.6], [.5, "block.copper.step", .35, 1.7], [.25, "block.comparator.click", .35, 1.9], [.75, "block.comparator.click", .35, 1.5], [.4, "block.crafter.craft", .15, 1.6, 4]] },
  cloudsheep: { name: "뭉게", lv: 3, len: 1.2, cue: "몽글 … 휘이잉 ~", real: "구름 양이라 무게가 거의 없다. 폭신하게 눌리는 소리와 함께 바람이 감돈다.",
    walk: [[0, "block.powder_snow.step", .3, 1.1], [.5, "block.wool.step", .25, .9], [.2, "entity.breeze.idle_air", .2, 1.3, 2]] },
  deer: { name: "하얀뿔", lv: 3, len: 1.1, cue: "또각또각 … 똑 (잔가지)", real: "사슴은 가는 다리와 뾰족한 발굽으로 가볍게 네 박자를 딛고, 숲 바닥의 잔가지가 똑 부러진다.",
    walk: [[0, "entity.goat.step", .35, 1.1], [.25, "entity.goat.step", .3, 1.15], [.5, "entity.goat.step", .35, 1.1], [.75, "entity.goat.step", .3, 1.15], [.6, "block.bamboo.step", .3, 1.5, 3]] },
  rhino: { name: "뿔소", lv: 3, len: 1.4, cue: "쿠웅 … 쿠웅 흐릉", real: "코뿔소는 2톤 넘는 몸으로 땅을 울리며 딛고, 거친 콧김을 내뿜는다.",
    walk: [[0, "entity.ravager.step", .6, .9], [.5, "entity.ravager.step", .55, .92], [.02, "block.gravel.step", .3, .6], [.3, "entity.horse.breathe", .35, .6, 2]] },
  fairy: { name: "포포", lv: 3, len: .8, fly: true, cue: "윙윙 ✧ 띠링 ✧ 키득", real: "요정은 작은 날개를 빠르게 떨며 날고, 날갯짓마다 반짝이 가루가 맑게 울린다.",
    walk: [[0, "entity.parrot.fly", .2, 1.8], [.5, "entity.parrot.fly", .2, 1.9], [.15, "block.amethyst_block.chime", .4, 1.5], [.65, "block.amethyst_block.chime", .35, 1.8], [.4, "entity.allay.ambient_without_item", .25, 1.3, 4]] },
};

// 게임에 이미 들어가 있는 탑승 효과음 (PipiFacilities RideSounds.java 의 ride 세트 그대로)
const RIDE = {
  redpanda: [1.1, [[.04, "entity.rabbit.jump", .45, 1.15], [.56, "block.moss.step", .55, 1.1], [.78, "block.moss.step", .35, 1.3]]],
  thundersheep: [.6, [[.02, "block.wool.step", .5, .75], [.52, "block.wool.step", .45, .8], [0, "block.note_block.bell", .22, 1, 4], [.25, "block.note_block.bell", .22, 1.26, 4], [.5, "block.note_block.bell", .22, 1.5, 4], [.3, "block.copper_bulb.turn_on", .2, 1.8, 3]]],
  ostrich: [.42, [[.05, "block.grass.step", .45, 1.35], [.55, "block.grass.step", .45, 1.45], [.3, "entity.chicken.ambient", .3, .6, 7]]],
  rhino: [.9, [[.02, "entity.ravager.step", .6, .7], [.52, "entity.ravager.step", .6, .72], [.3, "entity.hoglin.ambient", .3, .75, 4]]],
  penguin: [.8, [[0, "block.powder_snow.step", .4, 1.3], [.25, "block.powder_snow.step", .3, 1.5], [.5, "block.powder_snow.step", .4, 1.35], [.75, "block.powder_snow.step", .3, 1.55], [.4, "entity.chicken.ambient", .25, 1.9, 6]]],
  fairy: [.5, [[0, "entity.ender_dragon.flap", .15, 2], [.5, "entity.ender_dragon.flap", .15, 2], [.25, "entity.allay.hurt", .25, 1.5, 4], [.7, "block.amethyst_block.chime", .25, 1.6, 3]]],
  tortoise: [.8, [[.02, "entity.ender_dragon.flap", .3, 1.5], [.52, "entity.ender_dragon.flap", .3, 1.55], [.3, "block.stone.step", .35, .6, 4]]],
  deer: [1.3, [[.03, "entity.goat.long_jump", .4, 1.25], [.72, "block.grass.step", .6, 1], [.8, "block.grass.step", .45, 1.1]]],
};

// event -> sound files (sounds.json, following "type":"event" references); keeps the file's own volume / pitch
const files = {};
const resolve = (ev, seen = new Set()) => {
  const e = SJ[ev.replace(/^minecraft:/, "")];
  if (!e) throw new Error("no sound event " + ev);
  const out = [];
  for (const s of e.sounds) {
    const o = typeof s === "string" ? { name: s } : s;
    if (o.type === "event") { if (!seen.has(o.name)) { seen.add(o.name); out.push(...resolve(o.name, seen)); } continue; }
    const n = o.name.replace(/^minecraft:/, ""), k = `minecraft/sounds/${n}.ogg`;
    if (!ix[k]) continue;
    if (!files[n]) files[n] = fs.readFileSync(obj(k)).toString("base64");
    out.push([n, o.volume ?? 1, o.pitch ?? 1]);
  }
  return out;
};
const EV = {};
const useEv = ev => { if (!EV[ev]) EV[ev] = resolve(ev).slice(0, 4); return ev; };
const pack = cues => cues.map(([at, ev, v, p, e = 1]) => [at, useEv(ev), v, p, e]);
const DATA = Object.fromEntries(Object.entries(PETS).map(([id, p]) => [id, { len: p.len, walk: pack(p.walk), ride: RIDE[id] ? [RIDE[id][0], pack(RIDE[id][1])] : null }]));
if (process.argv.includes("--json")) { console.log(JSON.stringify(Object.fromEntries(Object.entries(PETS).map(([id, p]) => [id, { len: p.len, walk: p.walk }])))); process.exit(0); }

const esc = s => s.replace(/&/g, "&amp;").replace(/</g, "&lt;");
const cards = Object.entries(PETS).map(([id, p]) => `<button class="c" data-id="${id}"><b>${p.name}</b> <i>Lv${p.lv}${p.fly ? " · 비행" : ""}${RIDE[id] ? " · 탑승" : ""}</i><span class="cue">${esc(p.cue)}</span><span class="real">${esc(p.real)}</span></button>`).join("");
const html = `<!doctype html><meta charset="utf-8"><title>펫 이동 효과음</title><meta name="viewport" content="width=device-width,initial-scale=1">
<style>:root{--bg:#f7f6f2;--card:#fff;--line:#ddd9cf;--txt:#222;--mut:#6b6b6b;--on:#e3eefc}@media (prefers-color-scheme:dark){:root{--bg:#1c1c1b;--card:#262624;--line:#3a3a37;--txt:#eee;--mut:#a3a3a3;--on:#1f3554}}
body{background:var(--bg);color:var(--txt);font-family:system-ui,sans-serif;margin:0;padding:20px 16px}h1{font-size:20px;font-weight:500;margin:0 0 4px}p{color:var(--mut);font-size:14px;margin:0 0 14px}
.bar{display:flex;gap:16px;flex-wrap:wrap;align-items:center;margin-bottom:14px;font-size:14px}.g{display:grid;grid-template-columns:repeat(auto-fill,minmax(210px,1fr));gap:8px}
.c{background:var(--card);color:var(--txt);border:1px solid var(--line);border-radius:10px;padding:10px 12px;text-align:left;font:inherit;cursor:pointer}.c.on{background:var(--on)}.c b{font-weight:500}.c i{font-style:normal;font-size:11px;color:var(--mut)}
.c .cue{display:block;font-size:13px;margin:2px 0 4px}.c .real{display:block;font-size:12px;color:var(--mut);line-height:1.5}button{font:inherit}</style>
<h1>펫 이동 효과음</h1><p>카드를 누르면 5초 동안 걷는 소리를 재생합니다. 박자는 게임 속 걷기 애니메이션 길이 그대로입니다. "탑승" 표시가 있는 펫은 위에서 탑승 소리로 바꿔 들을 수 있습니다(이미 게임에 들어가 있는 소리).</p>
<div class="bar"><label><input type="radio" name="m" value="walk" checked> 혼자 걸을 때</label><label><input type="radio" name="m" value="ride"> 탑승했을 때</label><label>볼륨 <input type="range" id="vol" min="0" max="150" value="100"></label><button id="stop">정지</button></div>
<p id="msg" style="color:#c33"></p><div class="g">${cards}</div>
<script>const D=${JSON.stringify(DATA)};const EV=${JSON.stringify(EV)};const F=${JSON.stringify(files)};
function err(e){document.getElementById("msg").textContent=e&&e.message||e}
let ac,buf={},cur=null,timers=[],live=[];
async function load(k){if(buf[k])return buf[k];const s=atob(F[k]),u=new Uint8Array(s.length);for(let i=0;i<s.length;i++)u[i]=s.charCodeAt(i);return buf[k]=await ac.decodeAudioData(u.buffer)}
function one(ev,p,g,t){const c=EV[ev][Math.floor(Math.random()*EV[ev].length)],s=ac.createBufferSource(),v=ac.createGain();s.buffer=buf[c[0]];s.playbackRate.value=Math.min(2,p*c[2])*(.96+Math.random()*.08);v.gain.value=Math.min(1,g*c[1])*document.getElementById('vol').value/100;s.connect(v);v.connect(ac.destination);s.start(t);live.push(s)}
function stop(){timers.forEach(clearTimeout);timers=[];live.forEach(s=>{try{s.stop()}catch(e){}});live=[];if(cur)cur.classList.remove('on');cur=null}
document.querySelectorAll('.c').forEach(el=>el.onclick=async()=>{
 document.getElementById("msg").textContent="";
 try{ac=ac||new AudioContext();if(ac.state!=="running")await ac.resume();}catch(e){err("소리 재생 오류: "+e.message);return}
 if(cur===el){stop();return}stop();const d=D[el.dataset.id],ride=document.querySelector('[name=m]:checked').value==="ride";
 if(ride&&!d.ride){err("이 펫은 탈 수 없는 펫입니다. 혼자 걸을 때 소리로 들어 주세요.");return}
 cur=el;el.classList.add('on');const len=ride?d.ride[0]:d.len,cues=ride?d.ride[1]:d.walk;
 try{for(const c of cues)for(const f of EV[c[1]])await load(f[0]);}catch(e){err("소리 재생 오류: "+e.message);stop();return}
 const t0=ac.currentTime+.05,loops=Math.max(2,Math.round(5/len));
 for(let n=0;n<loops;n++)for(const [at,ev,v,p,e] of cues){if(n%e)continue;one(ev,p,v,t0+(n+at)*len)}
 timers.push(setTimeout(()=>{if(cur===el)stop()},loops*len*1000+900))});
document.getElementById('stop').onclick=stop;</script>`;
fs.writeFileSync(new URL("./pet-step-preview.html", import.meta.url), html);
console.log("wrote pet-step-preview.html", Math.round(html.length / 1024) + "KB", Object.keys(files).length, "files", Object.keys(EV).length, "events");
