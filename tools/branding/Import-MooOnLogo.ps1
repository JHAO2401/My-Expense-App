param([Parameter(Mandatory = $true)][string]$Source)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$image = [System.Drawing.Bitmap]::FromFile($Source)
try {
    if ($image.Width -ne $image.Height) { throw 'The launcher logo must be square.' }
    if ($image.GetPixel(0, 0).A -ne 0) { throw 'The logo must have a transparent background.' }
    $directory = Join-Path $PSScriptRoot '../../app/src/main/res/drawable-nodpi'
    New-Item -ItemType Directory -Path $directory -Force | Out-Null
    $destination = Join-Path $directory 'moo_on_logo.png'
    if (Test-Path $destination) { throw 'The Moo On logo already exists; refusing to overwrite it.' }
    Copy-Item -LiteralPath $Source -Destination $destination
    Write-Output ('Imported transparent Moo On logo: {0} x {1}' -f $image.Width, $image.Height)
} finally {
    $image.Dispose()
}
