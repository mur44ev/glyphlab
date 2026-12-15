param(
    [Parameter(ValueFromRemainingArguments = $true)]
    [string[]]$PreviewArgs
)
$ErrorActionPreference = "Stop"
$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
$OutDir = Join-Path $Root "out\preview-classes"

New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

$Sources = @(
    (Join-Path $Root "src\dev\mur4ev\glyphmatrix\GlyphEffect.java"),
    (Join-Path $Root "src\dev\mur4ev\glyphmatrix\MatrixCanvas.java"),
    (Join-Path $Root "src\dev\mur4ev\glyphmatrix\PhoneStatus.java"),
    (Join-Path $Root "src\dev\mur4ev\glyphmatrix\IdleEffects.java"),
    (Join-Path $Root "src\dev\mur4ev\glyphmatrix\InteractiveEffects.java"),
    (Join-Path $Root "src\dev\mur4ev\glyphmatrix\KittenMotion.java"),
    (Join-Path $Root "src\dev\mur4ev\glyphmatrix\KittenRenderer.java"),
    (Join-Path $Root "src\dev\mur4ev\glyphmatrix\CatEffects.java"),
    (Join-Path $Root "tools\preview\KittenCheck.java"),
    (Join-Path $Root "tools\preview\DesktopPreview.java")
)

javac --release 17 -encoding UTF-8 -d $OutDir @Sources
if ($LASTEXITCODE -ne 0) { exit $LASTEXITCODE }

java -cp $OutDir dev.mur4ev.glyphmatrix.preview.DesktopPreview @PreviewArgs
exit $LASTEXITCODE
