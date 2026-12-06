@echo off
REM ==================================================================
REM  Démarre le broker ActiveMQ (adaptez le chemin à votre installation)
REM  Console web : http://localhost:8161/admin  (admin / admin)
REM ==================================================================
set ACTIVEMQ_HOME=C:\netnafess-outils\apache-activemq-5.16.7
title ActiveMQ
"%ACTIVEMQ_HOME%\bin\activemq.bat" start
pause
