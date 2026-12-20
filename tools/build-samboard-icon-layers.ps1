<#
.SYNOPSIS
Builds SamBoard adaptive icon layer PNGs from docs/assets/logo_sam.png.

.DESCRIPTION
Scales the full SamBoard logo (docs/assets/logo_sam.png) into deterministic
launcher icon layers and extracts the multicolor "S" mark for the themed-icon
silhouette. Outputs into patches/src/main/resources/gboard/appicon:

  ic_samboard_launcher_background.png        432x432 full-bleed brand dark (day)
  ic_samboard_launcher_background_night.png  432x432 (night, deeper brand dark)
  ic_samboard_launcher_foreground.png        432x432 RGBA, whole logo scaled to fill
  ic_samboard_launcher_monochrome.png        432x432 RGBA, white S silhouette (Android 13+ themed)
  ic_samboard_legacy.png                     192x192 RGBA, whole logo scaled (pre-26 launchers)

Run from the repository root:
  powershell -NoProfile -ExecutionPolicy Bypass -File tools/build-samboard-icon-layers.ps1

The output is deterministic; re-running produces byte-identical files.
#>
[CmdletBinding()]
param(
    [string]$SourceLogo = "docs/assets/logo_sam.png",
    [string]$OutputDir  = "patches/src/main/resources/gboard/appicon"
)

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$sourcePath = (Resolve-Path $SourceLogo).Path
$outDir     = (Resolve-Path $OutputDir).Path

# --- Tuned thresholds for this fixed source logo -------------------------------
# S is bright/saturated (orange top RGB 254,99,0; yellow left; white right),
# card is dark blue-gray (RGB ~58,63,74). Classify by brightness + red dominance.
$CardDark    = [System.Drawing.Color]::FromArgb(255, 58, 63, 74)  # background fill
$CardNight   = [System.Drawing.Color]::FromArgb(255, 50, 54, 61)  # slightly deeper for night
$BrightCut   = 120       # luminance above which a pixel is "S"
$WhiteCut    = 200       # R,G,B all above this => white part of S
$ScanMaxY    = 1150      # S lives in the upper card; keys + orange Enter key sit below

function Test-IsS([System.Drawing.Color]$c) {
    $max = [Math]::Max($c.R, [Math]::Max($c.G, $c.B))
    $isWhite     = $c.R -ge $WhiteCut -and $c.G -ge $WhiteCut -and $c.B -ge $WhiteCut
    $isSaturated = $c.R -gt ($c.B + 30) -and $max -ge $BrightCut   # orange / yellow
    return ($isWhite -or $isSaturated)
}

# --- Load source, locate the S bounding box, build the S silhouette ------------
# $src stays alive until every layer that needs the full logo is rendered.
$src = [System.Drawing.Bitmap]::FromFile($sourcePath)
$minX = $src.Width; $maxX = -1; $minY = $src.Height; $maxY = -1
$scanTo = [Math]::Min($src.Height, $ScanMaxY)
for ($y = 0; $y -lt $scanTo; $y += 2) {
    for ($x = 0; $x -lt $src.Width; $x += 2) {
        $c = $src.GetPixel($x, $y)
        if ((Test-IsS $c)) {
            if ($x -lt $minX) { $minX = $x }
            if ($x -gt $maxX) { $maxX = $x }
            if ($y -lt $minY) { $minY = $y }
            if ($y -gt $maxY) { $maxY = $y }
        }
    }
}
if ($maxX -lt 0) { $src.Dispose(); throw "No S mark pixels found in $sourcePath" }
$pad = 8
$cropX = [Math]::Max(0, $minX - $pad)
$cropY = [Math]::Max(0, $minY - $pad)
$cropW = [Math]::Min($src.Width  - $cropX, ($maxX - $minX) + 1 + (2 * $pad))
$cropH = [Math]::Min($src.Height - $cropY, ($maxY - $minY) + 1 + (2 * $pad))
Write-Host "S mark bounding box: x=$minX..$maxX y=$minY..$maxY (crop ${cropX},${cropY} ${cropW}x${cropH})"

# S keeps its colors; everything else on the card becomes transparent.
$sBmp = New-Object System.Drawing.Bitmap -ArgumentList $cropW, $cropH, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt $cropH; $y++) {
    for ($x = 0; $x -lt $cropW; $x++) {
        $c = $src.GetPixel($cropX + $x, $cropY + $y)
        if (Test-IsS $c) { $sBmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(255, $c.R, $c.G, $c.B)) }
        else { $sBmp.SetPixel($x, $y, [System.Drawing.Color]::Transparent) }
    }
}

# --- Helper: solid color bitmap ------------------------------------------------
function New-Solid([int]$w, [int]$h, [System.Drawing.Color]$color) {
    $bmp = New-Object System.Drawing.Bitmap -ArgumentList $w, $h, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.Clear($color)
    $g.Dispose()
    return $bmp
}

# --- Helper: fit source into target box preserving aspect, centered ------------
function Scale-FitCenter([System.Drawing.Bitmap]$srcImg, [int]$boxW, [int]$boxH) {
    $ratio = [Math]::Min($boxW / $srcImg.Width, $boxH / $srcImg.Height)
    $newW = [Math]::Max(1, [int][Math]::Round($srcImg.Width  * $ratio))
    $newH = [Math]::Max(1, [int][Math]::Round($srcImg.Height * $ratio))
    $scaled = New-Object System.Drawing.Bitmap -ArgumentList $newW, $newH, ([System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($scaled)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
    $g.PixelOffsetMode   = [System.Drawing.Drawing2D.PixelOffsetMode]::HighQuality
    $g.SmoothingMode     = [System.Drawing.Drawing2D.SmoothingMode]::HighQuality
    $g.DrawImage($srcImg, 0, 0, $newW, $newH)
    $g.Dispose()
    return $scaled
}

function Save-Png([System.Drawing.Bitmap]$bmp, [string]$name) {
    $path = Join-Path $outDir $name
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $len = (Get-Item $path).Length
    $bmp.Dispose()
    Write-Host "Wrote $name ($len bytes)"
}

$canvas = 432   # 108dp * 4px (xxxhdpi) adaptive icon canvas
$safe   = 288   # 72dp * 4px safe zone (monochrome silhouette)

# --- 1) Foreground: the whole logo scaled to fill the 432px canvas -------------
$fg = Scale-FitCenter $src $canvas $canvas
Save-Png $fg "ic_samboard_launcher_foreground.png"

# --- 2) Monochrome: white S silhouette on transparent canvas -------------------
$fitM = Scale-FitCenter $sBmp $safe $safe
$mono = New-Solid $canvas $canvas ([System.Drawing.Color]::Transparent)
$g = [System.Drawing.Graphics]::FromImage($mono)
$g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
$offX = [int](($canvas - $fitM.Width)  / 2)
$offY = [int](($canvas - $fitM.Height) / 2)
$g.DrawImage($fitM, $offX, $offY, $fitM.Width, $fitM.Height)
$g.Dispose()
$fitM.Dispose()
# Recolor every non-transparent pixel to white, preserving alpha.
for ($y = 0; $y -lt $mono.Height; $y++) {
    for ($x = 0; $x -lt $mono.Width; $x++) {
        $c = $mono.GetPixel($x, $y)
        if ($c.A -gt 0) { $mono.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($c.A, 255, 255, 255)) }
    }
}
Save-Png $mono "ic_samboard_launcher_monochrome.png"

# --- 3) Backgrounds: full-bleed solid dark card (day + night) ------------------
# The foreground logo is opaque, so these only show through if the foreground
# is ever swapped; the adaptive-icon XML still requires a background layer.
Save-Png (New-Solid $canvas $canvas $CardDark)  "ic_samboard_launcher_background.png"
Save-Png (New-Solid $canvas $canvas $CardNight) "ic_samboard_launcher_background_night.png"

# --- 4) Legacy 192px for pre-API-26 launchers: the whole logo scaled ----------
$legacySize = 192
$legacy = Scale-FitCenter $src $legacySize $legacySize
Save-Png $legacy "ic_samboard_legacy.png"

$sBmp.Dispose()
$src.Dispose()
Write-Host "Done. Icon layers written to $outDir"
