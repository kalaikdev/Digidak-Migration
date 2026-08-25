@echo off
REM SFS Metadata Export - Separate Batch File
REM This batch file compiles and runs ONLY the metadata export
REM Uses the same compiled classes from Step 1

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

echo Compiling DocumentumSessionManager.java...
javac -d target\classes -cp "%CP%" src\main\java\com\nabard\sfs\migration\DocumentumSessionManager.java
if errorlevel 1 goto ERROR_COMPILE

echo.
echo Compiling SFSMetadataExportOperation.java...
javac -d target\classes -cp "target\classes;%CP%" src\main\java\com\nabard\sfs\migration\SFSMetadataExportOperation.java
if errorlevel 1 goto ERROR_COMPILE

echo.
echo Copying resources...
copy /Y src\main\resources\application.properties target\classes\ >nul
copy /Y src\main\resources\log4j2.xml target\classes\ >nul
copy /Y src\main\resources\dfc.properties target\classes\ >nul

echo.
echo ====================================================================================================
echo Compilation successful! Running metadata export...
echo ====================================================================================================
echo.

REM Run the Java metadata export directly
java -cp "target\classes;%CP%" com.nabard.sfs.migration.SFSMetadataExportOperation

echo.
echo ====================================================================================================
echo Metadata export completed!
echo ====================================================================================================
echo.

exit /b 0

:ERROR_JAVA
echo.
echo ERROR: Java compiler (javac) not found!
echo You need JDK 11 or higher (not JRE).
echo Download: https://www.oracle.com/java/technologies/javase-jdk11-downloads.html
echo.
pause
exit /b 1

:ERROR_COMPILE
echo.
echo ERROR: Compilation of SFSMetadataExportOperation.java failed!
echo.
pause
exit /b 1
