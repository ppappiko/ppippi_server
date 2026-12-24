// Picture of 아함카라 for the 소원의 비석 window (PipiTravel RaidGateScreen):  node dev/art/make-ahamkara-gate-art.mjs [out.png]
import path from "node:path"; import { fileURLToPath } from "node:url";
import { render } from "./lib-blocks.mjs"; import { ahamkara } from "./make-ahamkara-boss.mjs"; import { bind } from "./ahamkara/moves.mjs"; import { posed } from "./sorrow/motion.mjs";
const here = path.dirname(fileURLToPath(import.meta.url)), k = ahamkara(), D = bind(k);
render(k.scene(posed(k, D, "idle", 1)), { w: 712, h: 600, bg: [[112, 40, 34], [16, 6, 12]], glowHalo: true, halo: .35, yaw: 24, pitch: 4, fit: [-74, 74, -34, 114], file: process.argv[2] ?? path.resolve(here, "../pipi-travel/assets/pipitravel/textures/gui/raid_ahamkara.png") });
