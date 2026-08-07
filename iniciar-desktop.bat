@echo off
setlocal
title Sistema Mec - App Desktop
cd /d "%~dp0"

where node >nul 2>nul
if errorlevel 1 (
  echo [ERRO] Node.js nao encontrado. Instale em https://nodejs.org e tente de novo.
  echo.
  pause
  exit /b 1
)

if not exist "server\node_modules" (
  echo Instalando dependencias do servidor ^(primeira vez^)...
  pushd server
  call npm install
  popd
)

if not exist "desktop\node_modules" (
  echo Instalando dependencias do desktop ^(Electron, pode demorar^)...
  pushd desktop
  call npm install
  popd
)

echo.
echo Iniciando o App Desktop... (o MySQL precisa estar rodando)
cd desktop
call npm start
echo.
echo App encerrado.
pause
