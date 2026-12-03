@echo off
setlocal
set "GRADLE_VERSION=9.9.3"
set "GRADLE_SHA256=4f2135b741f272acc88c168a52202a0a63fceee0cd61ee753da79694cd2b1e4b"
set "DIST_URL=https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip"
if not defined GRADLE_USER_HOME set "GRADLE_USER_HOME=%USERPROFILE%\.gradle"
set "CACHE_ROOT=%GRADLE_USER_HOME%\tcf-trainer\bootstrap"
set "INSTALL_DIR=%CACHE_ROOT%\gradle-%GRADLE_VERSION%"
set "GRADLE_EXE=%INSTALL_DIR%\bin\gradle.bat"

powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $version='%GRADLE_VERSION%'; $cache='%CACHE_ROOT%'; $install='%INSTALL_DIR%'; $gradle='%GRADLE_EXE%'; if (Test-Path $gradle) { $existing=(& $gradle --version 2>$null | Out-String); if ($existing -match ('Gradle\s+' + [regex]::Escape($version))) { exit 0 }; Remove-Item $install -Recurse -Force }; New-Item -ItemType Directory -Force -Path $cache | Out-Null; $id=[guid]::NewGuid().ToString('N'); $archive=Join-Path $cache ('gradle-' + $version + '-' + $id + '.zip'); $stage=Join-Path $cache ('gradle-stage-' + $id); try { Invoke-WebRequest -Uri '%DIST_URL%' -OutFile $archive; $actual=(Get-FileHash -Algorithm SHA256 $archive).Hash.ToLower(); if ($actual -ne '%GRADLE_SHA256%') { throw 'Gradle SHA-256 mismatch' }; Expand-Archive -Path $archive -DestinationPath $stage; $unpacked=Join-Path $stage ('gradle-' + $version); if (!(Test-Path (Join-Path $unpacked 'bin\gradle.bat'))) { throw 'Gradle archive did not contain the expected launcher' }; if (Test-Path $install) { Remove-Item $install -Recurse -Force }; Move-Item $unpacked $install } finally { if (Test-Path $archive) { Remove-Item $archive -Force }; if (Test-Path $stage) { Remove-Item $stage -Recurse -Force } }"
if errorlevel 1 exit /b 3
if not exist "%GRADLE_EXE%" (
  echo Gradle installation failed.
  exit /b 3
)
pushd "%~dp0"
call "%GRADLE_EXE%" --no-daemon %*
set "EXIT_CODE=%ERRORLEVEL%"
popd
exit /b %EXIT_CODE%
