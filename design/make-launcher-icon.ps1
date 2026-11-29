# Builds the adaptive launcher icon layers from the square brand icon.
# Usage (from the repository root):
#   ./design/make-launcher-icon.ps1 -Source design/app-icon-source.png -Res android/app/src/main/res -PlayStore android/app/src/main/ic_launcher-playstore.png
param([string]$Source, [string]$Res, [string]$PlayStore)
Add-Type -AssemblyName System.Drawing
$ErrorActionPreference = 'Stop'

$src = [System.Drawing.Bitmap]::FromFile($Source)
$w = $src.Width; $h = $src.Height

# Background color: median of samples taken on the flat green area.
$samples = @()
foreach ($p in @(@(0.5,0.08),@(0.08,0.5),@(0.92,0.5),@(0.5,0.92),@(0.2,0.2),@(0.8,0.8))) {
    $samples += $src.GetPixel([int]($w*$p[0]), [int]($h*$p[1]))
}
$r = ($samples | ForEach-Object R | Sort-Object)[3]
$g = ($samples | ForEach-Object G | Sort-Object)[3]
$b = ($samples | ForEach-Object B | Sort-Object)[3]
$bg = [System.Drawing.Color]::FromArgb(255, $r, $g, $b)
"Background #{0:X2}{1:X2}{2:X2}" -f $r, $g, $b

# Bounding box of the symbol: opaque pixels clearly different from the background,
# away from the rounded corners.
$minX = $w; $minY = $h; $maxX = 0; $maxY = 0
$m = [int]($w * 0.12)
for ($y = $m; $y -lt $h - $m; $y += 1) {
    for ($x = $m; $x -lt $w - $m; $x += 1) {
        $c = $src.GetPixel($x, $y)
        if ($c.A -lt 250) { continue }
        $d = [Math]::Abs($c.R - $r) + [Math]::Abs($c.G - $g) + [Math]::Abs($c.B - $b)
        if ($d -gt 24) {
            if ($x -lt $minX) { $minX = $x }; if ($x -gt $maxX) { $maxX = $x }
            if ($y -lt $minY) { $minY = $y }; if ($y -gt $maxY) { $maxY = $y }
        }
    }
}
$bw = $maxX - $minX + 1; $bh = $maxY - $minY + 1
"Symbol box: $minX,$minY ${bw}x$bh"
$cx = $minX + $bw / 2.0; $cy = $minY + $bh / 2.0

# Draws the symbol on a size x size canvas filled with the background, scaled so the
# symbol's diagonal takes $fraction of the canvas (centred on its own box).
function New-Layer([int]$size, [double]$fraction) {
    $diag = [Math]::Sqrt($bw * $bw + $bh * $bh)
    $scale = ($size * $fraction) / $diag
    $bmp = New-Object System.Drawing.Bitmap($size, $size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $gr = [System.Drawing.Graphics]::FromImage($bmp)
    $gr.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $gr.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $gr.SmoothingMode = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
    $gr.Clear($bg)
    # Source rectangle: the box plus a margin of flat background, so edges blend in.
    $pad = 12
    $sx = [Math]::Max($minX - $pad, 0); $sy = [Math]::Max($minY - $pad, 0)
    $sw = [Math]::Min($bw + 2 * $pad, $w - $sx); $sh = [Math]::Min($bh + 2 * $pad, $h - $sy)
    $dx = $size / 2.0 - ($cx - $sx) * $scale; $dy = $size / 2.0 - ($cy - $sy) * $scale
    $attr = New-Object System.Drawing.Imaging.ImageAttributes
    $attr.SetWrapMode([System.Drawing.Drawing2D.WrapMode]::TileFlipXY)
    $dest = New-Object System.Drawing.Rectangle([int][Math]::Round($dx), [int][Math]::Round($dy), [int][Math]::Round($sw * $scale), [int][Math]::Round($sh * $scale))
    $gr.DrawImage($src, $dest, $sx, $sy, $sw, $sh, [System.Drawing.GraphicsUnit]::Pixel, $attr)
    $gr.Dispose()
    return $bmp
}

# Adaptive icon: 108dp canvas, safe zone is a 66dp circle. Diagonal at 60dp keeps
# the whole symbol (badge included) inside it.
$densities = @{ 'mdpi' = 108; 'hdpi' = 162; 'xhdpi' = 216; 'xxhdpi' = 324; 'xxxhdpi' = 432 }
foreach ($d in $densities.Keys) {
    $dir = Join-Path $Res "mipmap-$d"
    New-Item -ItemType Directory -Force $dir | Out-Null
    $bmp = New-Layer $densities[$d] (60.0 / 108.0)
    $bmp.Save((Join-Path $dir 'ic_launcher_foreground.png'), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

# Play Store icon: 512x512 full square (the store rounds the corners itself).
$bmp = New-Layer 512 0.78
$bmp.Save($PlayStore, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
$src.Dispose()
"done"
