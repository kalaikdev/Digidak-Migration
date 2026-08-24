# SFS Migration - Troubleshooting Guide

## Common Issues and Solutions

---

## Build Issues

### Issue 1: Maven is not recognized

**Error**:
```
ERROR: Maven is not found. Please ensure Maven is installed and in system PATH.
```

**Causes**:
- Maven not installed
- Maven not in system PATH
- Command Prompt cache not updated

**Solutions**:

1. **Install Maven**:
   - Download: https://maven.apache.org/download.cgi
   - Extract to: `C:\Program Files\Apache-Maven-3.9.x\`

2. **Add to PATH**:
   ```powershell
   setx PATH "%PATH%;C:\Program Files\Apache-Maven-3.9.x\bin"
   ```

3. **Verify Installation**:
   - Close all Command Prompts
   - Open new Command Prompt
   - Run: `mvn -version`
   - Should show Maven version and Java version

---

### Issue 2: Java is not recognized

**Error**:
```
ERROR: Java not found. Please install Java 17 or place bundled Java in 'java' folder.
```

**Causes**:
- Java not installed
- Java not in PATH
- Only JRE installed (need JDK)

**Solutions**:

1. **Check if Java is installed**:
   ```bash
   java -version
   ```

2. **Check if it's JDK (not JRE)**:
   - Need JDK for compilation
   - Look for `bin\javac.exe` (compiler)
   - JRE only has `bin\java.exe`

3. **Install JDK 11 or Higher**:
   - Download: https://www.oracle.com/java/technologies/javase-jdk11-downloads.html
   - Or: https://www.microsoft.com/openjdk
   - Install to: `C:\Program Files\Java\jdk-11` (or jdk-17)

4. **Add to PATH**:
   ```powershell
   setx PATH "%PATH%;C:\Program Files\Java\jdk-11\bin"
   ```

5. **Verify**:
   - Close all Command Prompts
   - Open new Command Prompt
   - Run: `java -version` and `javac -version`
   - Both should show JDK version

---

### Issue 3: Maven compilation fails with "dfc.jar not found"

**Error**:
```
[ERROR] Failed to execute goal org.apache.maven.plugins:maven-compiler-plugin:...
[ERROR] COMPILATION ERROR: dfc.jar not found
```

**Causes**:
- Shared folder doesn't exist
- dfc.jar missing from Shared folder
- pom.xml path incorrect

**Solutions**:

1. **Check Shared folder exists**:
   ```bash
   dir "D:\NB Digidak Migration\Shared\"
   ```
   Should show: dfc.jar, commons-lang-2.6.jar, log4j-*.jar

2. **If Shared folder is missing**:
   - Check if it's at a different location
   - Copy from Digidak: `D:\NB Digidak Migration\DigidakMigration\..\Shared\`
   - Or copy from Documentum installation

3. **Update pom.xml path if needed**:
   - Edit `D:\NB Digidak Migration\SFS\pom.xml`
   - Change `${project.basedir}/../Shared/` to correct path
   - Example: `C:/Documentum/Shared/dfc.jar`

4. **Verify JAR files**:
   ```bash
   ls -la "D:\NB Digidak Migration\Shared\dfc.jar"
   ls -la "D:\NB Digidak Migration\Shared\commons-lang-2.6.jar"
   ```

---

### Issue 4: Maven compilation fails with Java version mismatch

**Error**:
```
[ERROR] Source option 11 is no longer supported. Use 12 or later.
```

**Cause**: Maven configured for Java 11, but system has different version

**Solution**:

Edit pom.xml:
```xml
<properties>
    <maven.compiler.source>17</maven.compiler.source>
    <maven.compiler.target>17</maven.compiler.target>
</properties>
```

Change to match your Java version (run `java -version` to check)

---

## Runtime Issues

### Issue 5: Cannot connect to EDMS repository

**Error**:
```
[ERROR] Unable to connect to repository EDMS
[ERROR] Session creation failed: Connection refused
```

**Causes**:
- Docbrokers not accessible
- Network connectivity issue
- Credentials incorrect
- Documentum Client not installed

**Solutions**:

1. **Verify Docbroker connectivity**:
   ```bash
   ping WSMUMECMCONT1
   ping WSMUMECMCONT2
   ```
   Both should respond to ping

2. **Check credentials**:
   - Edit: `D:\NB Digidak Migration\SFS\src\main\resources\application.properties`
   - Verify: `dctm.username=dm_bof_registry`
   - Verify: `dctm.password=dm_bof_registry` (or correct password)

3. **Test with Digidak**:
   - If Digidak export works, SFS should work
   - Same credentials and repository

4. **Verify Documentum Client**:
   - Check if DFC library can load
   - Look for: `C:\Documentum\` installation
   - Or: Check CLASSPATH in run-export.bat

5. **Check Firewall**:
   - Port 1489 may be blocked
   - Contact network admin to open port for docbrokers

---

### Issue 6: No files exported / Empty CSV files

**Error**: 
```
Export completes but no CSV files created
Or CSV files exist but are empty (only headers)
```

**Causes**:
- Folder `/SFS Digitization` doesn't exist
- No permissions to access folder
- Query returns no results
- Output path is wrong

**Solutions**:

1. **Check output directory**:
   ```bash
   dir "D:\NB Digidak Migration\SFS\data\"
   ```
   Should show: SFS_Folders_Export.csv, SFS_Documents_Export.csv

2. **Check CSV content**:
   ```bash
   type "D:\NB Digidak Migration\SFS\data\SFS_Folders_Export.csv"
   ```
   Should show at least headers + data rows

3. **Verify source folder exists**:
   - In Documentum explorer or EDMS
   - Navigate to: `/SFS Digitization`
   - Should contain folders and documents
   - If doesn't exist, create or correct path

4. **Check permissions**:
   - dm_bof_registry user must have access to `/SFS Digitization`
   - Contact Documentum admin to verify

5. **Check DQL query**:
   - Look in logs: `logs/sfs_export.log`
   - Find: "Executing Query: ..."
   - Verify FOLDER and attribute names are correct

6. **Test with simpler path**:
   - Temporarily change query to: `FROM edmapp_sfs_folder` (no WHERE clause)
   - See if any folders exist
   - Then add FOLDER filter back

---

### Issue 7: Out of Memory during export

**Error**:
```
java.lang.OutOfMemoryError: Java heap space
```

**Causes**:
- Too many threads
- Very large result set
- Insufficient JVM heap

**Solutions**:

1. **Reduce thread count**:
   - Edit: `src/main/resources/application.properties`
   - Change: `export.thread.count=10` to `export.thread.count=5`
   - Recompile and run

2. **Increase JVM heap**:
   - Edit: `run-export.bat`
   - Add after `java` command:
     ```batch
     "%JAVA_HOME%\bin\java" -Xmx2048m -cp "%CLASSPATH%" ...
     ```
   - `-Xmx2048m` = 2GB maximum heap (adjust as needed)

3. **Export in batches**:
   - Add WHERE clause to limit results
   - Example: `AND DATETOSTRING(r_creation_date,'yyyy')='2024'`
   - Run separate exports for each year/batch
   - Combine CSV files manually

---

### Issue 8: Timeout during export

**Error**:
```
Export operation timeout after 24 hours
```

**Causes**:
- Very large dataset
- Slow network/Documentum server
- Default timeout too short

**Solutions**:

1. **Increase timeout**:
   - Edit: `src/main/resources/application.properties`
   - Change: `export.timeout.hours=24` to `export.timeout.hours=48`
   - Recompile and run

2. **Check if stuck**:
   - Monitor logs: `logs/sfs_export.log`
   - Should see "Processing record N: ..." messages
   - If no new messages for hours, process may be hung

3. **Increase thread count** (if bottleneck is I/O):
   - Edit: `src/main/resources/application.properties`
   - Change: `export.thread.count=10` to `export.thread.count=20`
   - More parallelism may speed up

---

## Logging and Debugging

### Issue 9: No log files created

**Error**:
```
logs/ folder is empty or doesn't exist
```

**Solution**:

1. **Verify logs folder created**:
   ```bash
   dir "D:\NB Digidak Migration\SFS\logs\"
   ```

2. **If missing, create manually**:
   ```bash
   mkdir "D:\NB Digidak Migration\SFS\logs"
   ```

3. **Check permissions**:
   - logs/ folder must be writable
   - Try: `echo test > "D:\NB Digidak Migration\SFS\logs\test.txt"`

4. **Check log4j2 config**:
   - Verify: `src/main/resources/log4j2.xml` exists
   - Verify paths in log4j2.xml point to correct location

---

### Issue 10: Logs show "ERROR" but export continues

**Message**:
```
[ERROR] Error exporting for object XYZ: Some error message
```

**Meaning**:
- This is expected behavior
- Individual row errors don't stop export
- Error is logged, status set to "Failed", export continues

**To handle**:

1. **Check export_status column in CSV**:
   - Failed rows: `export_status=Failed, error_message=...`
   - Success rows: `export_status=Success`

2. **Re-run for failed rows**:
   - Identify failed r_object_ids
   - Create new export with WHERE clause filtering to those IDs
   - Investigate specific issues

3. **Review full error log**:
   - `logs/sfs_export.log` has detailed error messages
   - Check error message for each failed row

---

## Performance Issues

### Issue 11: Export is very slow

**Symptoms**:
```
Processing only a few rows per minute
Export takes many hours
```

**Causes**:
- Network latency
- Documentum server slow
- Not enough threads
- Too many threads (resource contention)

**Solutions**:

1. **Adjust thread count**:
   - Try increasing: `export.thread.count=20` or `30`
   - Or decreasing: `export.thread.count=5` if resource-constrained
   - Find optimal value through testing

2. **Check network**:
   ```bash
   ping -t WSMUMECMCONT1
   ```
   - Look for packet loss
   - High latency (>100ms) suggests network issue

3. **Check Documentum server**:
   - Contact Documentum admin
   - Check if other users experiencing slowness
   - May need to optimize repository or indexes

4. **Monitor resource usage**:
   - Open Task Manager
   - Watch CPU, Memory, Network during export
   - If CPU low but Network high: Network bottleneck
   - If CPU high: Thread count too high, reduce

---

## Solution Checklist

When export fails, check in order:

- [ ] Java installed? (`java -version`)
- [ ] Maven installed? (`mvn -version`)
- [ ] Shared folder exists? (`dir D:\NB Digidak Migration\Shared\`)
- [ ] Can compile? (`mvn clean compile` in SFS directory)
- [ ] Docbrokers reachable? (`ping WSMUMECMCONT1`)
- [ ] Credentials correct? (application.properties)
- [ ] Source folder exists? (/SFS Digitization in EDMS)
- [ ] Output directory writable? (D:\NB Digidak Migration\SFS\data\)
- [ ] Check logs? (logs/sfs_export.log)
- [ ] Digidak export works? (If not, environmental issue)

---

## Getting Help

1. **Check logs first**:
   - Most useful info in: `logs/sfs_export.log`
   - Full stack traces there

2. **Search documentation**:
   - `JAVA_APPROACH_GUIDE.md`: Technical details
   - `00_START_HERE.md`: Quick start

3. **Compare with Digidak**:
   - If Digidak works but SFS doesn't: Issue is likely SFS-specific
   - If both fail: Environmental issue (Java, Maven, network)
   - Check Digidak setup for comparison

4. **Contact support**:
   - Bring logs/sfs_export.log
   - Bring output of: `java -version`, `mvn -version`
   - Describe error message and steps to reproduce
