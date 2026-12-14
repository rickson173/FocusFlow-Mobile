@echo off
setlocal
set "FF_FIX=%~f0"
powershell.exe -NoProfile -ExecutionPolicy Bypass -Command "$s=Get-Content -LiteralPath $env:FF_FIX -Raw; Invoke-Expression ($s.Substring($s.LastIndexOf('# POWERSHELL_PAYLOAD') + 20))"
set "FF_RC=%ERRORLEVEL%"
echo.
pause
exit /b %FF_RC%
# POWERSHELL_PAYLOAD
$ErrorActionPreference = 'Stop'
try {
 $root = 'C:\Dev\Projetos\FocusFlow-Mobile'
 $kts = Join-Path $root 'app\build.gradle.kts'
 $groovy = Join-Path $root 'app\build.gradle'
 if ((Test-Path -LiteralPath $kts) -and (Test-Path -LiteralPath $groovy)) { throw 'Dois arquivos Gradle encontrados. Escolha manualmente o arquivo ativo.' }
 if (Test-Path -LiteralPath $kts -PathType Leaf) { $path=$kts; $line='    implementation("com.journeyapps:zxing-android-embedded:4.3.0")' }
 elseif (Test-Path -LiteralPath $groovy -PathType Leaf) { $path=$groovy; $line="    implementation 'com.journeyapps:zxing-android-embedded:4.3.0'" }
 else { throw "Gradle nao encontrado em $root" }
 $raw = [IO.File]::ReadAllText($path)
 # Ignore comments while locating the dependency or the dependencies block.
 $masked = [regex]::Replace($raw, '(?s)/\*.*?\*/|(?m)^[ \t]*//[^\r\n]*', {param($m) [regex]::Replace($m.Value,'[^\r\n]',' ')})
 if ($masked -match '(?m)^[ \t]*implementation\s*\(?\s*["'']com\.journeyapps:zxing-android-embedded:[^"'']+["'']') { Write-Host 'ZXing ja consta no Gradle. Nenhuma alteracao.' -ForegroundColor Green; exit 0 }
 if ($masked -match 'com\.journeyapps:zxing-android-embedded') { throw 'Existe uma declaracao ZXing diferente. Confira manualmente para evitar duplicacao.' }
 $matches = [regex]::Matches($masked,'(?m)^[ \t]*dependencies[ \t]*\{')
 if ($matches.Count -ne 1) { throw 'Bloco dependencies nao identificado de forma unica. Nenhum arquivo alterado.' }
 $pos = $matches[0].Index + $matches[0].Length
 $nl = if ($raw.Contains("`r`n")) { "`r`n" } else { "`n" }
 $next = $raw.Insert($pos,$nl+$line+$nl)
 $backup = $path + '.focusflow-zxing-' + [guid]::NewGuid().ToString('N') + '.bak'
 Copy-Item -LiteralPath $path -Destination $backup
 $temp = $path + '.' + [guid]::NewGuid().ToString('N') + '.tmp'
 try {
  [IO.File]::WriteAllText($temp,$next,(New-Object System.Text.UTF8Encoding($false)))
  [IO.File]::Replace($temp,$path,$null)
 } finally { if (Test-Path -LiteralPath $temp) { Remove-Item -LiteralPath $temp -Force } }
 Write-Host 'ZXing 4.3.0 adicionado com sucesso.' -ForegroundColor Green
 Write-Host "Backup: $backup"
 Write-Host 'Abra o Android Studio, clique em Sync Now e execute o aplicativo.'
 exit 0
} catch { Write-Host $_.Exception.Message -ForegroundColor Red; exit 1 }
