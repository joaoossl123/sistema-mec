@echo off
setlocal
title Sistema Mec
cd /d "%~dp0"

:menu
cls
echo ============================================
echo             SISTEMA MEC - INICIAR
echo ============================================
echo.
echo   [1] Servidor Web + API    (localhost:3000)
echo   [2] App Desktop           (janela do programa)
echo   [3] Tunel p/ celular      (URL https publica)
echo   [4] Servidor + Tunel      (abre 2 janelas)
echo   [5] Sair
echo.
set /p "opc=Escolha uma opcao (1-5): "

if "%opc%"=="1" ( call "%~dp0iniciar-servidor.bat" & goto menu )
if "%opc%"=="2" ( call "%~dp0iniciar-desktop.bat" & goto menu )
if "%opc%"=="3" ( call "%~dp0iniciar-tunel.bat" & goto menu )
if "%opc%"=="4" (
  start "" "%~dp0iniciar-servidor.bat"
  echo Aguardando o servidor subir para abrir o tunel...
  timeout /t 6 >nul
  start "" "%~dp0iniciar-tunel.bat"
  goto menu
)
if "%opc%"=="5" exit /b 0
goto menu
