# Explicitly run only after both students agree on ownership of Main.java.
$ErrorActionPreference='Stop'
Set-Location (Split-Path -Parent $PSScriptRoot)
$file='java/src/main/java/com/dsla/app/Main.java'
$path=(Resolve-Path $file).Path
$text=[IO.File]::ReadAllText($path)
$anchor='public static void main(String[] args) {'
$marker='// DSLA CUDA dispatch (Arqam)'
if ($text.Contains($marker)) {Write-Host 'CUDA dispatch already installed';exit 0}
if ([regex]::Matches($text,[regex]::Escape($anchor)).Count -ne 1) {throw 'Main.java changed; coordinate manual merge'}
if ($text -match '(?i)"cuda"') {throw 'Possible existing CUDA command; coordinate before editing'}
$insert=@'

        // DSLA CUDA dispatch (Arqam)
        if (args.length > 0 && "cuda".equals(args[0])) {
            com.dsla.cuda.CudaCli.main(java.util.Arrays.copyOfRange(args, 1, args.length));
            return;
        }
'@
$text=$text.Replace($anchor,$anchor+$insert)
$enc=New-Object System.Text.UTF8Encoding($false)
[IO.File]::WriteAllText($path,$text,$enc)
Write-Host 'CUDA dispatch inserted; review git diff, compile/test, then commit Main.java separately.'
