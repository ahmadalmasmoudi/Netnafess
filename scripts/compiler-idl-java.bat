@echo off
REM ==================================================================
REM  Génère les stubs Java CORBA à partir de idl\Hopital.idl (idlj du JDK 8)
REM  -fclient : seulement le côté client (le serveur est en Python)
REM  -pkgPrefix : place le module IDL "hopital" dans com.netnafess.corba
REM ==================================================================
cd /d "%~dp0.."
idlj -fclient -pkgPrefix hopital com.netnafess.corba -td src\main\java idl\Hopital.idl
echo Stubs generes dans src\main\java\com\netnafess\corba\hopital
pause
