# Generates the Google Play store icon and feature graphic.
Add-Type -AssemblyName System.Drawing

$proj = Split-Path -Parent $PSScriptRoot
$store = Join-Path $proj 'store'
New-Item -ItemType Directory -Force -Path $store | Out-Null

# 512x512 icon. The repository already contains the final icon; if it was
# deleted, rebuild it from the 192 px launcher PNG (valid, but lower quality).
$iconDst = Join-Path $store 'icon-512.png'
if (-not (Test-Path $iconDst)) {
    $fallback = Join-Path $proj 'app\res\mipmap-xxxhdpi\ic_launcher.png'
    if (-not (Test-Path $fallback)) {
        throw "Missing $iconDst and fallback $fallback"
    }
    $srcImg = [System.Drawing.Image]::FromFile($fallback)
    $outImg = New-Object System.Drawing.Bitmap(512, 512, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $gg = [System.Drawing.Graphics]::FromImage($outImg)
    $gg.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $gg.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $gg.DrawImage($srcImg, 0, 0, 512, 512)
    $gg.Dispose()
    $outImg.Save($iconDst, [System.Drawing.Imaging.ImageFormat]::Png)
    $outImg.Dispose()
    $srcImg.Dispose()
}

function New-RoundedPath([single]$x, [single]$y, [single]$w, [single]$h, [single]$r) {
    $p = New-Object System.Drawing.Drawing2D.GraphicsPath
    $d = $r * 2
    $p.AddArc($x, $y, $d, $d, 180, 90)
    $p.AddArc($x + $w - $d, $y, $d, $d, 270, 90)
    $p.AddArc($x + $w - $d, $y + $h - $d, $d, $d, 0, 90)
    $p.AddArc($x, $y + $h - $d, $d, $d, 90, 90)
    $p.CloseFigure()
    return $p
}

$W = 1024
$H = 500
$bmp = New-Object System.Drawing.Bitmap($W, $H, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::AntiAlias
$g.CompositingQuality = [System.Drawing.Drawing2D.CompositingQuality]::HighQuality
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::AntiAliasGridFit

$rect = New-Object System.Drawing.Rectangle(0, 0, $W, $H)
$bg = New-Object System.Drawing.Drawing2D.LinearGradientBrush(
    $rect,
    [System.Drawing.Color]::FromArgb(255, 8, 13, 28),
    [System.Drawing.Color]::FromArgb(255, 47, 27, 72),
    18.0)
$g.FillRectangle($bg, $rect)

# soft glow
$glow = New-Object System.Drawing.Drawing2D.GraphicsPath
$glow.AddEllipse(620, -140, 620, 620)
$pgb = New-Object System.Drawing.Drawing2D.PathGradientBrush($glow)
$pgb.CenterColor = [System.Drawing.Color]::FromArgb(34, 255, 255, 255)
$pgb.SurroundColors = @([System.Drawing.Color]::FromArgb(0, 255, 255, 255))
$g.FillPath($pgb, $glow)

# stars
$rnd = New-Object System.Random(7)
for ($i = 0; $i -lt 55; $i++) {
    $x = $rnd.Next(0, $W)
    $y = $rnd.Next(0, $H)
    $a = 18 + $rnd.Next(0, 50)
    $b = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb($a, 255, 255, 255))
    $g.FillEllipse($b, $x, $y, 2, 2)
    $b.Dispose()
}

# tower on the right
function Draw-Block([single]$x, [single]$y, [single]$w, [single]$h, [System.Drawing.Color]$c) {
    $bp = New-RoundedPath $x $y $w $h 8
    $br = New-Object System.Drawing.SolidBrush($c)
    $g.FillPath($br, $bp)
    $hp = New-RoundedPath ($x + 5) ($y + 5) ($w - 10) 6 3
    $hb = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(60, 255, 255, 255))
    $g.FillPath($hb, $hp)
    $br.Dispose(); $hb.Dispose(); $bp.Dispose(); $hp.Dispose()
}

Draw-Block 698 372 250 46 ([System.Drawing.Color]::FromArgb(255, 6, 214, 160))
Draw-Block 728 316 190 46 ([System.Drawing.Color]::FromArgb(255, 255, 209, 102))
Draw-Block 758 260 130 46 ([System.Drawing.Color]::FromArgb(255, 239, 71, 111))
Draw-Block 788 204 70 46 ([System.Drawing.Color]::FromArgb(255, 255, 255, 255))

# perfect ring
$pen = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(210, 255, 209, 102), 5)
$g.DrawEllipse($pen, 754, 176, 138, 138)
$pen.Dispose()

# shadow under the tower
$shadow = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(90, 0, 0, 0))
$g.FillEllipse($shadow, 676, 414, 300, 34)
$shadow.Dispose()

# headline
$fontSky = New-Object System.Drawing.Font('Arial Black', 74, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$fontStack = New-Object System.Drawing.Font('Arial Black', 104, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$fontTag = New-Object System.Drawing.Font('Arial', 21, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)
$fontBadge = New-Object System.Drawing.Font('Arial', 15, [System.Drawing.FontStyle]::Bold, [System.Drawing.GraphicsUnit]::Pixel)

$white = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)
$gold = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255, 255, 209, 102))
$gray = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(220, 235, 238, 255))

$g.DrawString('SKY', $fontSky, $white, 58, 118)
$g.DrawString('STACK', $fontStack, $gold, 52, 172)
$g.DrawString('ONE TAP.  ENDLESS TOWER.', $fontTag, $gray, 64, 300)

# badges
$badges = @('12 SKINS', 'LEADERBOARD', 'FREE')
$bx = 64
foreach ($text in $badges) {
    $sz = $g.MeasureString($text, $fontBadge)
    $pw = $sz.Width + 30
    $ph = 34
    $path = New-RoundedPath $bx 372 $pw $ph ($ph / 2)
    $fill = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(24, 255, 255, 255))
    $g.FillPath($fill, $path)
    $border = New-Object System.Drawing.Pen([System.Drawing.Color]::FromArgb(70, 255, 209, 102), 1.2)
    $g.DrawPath($border, $path)
    $g.DrawString($text, $fontBadge, $gray, ($bx + 15), 380)
    $fill.Dispose(); $border.Dispose(); $path.Dispose()
    $bx += $pw + 12
}

$g.Dispose()
$feature = Join-Path $store 'feature-graphic-1024x500.png'
$bmp.Save($feature, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()

$fontSky.Dispose(); $fontStack.Dispose(); $fontTag.Dispose(); $fontBadge.Dispose()
$white.Dispose(); $gold.Dispose(); $gray.Dispose()
$bg.Dispose(); $pgb.Dispose(); $glow.Dispose()

Write-Host "Store icon: $iconDst"
Write-Host "Feature graphic: $feature"
