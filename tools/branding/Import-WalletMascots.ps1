param(
    [Parameter(Mandatory=$true)][string]$SourceFile,
    [switch]$InspectOnly
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Drawing
$bitmap = [System.Drawing.Bitmap]::new($SourceFile)
try {
    if ($bitmap.Width -ne $bitmap.Height -or $bitmap.Width % 3 -ne 0) { throw 'Expected a square 3 x 3 atlas.' }
    Write-Output ("Atlas: {0} x {1}" -f $bitmap.Width,$bitmap.Height)
    foreach ($point in @(@(100,400),@(210,410),@(250,420),@(1,1),@(400,400),@(620,410))) {
        $value = $bitmap.GetPixel($point[0],$point[1])
        Write-Output ("({0},{1}) alpha={2} rgb={3},{4},{5}" -f $point[0],$point[1],$value.A,$value.R,$value.G,$value.B)
    }
    if ($bitmap.GetPixel(0,0).A -ne 0) { throw 'Transparent alpha is required.' }
} finally { $bitmap.Dispose() }
if (-not $InspectOnly) {
    $destination = Join-Path $PSScriptRoot '../../app/src/main/res/drawable-nodpi/moo_on_wallet_mascots_v2.png'
    if (Test-Path $destination) { throw 'Destination already exists; choose a new version instead of overwriting.' }
    Copy-Item -LiteralPath $SourceFile -Destination $destination
    Write-Output 'Imported moo_on_wallet_mascots_v2.png'
}
