@echo off
pushd "%~dp0test-data"
call newman run module_2.postman_collection.json
rem Module 8: access rules (needs Keycloak, it is part of the stack)
call newman run module_8.postman_collection.json
popd
pause
