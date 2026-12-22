# 삐삐서버 전용 런처 (PipiLauncher)

`PipiLauncher.exe` 하나만 실행하면 다음이 순서대로 진행됩니다.

1. 삐삐서버 런처 창이 열립니다.
2. Microsoft 계정으로 로그인합니다.
3. **플레이**를 누르면 런처가 알아서 처리합니다.
   - 마인크래프트 1.21.1, Java, NeoForge 21.1.192, 서버 모드를 설치하거나 업데이트합니다.
   - 게임을 켜고 서버(`121.185.92.226:25565`)에 바로 접속합니다.

- 게임 파일은 **런처 전용 폴더** `%APPDATA%\.pipi-launcher\game`에 설치됩니다. 플레이어의 원래 `.minecraft`는 건드리지 않습니다.
- C# WinForms로 만들었고 .NET Framework 4.8을 씁니다. 4.8은 Windows 10/11에 기본으로 들어 있으므로 따로 설치할 필요가 없습니다. 결과물은 DLL 없이 **exe 파일 하나**입니다.

## 폴더 구성

| 경로 | 내용 |
|---|---|
| `src/` | 런처 소스 (`Auth` 로그인, `GameInstaller`/`JavaRuntime` 설치, `ModSync` 모드, `GameLauncher` 실행, `MainForm` 화면) |
| `server-config.json` | exe에 내장되는 기본 서버 설정 |
| `tools/make-manifest.mjs` | 모드 목록(manifest) 생성기 |
| `tools/make-icon.mjs` | 아이콘 생성기 (오리지널 픽셀 병아리 '삐삐') |
| `manifest.example.json` | manifest 예시 |
| `build.ps1` | 빌드 스크립트 |

## 빌드

준비물: .NET SDK 8 이상(이 PC에 설치됨). node는 아이콘을 만들 때만 필요합니다.

```powershell
powershell -ExecutionPolicy Bypass -File build.ps1
```

결과물은 `dist\PipiLauncher.exe`입니다. `-Desktop`을 붙이면 바탕화면에도 복사됩니다.

## ① Azure 앱 등록 (처음 한 번, 반드시 필요)

마인크래프트 정품 로그인은 Microsoft OAuth를 씁니다. 그래서 우리 런처용 **앱 ID(client id)**가 필요합니다. 이 ID는 비밀값이 아니라 공개되는 값입니다.

1. https://portal.azure.com 에 Microsoft 계정으로 로그인합니다.
2. **앱 등록(App registrations)** → **새 등록**을 누르고 다음처럼 입력합니다.
   - 이름: `PipiLauncher` (아무 이름이나 괜찮습니다)
   - 지원되는 계정 유형: **개인 Microsoft 계정만** (Personal Microsoft accounts only)
   - 리디렉션 URI: 비워 둡니다. 디바이스 코드 방식이라 필요 없습니다.
3. 만든 앱에서 **인증(Authentication)** → **고급 설정**으로 가서 **퍼블릭 클라이언트 흐름 허용(Allow public client flows)**을 **예**로 바꾸고 저장합니다.
4. **개요** 화면의 **애플리케이션(클라이언트) ID**를 복사해 `server-config.json`의 `msClientId`에 넣고 다시 빌드합니다.
5. **Mojang 승인 신청을 해야 합니다.** 새로 만든 앱 ID는 Minecraft API 사용 승인을 받기 전까지 `login_with_xbox` 단계에서 403 오류가 납니다. 이때 런처에는 "로그인 서버가 이 런처의 앱 ID를 아직 허용하지 않았습니다"라고 뜹니다.
   - 신청서: https://aka.ms/mce-reviewappid
   - 앱 ID와 런처 용도(개인 서버 전용 런처)를 적어 제출합니다. 승인까지 며칠 걸릴 수 있습니다.

> 로그인 방식: 런처는 **코드만** 보여 줍니다. 플레이어는 브라우저로 Microsoft 공식 페이지(microsoft.com/link)를 열어 그 코드를 넣고 직접 로그인합니다. 런처는 비밀번호를 보지도, 저장하지도 않습니다.

## ② 모드 업데이트 방식 (manifest)

런처는 **우리가 관리하는 manifest JSON 한 개**를 보고 `game\mods`를 그 목록과 똑같이 맞춥니다.

- 목록에 있는 jar는 sha1로 검증합니다. 없거나 다르면 새로 받습니다.
- 목록에 없는 jar는 **삭제**합니다. 서버 전용 클라이언트라서 엄격하게 관리합니다.
- `news` 항목은 런처의 소식 칸에 표시됩니다. 저장소 맨 위의 `업데이트 소식.txt`에 `[2026-12-16] 제목`과 내용을 적어 두면 위에서부터 5개가 들어갑니다(파일이 없으면 모드 목록). 모드는 그대로고 소식만 바꿔도 `모드팩 업데이트.bat`으로 올릴 수 있습니다.
- `server` 항목(선택)이 있으면 exe를 다시 배포하지 않고도 접속 주소를 바꿀 수 있습니다.
- `config` 항목(선택)으로 설정 파일도 배포할 수 있습니다. `overwrite:false`이면 처음 한 번만 받습니다.

### 추천: GitHub 릴리스 `modpack-latest`

> **간단한 방법:** 저장소 맨 위의 `모드팩 업데이트.bat`을 더블클릭하면 아래 2~3단계가 자동으로 진행돼요.
> manifest를 만들고, 릴리스와 비교해서 바뀐 jar만 올리고, 빠진 jar는 지우고, 마지막에 다시 받아서 sha1을 확인해요.
> 올리기 전에 목록을 보여 주고 Y를 눌러야 진행해요. GitHub 로그인은 이 PC의 git 로그인을 빌려 써요.
> 미리보기만 하려면 `node tools/publish-modpack.mjs --dry-run`을 실행하세요.
> (`tools/publish-modpack.mjs`, 대상: `ppappiko/ppippi_server` 릴리스 `modpack-latest`)

1. 모드를 빌드해 서버 `mods/`에 넣습니다(지금 하던 대로).
2. manifest를 만듭니다.

   ```powershell
   node tools/make-manifest.mjs --base-url https://github.com/OWNER/REPO/releases/download/modpack-latest
   ```

   서버 `mods/`의 `*.jar`를 해시해서 `dist\manifest.json`을 만듭니다. `.bak` 파일은 제외됩니다.
   서버에는 없고 클라이언트만 쓰는 모드(예: JourneyMap)는 `client-mods.json`에 Modrinth 주소·sha1·크기를 적어 두면 자동으로 함께 들어갑니다. 이런 모드는 jar를 릴리스에 올릴 필요가 없습니다.
3. GitHub 저장소에 `modpack-latest` 릴리스를 만들고 **jar 3개와 `manifest.json`**을 올립니다. 이미 있으면 같은 이름 파일을 교체합니다.
4. `server-config.json`의 `manifestUrl`을 `https://github.com/OWNER/REPO/releases/download/modpack-latest/manifest.json`으로 설정합니다. 처음 한 번만 하면 됩니다.
5. 다음부터는 2~3번만 반복하면 됩니다. 친구들이 런처에서 **플레이**를 누를 때마다 자동으로 업데이트됩니다.

`--base-url`과 `manifestUrl`은 정적 파일을 올릴 수 있는 곳이면 어디든 괜찮습니다(웹 서버, R2, S3 등). 로컬 테스트에는 `file:///C:/...` 경로나 일반 경로도 쓸 수 있습니다.

## ③ 설정 덮어쓰기 (다시 빌드하지 않고)

exe 옆에 `server-config.json`을 두면 그 안의 값이 내장 설정보다 우선합니다. 빈 값은 무시됩니다.

```json
{ "serverHost": "121.185.92.226", "serverPort": 25565, "manifestUrl": "https://…/manifest.json", "msClientId": "…" }
```

## 플레이어 PC에 저장되는 것

| 경로 | 내용 |
|---|---|
| `%APPDATA%\.pipi-launcher\game\` | 게임 파일, 모드, 설정, 스크린샷, 로그 |
| `%APPDATA%\.pipi-launcher\auth.dat` | 로그인 토큰. Windows DPAPI(현재 사용자 전용)로 암호화됩니다 |
| `%APPDATA%\.pipi-launcher\launcher.json` | RAM 설정 |
| `%APPDATA%\.pipi-launcher\launcher.log` | 런처 로그 (토큰은 기록하지 않음) |

로그아웃하면 `auth.dat`가 삭제됩니다. 처음 설치할 때는 약 1GB를 받습니다. 그다음부터는 바뀐 파일만 받습니다.

## 개발용 자체 점검

환경변수 `PIPI_LAUNCHER_SELFTEST=1`을 켜고 `PipiLauncher.exe --selftest <manifest 경로>`로 실행합니다. 로그인 없이 다음을 확인합니다.

1. 설치
2. 모드 동기화
3. 게임 실행 후 90초 동안 꺼지지 않는지

결과는 `launcher.log`의 `SELFTEST` 줄에 남습니다. 정품 토큰이 없으므로 서버 접속 자체는 거부되는 게 정상입니다.

## 문제 해결

| 증상 | 확인할 것 |
|---|---|
| 로그인 403 | 앱 ID가 Mojang 승인 전입니다(①-5). |
| "Xbox 프로필이 없습니다" | xbox.com에 한 번 로그인해 프로필을 만듭니다. |
| "Java 에디션을 보유하고 있지 않습니다" | 해당 계정에 Java 에디션 구매 기록이 없습니다. Game Pass 사용자는 공식 런처를 한 번 실행합니다. |
| 게임이 바로 꺼짐 | 설정 → 로그 폴더 열기에서 `launcher.log`와 `game\logs\latest.log`를 확인합니다. |
| 모드가 이상함 | 설정 → **모드 다시 받기**를 누릅니다. |
| 메모리 부족 | 설정에서 RAM을 조절합니다(권장 4~6GB). |
