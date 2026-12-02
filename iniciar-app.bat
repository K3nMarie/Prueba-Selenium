@echo off
REM Inicia MyMind Web en modo de pruebas (habilita /__test__/reset y /__test__/db-fail)
cd /d "%~dp0app"
pip install -r ..\requirements.txt
set MYMIND_TEST_MODE=1
python app.py
