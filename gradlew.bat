@echo off
rem Restore official gradle-wrapper.jar from the original starter repository.
if not exist "%~dp0gradle\wrapper\gradle-wrapper.jar" (
  echo Missing official gradle-wrapper.jar. Copy it from the original RainBlade911/Munch repository. 1>&2
  exit /b 1
)
if defined JAVA_HOME (
  "%JAVA_HOME%\bin\java.exe" -classpath "%~dp0gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain %*
) else (
  java -classpath "%~dp0gradle\wrapper\gradle-wrapper.jar" org.gradle.wrapper.GradleWrapperMain %*
)
