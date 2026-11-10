@echo off
rem Fa que el mobil (o l'emulador) connectats per USB arriben al backend de l'ordinador (port 8080).
rem Cal tornar-lo a executar cada vegada que es reconnecta el cable o es reinicia l'emulador.
set ADB=%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe
for /f "skip=1 tokens=1,2" %%a in ('"%ADB%" devices') do (
  if "%%b"=="device" (
    "%ADB%" -s %%a reverse tcp:8080 tcp:8080
    echo Connectat: %%a
  )
)
pause
