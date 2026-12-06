@echo off
cd /d "%~dp0server"
if not exist node_modules (
  echo Instalando dependencias...
  call npm install
)
echo.
echo Backend en marcha. Deja esta ventana abierta.
echo Prueba: http://192.168.0.35:3000/health
echo.
call npm start
pause
