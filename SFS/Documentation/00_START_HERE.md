# SFS Migration - Java/DFC Approach

## Quick Start Guide

This is the **SFS (SFS Digitization) Migration** setup using **Java/DFC Application** approach (same as Digidak migration).

### Prerequisites

Before running the export, ensure you have:

1. **Java Development Kit (JDK) 11 or higher**
   - ✅ Check: `java -version`
   - Download: https://www.oracle.com/java/technologies/javase-jdk11-downloads.html

2. **Maven 3.6 or higher**
   - ✅ Check: `mvn -version`
   - Download: https://maven.apache.org/download.cgi

3. **Shared Libraries Folder**
   - Required: `D:\NB Digidak Migration\Shared\` folder with DFC and other JARs
   - Must contain: `dfc.jar`, `commons-lang-2.6.jar`, `log4j-*.jar`

4. **Documentum Connection**
   - Repository: EDMS
   - User: dm_bof_registry
   - Docbrokers: WSMUMECMCONT1:1489, WSMUMECMCONT2:1489

---

## Step 1: Build and Run Export

### Run Export (Compile + Execute)

```bash
cd D:\NB Digidak Migration\SFS\Export
compile-and-run-digitization-files.bat
```

This will:
1. Clean previous builds
2. Compile the Java source code with Maven
3. Execute the SFSExportOperation
4. Export folders and documents to CSV files
5. Download document content files

---

## What Gets Exported

### Folder Export
- **File**: `SFS_Folders_Export.csv`
- **Location**: `D:\NB Digidak Migration\SFS\data\`
- **Data**: All folders under `/SFS Digitization` path
- **Attributes**: r_object_id, object_name, r_object_type, owner_name, user_name, uin, ho_ro, department, ro_name, from_digitization

### Document Export
- **File**: `SFS_Documents_Export.csv`
- **Location**: `D:\NB Digidak Migration\SFS\data\`
- **Data**: All documents under `/SFS Digitization` path
- **Attributes**: r_object_id, object_name, r_object_type, owner_name, user_name, uin, ho_ro, department, ro_name, from_digitization, total_pages

---

## Project Structure

```
D:\NB Digidak Migration\SFS\
├── pom.xml                          # Maven build configuration
├── src/
│   └── main/
│       ├── java/com/nabard/sfs/migration/
│       │   ├── SFSExportOperation.java       # Main export logic
│       │   └── DocumentumSessionManager.java # Session management
│       └── resources/
│           ├── application.properties        # Configuration
│           └── log4j2.xml                   # Logging setup
├── Export/
│   ├── compile-and-run-export.bat   # Compile and execute
│   └── run-export.bat               # Execute only (requires pre-compilation)
├── Config/
│   └── config_prod.json             # Production environment config
├── Documentation/
│   ├── 00_START_HERE.md            # This file
│   ├── JAVA_APPROACH_GUIDE.md      # Detailed Java/DFC guide
│   └── TROUBLESHOOTING.md          # Common issues and fixes
└── data/                           # Export output directory (created during export)
```

---

## Configuration Files

### `Config/config_prod.json`
- Production environment configuration
- Documentum connection details
- Export paths and settings
- Logging configuration

### `src/main/resources/application.properties`
- DCTM repository name: EDMS
- DCTM username: dm_bof_registry
- DCTM password: dm_bof_registry
- Export path: data
- Thread count: 10
- Timeout: 24 hours

---

## Logging

Export logs are created in `logs/` folder:
- **sfs_export.log**: Detailed export operation log
- **sfs-migration.log**: General application log

View logs:
```bash
type logs\sfs_export.log
type logs\sfs-migration.log
```

---

## Common Commands

### Check Prerequisites
```bash
java -version
mvn -version
```

### Clean Build (remove old compiled files)
```bash
cd D:\NB Digidak Migration\SFS
mvn clean
```

### Compile Only (without running export)
```bash
cd D:\NB Digidak Migration\SFS
mvn compile
```

### Compile with Full Build
```bash
cd D:\NB Digidak Migration\SFS
mvn clean compile
```

---

## Troubleshooting

### Error: "Maven is not found"
- Install Maven from https://maven.apache.org/download.cgi
- Add Maven bin folder to system PATH
- Restart Command Prompt

### Error: "Java not found"
- Install JDK 11 or higher (not JRE)
- Add Java bin folder to system PATH
- Restart Command Prompt

### Error: "dfc.jar not found"
- Check `D:\NB Digidak Migration\Shared\` folder exists
- Ensure `dfc.jar` is in the Shared folder
- Update pom.xml if Shared folder location is different

### Error: "Cannot connect to EDMS repository"
- Verify docbrokers are accessible: WSMUMECMCONT1:1489, WSMUMECMCONT2:1489
- Check dm_bof_registry credentials
- Ensure Documentum Client Tools are installed

### No files exported
- Check `D:\NB Digidak Migration\SFS\data\` folder
- Review export logs in `logs/` folder
- Verify folder path `/SFS Digitization` exists in EDMS
- Check credentials have permission to access /SFS Digitization

---

## Next Steps

After successful Step 1 (Export):
1. Verify CSV files are created: `SFS_Folders_Export.csv`, `SFS_Documents_Export.csv`
2. Review exported data in CSV files
3. Proceed with Step 2: Import to new environments (UAT, Azure)

For details on Steps 2-4, see the user's requirements after Step 1 is confirmed successful.

---

## Support

For issues or questions:
1. Check `TROUBLESHOOTING.md`
2. Review logs in `logs/` folder
3. Check `JAVA_APPROACH_GUIDE.md` for detailed technical information
