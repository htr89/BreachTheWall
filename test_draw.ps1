Add-Type -AssemblyName System.Drawing
$bmp = New-Object System.Drawing.Bitmap 100, 100
$g = [System.Drawing.Graphics]::FromImage($bmp)
$attrs = New-Object System.Drawing.Imaging.ImageAttributes
$rect = New-Object System.Drawing.Rectangle 0, 0, 100, 100
try {
    $g.DrawImage([System.Drawing.Image]$bmp, $rect, 0, 0, 100, 100, [System.Drawing.GraphicsUnit]::Pixel, $attrs)
    Write-Host "Success"
} catch {
    Write-Host "Error: $_"
}
