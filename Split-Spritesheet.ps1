param (
    [Parameter(Mandatory=$true)]
    [string]$ImagePath
)

Add-Type -AssemblyName System.Drawing

$outputDir = Join-Path $PSScriptRoot "app\src\main\res\drawable"
if (-not (Test-Path $outputDir)) {
    Write-Host "Output directory not found. Please ensure this script is in the root of the BreachTheWall project." -ForegroundColor Red
    exit
}

Write-Host "Loading image: $ImagePath..."
$bmp = [System.Drawing.Bitmap]::FromFile($ImagePath)
$cols = 4
$rows = 3
$cellW = [int]($bmp.Width / $cols)
$cellH = [int]($bmp.Height / $rows)

Write-Host "Image size: $($bmp.Width)x$($bmp.Height). Slicing into $cellW x $cellH squares..."

# Strict order as requested in the prompt
$names = @(
    "ic_attacker.png", "ic_builder.png", "ic_cannon.png", "ic_death.png",
    "ic_upgrader.png", "ic_wall.png", "ic_arrow.png", "ic_cannonball.png",
    "ic_builder_anim.png", "ic_death_anim.png", "ic_aura.png", "empty.png"
)

$index = 0
for ($r = 0; $r -lt $rows; $r++) {
    for ($c = 0; $c -lt $cols; $c++) {
        if ($index -ge $names.Length) { break }
        $fileName = $names[$index]
        
        if ($fileName -ne "empty.png") {
            $rect = New-Object System.Drawing.Rectangle ($c * $cellW), ($r * $cellH), $cellW, $cellH
            $cropped = $bmp.Clone($rect, $bmp.PixelFormat)
            
            # Create a true 32-bit ARGB bitmap for transparency
            $transparentBmp = New-Object System.Drawing.Bitmap $cellW, $cellH, "Format32bppArgb"
            $g = [System.Drawing.Graphics]::FromImage($transparentBmp)
            $g.Clear([System.Drawing.Color]::Transparent)
            
            # Sample background color (top-left pixel)
            $bgColor = $cropped.GetPixel(0, 0)
            
            # Define a generous tolerance range (removes noise/anti-aliasing)
            $tol = 75
            $r1 = [math]::Max(0, $bgColor.R - $tol)
            $g1 = [math]::Max(0, $bgColor.G - $tol)
            $b1 = [math]::Max(0, $bgColor.B - $tol)
            $r2 = [math]::Min(255, $bgColor.R + $tol)
            $g2 = [math]::Min(255, $bgColor.G + $tol)
            $b2 = [math]::Min(255, $bgColor.B + $tol)
            
            $lowColor = [System.Drawing.Color]::FromArgb($r1, $g1, $b1)
            $highColor = [System.Drawing.Color]::FromArgb($r2, $g2, $b2)
            
            $attrs = New-Object System.Drawing.Imaging.ImageAttributes
            $attrs.SetColorKey($lowColor, $highColor)
            
            # Draw the image using the ColorKey attributes
            $destRect = New-Object System.Drawing.Rectangle 0, 0, $cellW, $cellH
            
            # Overload: DrawImage(Image, Rectangle, int, int, int, int, GraphicsUnit, ImageAttributes)
            $g.DrawImage([System.Drawing.Image]$cropped, $destRect, 0, 0, $cellW, $cellH, [System.Drawing.GraphicsUnit]::Pixel, $attrs)
            
            $destPath = Join-Path $outputDir $fileName
            $transparentBmp.Save($destPath, [System.Drawing.Imaging.ImageFormat]::Png)
            Write-Host "Saved: $fileName to res/drawable (Background Removed)"
            
            # Cleanup
            $g.Dispose()
            $attrs.Dispose()
            $transparentBmp.Dispose()
            $cropped.Dispose()
        }
        $index++
    }
}

$bmp.Dispose()
Write-Host "Successfully extracted and replaced all 11 sprites!" -ForegroundColor Green
