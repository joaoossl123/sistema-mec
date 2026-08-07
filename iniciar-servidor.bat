@echo off
setlocal
title Sistema Mec - Servidor Web
cd /d "%~dp0"

where node >nul 2>nul
if errorlevel 1 (
  echo [ERRO] Node.js nao encontrado. Instale em https://nodejs.org e tente de novo.
  echo.
  pause
  exit /b 1
)

if not exist "server\node_modules" (
  echo Instalando dependencias do servidor ^(primeira vez, pode demorar^)...
  pushd server
  call npm install
  popd
)

if not exist "server\.env" (
  echo [AVISO] server\.env nao encontrado. Copiando de .env.example...
  copy "server\.env.example" "server\.env" >nul
  echo.
  echo  ^>^>^> Edite server\.env com a senha do seu MySQL e rode de novo. ^<^<^<
  echo.
  pause
)

echo.
echo ==================================================
echo  Sistema Mec - Servidor Web + API
echo  Local:  http://localhost:3000
echo  (o MySQL precisa estar rodando)
echo  (feche esta janela para parar o servidor)
echo ==================================================
echo.
start "" cmd /c "timeout /t 3 >nul & start http://localhost:3000"
cd server
call npm start
echo.
echo Servidor encerrado.
pause
