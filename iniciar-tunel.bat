@echo off
setlocal
title Sistema Mec - Tunel (acesso pelo celular)
cd /d "%~dp0"

if not exist "tools\cloudflared.exe" (
  echo [ERRO] tools\cloudflared.exe nao encontrado.
  echo Baixe em: https://github.com/cloudflare/cloudflared/releases
  echo e salve como tools\cloudflared.exe
  echo.
  pause
  exit /b 1
)

echo.
echo O servidor precisa estar rodando (use iniciar-servidor.bat).
echo Vai aparecer uma URL https://xxxxx.trycloudflare.com - copie e use no app do celular.
echo (mantenha esta janela aberta enquanto estiver usando)
echo.
tools\cloudflared.exe tunnel --url http://localhost:3000
echo.
echo Tunel encerrado.
pause
