@echo off
REM SFS Approved Documents Import to Revamped Production - Step 5

cd ..

if not exist target\classes mkdir target\classes

echo Checking Java compiler...
javac -version
if errorlevel 1 goto ERROR_JAVA

echo.
echo Building classpath from Shared folder...
echo.

REM Build full classpath with all JARs from Shared folder
set CP=..\Shared\dfc.jar
set CP=%CP%;..\Shared\commons-lang-2.6.jar
set CP=%CP%;..\Shared\log4j-api-2.13.3.jar
set CP=%CP%;..\Shared\log4j-core-2.13.3.jar
set CP=%CP%;..\Shared\log4j-1.2-api-2.13.3.jar
set CP=%CP%;..\Shared\activation.jar
set CP=%CP%;..\Shared\jaxb-api.jar
set CP=%CP%;..\Shared\jaxb-impl.jar
set CP=%CP%;..\Shared\jaxb-core-3.0.1.jar
set CP=%CP%;..\Shared\jaxb-runtime-3.0.1.jar
set CP=%CP%;..\Shared\jaxb-xjc.jar
set CP=%CP%;..\Shared\jakarta.xml.bind-api-3.0.1.jar
set CP=%CP%;..\Shared\jakarta.activation-2.0.1.jar
set CP=%CP%;..\Shared\istack-commons-runtime-4.0.1.jar
set CP=%CP%;..\Shared\txw2-3.0.1.jar

echo Classpath configured with 15 JAR files
echo.

echo Compiling required classes...
javac -d target\classes -cp "%CP%" src\main\java\com\nabard\sfs\migration\DocumentumSessionManager.java
if errorlevel 1 goto ERROR_COMPILE

javac -d target\classes -cp "target\classes;%CP%" src\main\java\com\nabard\sfs\migration\SFSApprovedDocumentsImportOperation.java
if errorlevel 1 goto ERROR_COMPILE

echo.
echo Copying resources...
copy /Y src\main\resources\application-prod-revamp.properties target\classes\application.properties >nul
copy /Y src\main\resources\log4j2.xml target\classes\ >nul
copy /Y src\main\resources\dfc-prod-revamp.properties target\classes\dfc.properties >nul
copy /Y src\main\resources\dfc.keystore target\classes\ >nul
echo Configuration: Revamped Production Environment (application-prod-revamp.properties + dfc-prod-revamp.properties + dfc.keystore)

echo.
echo ====================================================================================================
echo Compilation successful! Running approved documents import to Revamped Production...
echo ====================================================================================================
echo.

REM Run the Java import with JVM security arguments
java --add-opens java.base/sun.security.x509=ALL-UNNAMED --add-opens java.base/sun.security.util=ALL-UNNAMED --add-opens java.base/java.lang=ALL-UNNAMED -Dcom.documentum.shared.security.keystore="%CD%\target\classes\dfc.keystore" -Ddfc.config.dir="%CD%\target\classes" -cp "target\classes;%CP%" com.nabard.sfs.migration.SFSApprovedDocumentsImportOperation

echo.
echo ====================================================================================================
echo Approved documents import to Revamped Production completed!
echo ====================================================================================================
echo.

exit /b 0

:ERROR_JAVA
echo.
echo ERROR: Java compiler (javac) not found!
echo You need JDK 11 or higher (not JRE).
echo.
pause
exit /b 1

:ERROR_COMPILE
echo.
echo ERROR: Compilation failed!
echo.
pause
exit /b 1
