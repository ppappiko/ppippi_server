# 별빛 섬 정거장 안내판 이미지 (512 x 256 = 지도 4 x 2칸) -> dev/pipi-rpg/res/isle/board_<n>.png
#   powershell -ExecutionPolicy Bypass -File dev/art/make-isle-boards.ps1
# Text in [brackets] is drawn as a key cap. Lines that are too wide shrink to fit.
Add-Type -AssemblyName System.Drawing
$out = Join-Path $PSScriptRoot "..\pipi-rpg\res\isle"
New-Item -ItemType Directory -Force $out | Out-Null

$boards = @(
  @{ n = 0; icon = "①"; title = "별빛 제단"; sub = "삐삐서버에 오신 걸 환영해요"; lines = @(
    "[U] 퀘스트   [P] 파티   [K] 스킬   [M] 지도",
    "[Z] 탈것 고르기   [Alt] 전투 모드   [``] 목표 접기",
    "다른 플레이어 우클릭 → 거래 · 파티 초대",
    "갇혔을 땐 [R] 길게 누르기 → 긴급 탈출",
    "빛기둥이 선 정거장을 차례로 우클릭하세요") },
  @{ n = 1; icon = "②"; title = "바라 들판"; sub = "포획과 탑승"; lines = @(
    "1. 펫 조련사에게 별빛 포획틀 받기",
    "2. 포획틀을 들고 우클릭 누른 채 조준 → 떼면 던지기",
    "3. 포획틀이 3번 흔들리고 버티면 성공!",
    "4. [Z] 탈것 고르기에서 바라를 골라 타기",
    "야생에서는 몽둥이로 체력을 깎으면 잘 잡혀요") },
  @{ n = 2; icon = "③"; title = "무기 제단"; sub = "들고 있는 무기가 곧 직업"; lines = @(
    "검 = 전사 · 활 = 궁수 · 지팡이 = 마법사",
    "[Alt] 전투 모드를 켜면 아래 칸이 스킬로",
    "좌클릭 평타 · [1] [2] [3] 공격 · [4] 버프",
    "우클릭 회복 · [R] 궁극기 · 스페이스 두 번 대시",
    "[K] 스킬 창에서 쓸 스킬을 바꿔 달 수 있어요") },
  @{ n = 3; icon = "④"; title = "작은 공방"; sub = "펫이 일하는 내 거주지"; lines = @(
    "땅 문서로 마을의 빈 부지를 내 거주지로",
    "청사진으로 펫 창고 · 작업대 · 연구소 · 농장",
    "적성이 맞는 펫을 배치하면 알아서 생산해요",
    "일하는 펫은 배가 고파요 → 먹이 챙기기",
    "연구소에서 새 제작법, 대장간에서 장비 · 강화") },
  @{ n = 4; icon = "⑤"; title = "지도의 샘"; sub = "길을 잃지 않는 법"; lines = @(
    "[M] 지도: 마을 · 야생 · 레이드 위치",
    "워프석을 열면 그 사이를 바로 이동해요",
    "[U] 퀘스트 창: 촌장의 메인 이야기와 일일 퀘스트",
    "레이드는 비석을 우클릭해 파티로 도전",
    "준비됐으면 길 끝의 별의 안내자에게!") },
  @{ n = 5; icon = "⑥"; title = "별의 안내자"; sub = "출발 전 마지막 준비"; lines = @(
    "안내자를 우클릭해 닉네임을 정하세요 (2~10자)",
    "닉네임은 채팅 · 이름표 · 파티 창에 보여요",
    "별빛 포획틀은 이 섬에 두고 가야 해요",
    "닉네임을 정하면 공동 마을로 출발!",
    "즐거운 모험 되세요 ✦") }
)

$W = 512; $H = 256
$bg = [System.Drawing.Color]::FromArgb(255, 20, 18, 44)
$panel = [System.Drawing.Color]::FromArgb(255, 32, 28, 66)
$lilac = [System.Drawing.Color]::FromArgb(255, 190, 160, 255)
$gold = [System.Drawing.Color]::FromArgb(255, 255, 214, 110)
$white = [System.Drawing.Color]::FromArgb(255, 238, 236, 250)
$muted = [System.Drawing.Color]::FromArgb(255, 170, 165, 205)
$capBg = [System.Drawing.Color]::FromArgb(255, 70, 60, 130)
$fontName = "Malgun Gothic"

function Get-Parts([string]$line) {
  $parts = @(); $rest = $line
  while ($rest.Length -gt 0) {
    $i = $rest.IndexOf("[")
    if ($i -lt 0) { $parts += @{ cap = $false; t = $rest }; break }
    if ($i -gt 0) { $parts += @{ cap = $false; t = $rest.Substring(0, $i) } }
    $j = $rest.IndexOf("]", $i)
    $parts += @{ cap = $true; t = $rest.Substring($i + 1, $j - $i - 1) }
    $rest = $rest.Substring($j + 1)
  }
  return ,$parts
}

function Measure-Line($g, $parts, $font, $capFont) {
  $sum = 0
  foreach ($p in $parts) {
    if ($p.cap) { $sum += $g.MeasureString($p.t, $capFont).Width + 8 } else { $sum += $g.MeasureString($p.t, $font).Width - 4 + 5 * ($p.t.Length - $p.t.TrimEnd().Length) }
  }
  return $sum
}

foreach ($b in $boards) {
  $bmp = New-Object System.Drawing.Bitmap $W, $H
  $g = [System.Drawing.Graphics]::FromImage($bmp)
  $g.SmoothingMode = "AntiAlias"; $g.TextRenderingHint = "AntiAliasGridFit"
  $g.Clear($bg)
  # frame + header band
  $g.FillRectangle((New-Object System.Drawing.SolidBrush $panel), 6, 6, $W - 12, $H - 12)
  $g.DrawRectangle((New-Object System.Drawing.Pen $lilac, 3), 4, 4, $W - 9, $H - 9)
  $g.FillRectangle((New-Object System.Drawing.SolidBrush ([System.Drawing.Color]::FromArgb(255, 50, 40, 100))), 7, 7, $W - 14, 58)
  $g.FillRectangle((New-Object System.Drawing.SolidBrush $lilac), 7, 65, $W - 14, 2)
  foreach ($s in @(@(470, 20), @(492, 44), @(456, 50), @(486, 226))) {   # little stars
    $g.FillEllipse((New-Object System.Drawing.SolidBrush $gold), $s[0], $s[1], 4, 4)
  }
  $titleFont = New-Object System.Drawing.Font $fontName, 22, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
  $subFont = New-Object System.Drawing.Font $fontName, 15, ([System.Drawing.FontStyle]::Regular), ([System.Drawing.GraphicsUnit]::Pixel)
  $g.DrawString($b.icon + " " + $b.title, $titleFont, (New-Object System.Drawing.SolidBrush $gold), 18, 10)
  $g.DrawString($b.sub, $subFont, (New-Object System.Drawing.SolidBrush $muted), 20, 40)
  # lines
  $y = 78
  foreach ($line in $b.lines) {
    $parts = Get-Parts $line
    $size = 17.0
    do {
      $font = New-Object System.Drawing.Font $fontName, $size, ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
      $capFont = New-Object System.Drawing.Font $fontName, ($size - 3), ([System.Drawing.FontStyle]::Bold), ([System.Drawing.GraphicsUnit]::Pixel)
      $lineW = Measure-Line $g $parts $font $capFont
      $size -= 0.5
    } while ($lineW -gt ($W - 44) -and $size -gt 11)
    $x = 22.0
    $g.FillEllipse((New-Object System.Drawing.SolidBrush $lilac), 12, $y + 9, 5, 5)
    foreach ($p in $parts) {
      if ($p.cap) {
        $tw = $g.MeasureString($p.t, $capFont).Width
        $rect = New-Object System.Drawing.RectangleF ($x + 1), ($y + 1), ($tw + 4), 23
        $g.FillRectangle((New-Object System.Drawing.SolidBrush $capBg), $rect)
        $g.DrawRectangle((New-Object System.Drawing.Pen $lilac, 1.5), $rect.X, $rect.Y, $rect.Width, $rect.Height)
        $g.DrawString($p.t, $capFont, (New-Object System.Drawing.SolidBrush $gold), ($x + 3), ($y + 3))
        $x += $tw + 8
      } else {
        $g.DrawString($p.t, $font, (New-Object System.Drawing.SolidBrush $white), $x, $y)
        $x += $g.MeasureString($p.t, $font).Width - 4 + 5 * ($p.t.Length - $p.t.TrimEnd().Length)
      }
    }
    $y += 34
  }
  $file = Join-Path $out ("board_" + $b.n + ".png")
  $bmp.Save($file, [System.Drawing.Imaging.ImageFormat]::Png)
  $g.Dispose(); $bmp.Dispose()
  Write-Output $file
}
