param([Parameter(Mandatory=$true)][string]$AtlasSource)
$ErrorActionPreference='Stop'
$project=Resolve-Path (Join-Path $PSScriptRoot '../..')
Add-Type -AssemblyName System.Drawing
$atlas=[System.Drawing.Bitmap]::FromFile($AtlasSource)
try {
    if($atlas.Width -ne $atlas.Height -or $atlas.Width % 3 -ne 0) {throw 'The mascot atlas must be a square 3 by 3 grid.'}
    if($atlas.GetPixel(0,0).A -ne 0) {throw 'Mascot atlas must have transparent alpha.'}
    $images=Join-Path $project 'app/src/main/res/drawable-nodpi'
    New-Item -ItemType Directory -Path $images -Force | Out-Null
    $destination=Join-Path $images 'moo_on_mascots.png'
    if(Test-Path $destination) {throw 'Mascot atlas already exists; refusing to replace it.'}
    Copy-Item -LiteralPath $AtlasSource -Destination $destination
    Write-Output ('Imported mascot atlas {0} x {1}' -f $atlas.Width,$atlas.Height)
} finally {$atlas.Dispose()}
$fonts=Join-Path $project 'app/src/main/res/font'
$licenses=Join-Path $project 'docs/branding/fonts'
New-Item -ItemType Directory -Path $fonts -Force | Out-Null
New-Item -ItemType Directory -Path $licenses -Force | Out-Null
Invoke-WebRequest -UseBasicParsing -Uri 'https://raw.githubusercontent.com/google/fonts/main/ofl/nunito/Nunito%5Bwght%5D.ttf' -OutFile (Join-Path $fonts 'nunito.ttf')
Invoke-WebRequest -UseBasicParsing -Uri 'https://raw.githubusercontent.com/google/fonts/main/ofl/nunito/OFL.txt' -OutFile (Join-Path $licenses 'Nunito-OFL.txt')
if((Get-Item (Join-Path $fonts 'nunito.ttf')).Length -lt 100000) {throw 'Font download was not a valid font asset.'}
Write-Output 'Bundled Nunito variable font and its SIL Open Font License.'
