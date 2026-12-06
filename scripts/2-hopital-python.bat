@echo off
REM Serveur CORBA des hopitaux (Python) - a lancer depuis Anaconda Prompt
REM netnafess    : omniidl (generation des stubs)
REM netnafess-py : omniORB 4.2.3 (execution du serveur)
cd /d "%~dp0..\python-hopital"
title Hopitaux CORBA (Python)
if not exist hopital\__init__.py (
  call conda activate netnafess
  omniidl -bpython ..\idl\Hopital.idl
)
call conda activate netnafess-py
python serveur_hopital.py
pause