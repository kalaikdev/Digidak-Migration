# SFS Migration - Project Structure

## Directory Tree

```
D:\NB Digidak Migration\SFS\
│
├── pom.xml                                    ← Maven Build Configuration
│
├── src/
│   └── main/
│       ├── java/com/nabard/sfs/migration/
│       │   ├── SFSExportOperation.java       ← Main export class (300+ lines)
│       │   └── DocumentumSessionManager.java ← Session management (100+ lines)
│       │
│       └── resources/
│           ├── application.properties         ← Configuration (repository, credentials)
│           └── log4j2.xml                    ← Logging configuration
│
├── target/                                    ← Compiled output (created during build)
│   └── classes/
│       ├── com/nabard/sfs/migration/         ← Compiled .class files
│       ├── application.properties            ← Copied resources
│       └── log4j2.xml
│
├── Export/
│   ├── compile-and-run-export.bat            ← Full build + execute (recommended)
│   └── run-export.bat                        ← Execute only (requires pre-compilation)
│
├── Config/
│   ├── config_prod.json                      ← Production config (EDMS)
│   ├── config_uat.json                       ← UAT config (for future import)
│   └── config_azure.json                     ← Azure config (for future import)
│
├── Documentation/
│   ├── 00_START_HERE.md                      ← Quick start (this is what you read first)
│   ├── JAVA_APPROACH_GUIDE.md                ← Technical deep dive (architecture, code)
│   ├── TROUBLESHOOTING.md                    ← Common issues and solutions
│   ├── PROJECT_STRUCTURE.md                  ← This file
│   └── README.md                             ← Additional documentation
│
├── data/                                      ← Export output (created during export)
│   ├── SFS_Folders_Export.csv                ← Folder metadata
│   └── SFS_Documents_Export.csv              ← Document metadata
│
└── logs/                                      ← Execution logs (created during export)
    ├── sfs_export.log                        ← Detailed export log
    ├── sfs-migration.log                     ← General application log
    └── sfs-migration.log.*.gz                ← Archived logs
```

---

## File Descriptions

### Root Configuration Files

#### `pom.xml`
- **Purpose**: Maven build configuration
- **Size**: ~110 lines
- **Contains**:
  - Project metadata (name, version, description)
  - Java compiler settings (version 11)
  - Dependencies (DFC, log4j2, commons-lang)
  - Build plugins and resource configuration

**Key Dependency Paths**:
```xml
<systemPath>${project.basedir}/../Shared/dfc.jar</systemPath>
<systemPath>${project.basedir}/../Shared/commons-lang-2.6.jar</systemPath>
<systemPath>${project.basedir}/../Shared/log4j-core-2.13.3.jar</systemPath>
```

---

### Source Code (src/)

#### `src/main/java/com/nabard/sfs/migration/SFSExportOperation.java`
- **Purpose**: Main export logic
- **Size**: ~350 lines
- **Contains**:
  - `extractSFSFoldersCSV()`: Export folder metadata
  - `extractSFSDocumentsCSV()`: Export document metadata
  - `exportToCSV()`: Core export logic with threading
  - `writeLine()`: CSV escaping utility
  - `main()`: Entry point with configuration loading

**Key Methods**:
- Reads from DFC session
- Executes DQL queries
- Multi-threaded row processing
- CSV file generation
- Error handling and logging

#### `src/main/java/com/nabard/sfs/migration/DocumentumSessionManager.java`
- **Purpose**: Documentum session lifecycle management
- **Size**: ~110 lines
- **Contains**:
  - `initSessionManager()`: Initialize connection pool
  - `getSession()`: Get session from pool
  - `releaseSession()`: Release session for reuse
  - `main()`: Test connection method

**Key Responsibilities**:
- Session pooling
- Credential management
- Connection lifecycle

#### `src/main/resources/application.properties`
- **Purpose**: Runtime configuration
- **Size**: ~15 lines
- **Contains**:
  ```properties
  dctm.repository=EDMS
  dctm.username=dm_bof_registry
  dctm.password=dm_bof_registry
  path.export=data
  export.thread.count=10
  export.timeout.hours=24
  logging.level=INFO
  logging.path=logs
  ```

#### `src/main/resources/log4j2.xml`
- **Purpose**: Logging configuration
- **Size**: ~50 lines
- **Contains**:
  - Console appender: Real-time output
  - File appenders: Persistent logs
  - Log patterns: Timestamp, level, class, message
  - Loggers: SFS-specific and root loggers

---

### Batch Files (Export/)

#### `compile-and-run-export.bat`
- **Purpose**: Clean build + execute in one step
- **Flow**:
  1. Check Maven is installed
  2. Run `mvn clean compile`
  3. If successful, call `run-export.bat`
  
**When to use**: 
- First time running
- After modifying Java code
- After making config changes

**Command**: 
```bash
cd D:\NB Digidak Migration\SFS\Export
compile-and-run-export.bat
```

#### `run-export.bat`
- **Purpose**: Execute pre-compiled Java application
- **Requirements**: Must run `mvn clean compile` first
- **Steps**:
  1. Check Java is installed
  2. Set classpath (classes + resources + libraries)
  3. Run Java with main class: `com.nabard.sfs.migration.SFSExportOperation`

**When to use**:
- After already compiled once
- Running export multiple times
- For faster re-execution

**Command**:
```bash
cd D:\NB Digidak Migration\SFS\Export
run-export.bat
```

---

### Configuration Files (Config/)

#### `config_prod.json`
- **Purpose**: Production environment configuration
- **Size**: ~140 lines (JSON)
- **Contains**:
  - Repository: EDMS
  - Docbrokers: WSMUMECMCONT1:1489, WSMUMECMCONT2:1489
  - User: dm_bof_registry
  - Export paths and file names
  - Logging configuration
  - Build configuration
  - Execution instructions

**Used by**: Reference only (no direct code reading this file)
**For**: Understanding setup and configuration options

#### `config_uat.json` and `config_azure.json`
- **Purpose**: For future import operations to UAT and Azure environments
- **Status**: Placeholder for Step 2-4

---

### Documentation Files (Documentation/)

#### `00_START_HERE.md`
- **Read this first**
- Quick start instructions
- Prerequisites checklist
- How to run export
- Project structure overview
- Common commands
- Troubleshooting quick tips

#### `JAVA_APPROACH_GUIDE.md`
- **For understanding the technical details**
- Architecture and design
- Component descriptions
- DQL query documentation
- Execution flow diagrams
- Threading model
- Configuration details
- Performance characteristics

#### `TROUBLESHOOTING.md`
- **When something goes wrong**
- Common errors and solutions
- Prerequisite verification
- Build troubleshooting
- Runtime troubleshooting
- Performance issues
- Solution checklist

#### `PROJECT_STRUCTURE.md`
- **This file**
- Directory organization
- File descriptions
- File purposes and contents
- Expected outputs

---

### Output Files (data/)

#### `SFS_Folders_Export.csv`
- **Purpose**: Exported folder metadata
- **Created**: During export
- **Format**: CSV with headers
- **Columns** (12 total):
  - r_object_id
  - object_name
  - r_object_type
  - owner_name
  - user_name
  - uin
  - ho_ro
  - department
  - ro_name
  - from_digitization
  - export_status
  - error_message

**Example**:
```csv
r_object_id,object_name,r_object_type,owner_name,user_name,...,export_status,error_message
09019100800088ff,SFS_Folder_001,edmapp_sfs_folder,admin,user1,...,Success,
09019100800088ffa,SFS_Folder_002,edmapp_sfs_folder,admin,user2,...,Success,
```

#### `SFS_Documents_Export.csv`
- **Purpose**: Exported document metadata
- **Created**: During export
- **Format**: CSV with headers
- **Columns** (13 total):
  - r_object_id
  - object_name
  - r_object_type
  - owner_name
  - user_name
  - uin
  - ho_ro
  - department
  - ro_name
  - from_digitization
  - total_pages
  - export_status
  - error_message

---

### Log Files (logs/)

#### `sfs_export.log`
- **Purpose**: Detailed export operation log
- **Created**: During first export
- **Content**: All SFS export class logs
- **Includes**:
  - Query execution details
  - Row processing progress
  - Errors per row
  - Final statistics

**Sample**:
```
2024-01-15 10:30:45.123 [main] INFO com.nabard.sfs.migration.SFSExportOperation - ========== Exporting SFS FOLDERS ==========
2024-01-15 10:30:45.456 [main] INFO com.nabard.sfs.migration.SFSExportOperation - Executing Query: SELECT r_object_id, ...
2024-01-15 10:30:46.789 [pool-1-thread-1] INFO com.nabard.sfs.migration.SFSExportOperation - Processing record 1: SFS_Folder_001
2024-01-15 10:30:47.101 [main] INFO com.nabard.sfs.migration.SFSExportOperation - Exported 500 rows to ...
```

#### `sfs-migration.log`
- **Purpose**: General application log
- **Created**: During first export
- **Content**: All application logs (SFS + libraries)
- **Rotation**: Auto-rotates daily, compresses old logs

---

## Build Process

### Step 1: Compilation
```
Input:  src/main/java/*.java + src/main/resources/*
        ↓
Process: Maven compiles with pom.xml
        ↓
Output: target/classes/com/nabard/sfs/migration/*.class
        target/classes/application.properties
        target/classes/log4j2.xml
```

### Step 2: Execution
```
Input:  target/classes/ + ../Shared/*.jar
        ↓
Process: Java runs main() method
        ↓
Output: data/*.csv
        logs/*.log
```

---

## File Dependencies

### Build-Time Dependencies
```
pom.xml
  ├─ Requires: ../Shared/dfc.jar
  ├─ Requires: ../Shared/commons-lang-2.6.jar
  ├─ Requires: ../Shared/log4j-*.jar
  └─ Compiles: src/main/java/*.java
```

### Runtime Dependencies
```
run-export.bat
  ├─ Requires: java (JDK 11+)
  ├─ Requires: target/classes/ (compiled output)
  ├─ Requires: ../Shared/dfc.jar
  ├─ Requires: src/main/resources/ (or from target)
  └─ Creates: data/ and logs/
```

---

## Key Directories

| Directory | Purpose | Created By | Files |
|-----------|---------|-----------|-------|
| `src/` | Source code | You (predefined structure) | .java, .xml, .properties |
| `target/` | Compiled output | Maven `mvn compile` | .class files, resources |
| `Export/` | Batch execution scripts | You (predefined) | .bat files |
| `Config/` | Environment configuration | You (predefined) | .json files |
| `Documentation/` | User guides | You (predefined) | .md files |
| `data/` | Export output | Java app during export | .csv files |
| `logs/` | Execution logs | Java app during export | .log files |

---

## What's Included vs. To-Do

### ✅ Completed (Step 1)
- [x] Java source code for export (folders + documents)
- [x] Maven pom.xml configuration
- [x] Batch files for compilation and execution
- [x] Configuration files for production
- [x] Logging setup with log4j2
- [x] Comprehensive documentation
- [x] Troubleshooting guide

### ⏳ Pending (Steps 2-4)
- [ ] Import operation to UAT environment
- [ ] Import operation to Azure environment
- [ ] Metadata export (separate from document export)
- [ ] Metadata import to new environments

---

## How to Navigate

1. **Getting Started**: Start with `00_START_HERE.md`
2. **Running Export**: Use `compile-and-run-export.bat` in Export folder
3. **Issues?**: Check `TROUBLESHOOTING.md`
4. **Want Details?**: Read `JAVA_APPROACH_GUIDE.md`
5. **Reviewing Structure**: This file (`PROJECT_STRUCTURE.md`)

---

## Size Estimates

| File | Size | Type |
|------|------|------|
| pom.xml | ~4 KB | Config |
| SFSExportOperation.java | ~15 KB | Source |
| DocumentumSessionManager.java | ~4 KB | Source |
| application.properties | ~1 KB | Config |
| log4j2.xml | ~2 KB | Config |
| *.bat (2 files) | ~4 KB | Scripts |
| Documentation (4 files) | ~50 KB | Docs |
| **Total (uncompiled)** | **~80 KB** | **Project** |
| **After compilation** | **+100 KB** | **.class files** |
| **After export** | **+variable** | **.csv files** |

---

## Next Steps

1. **Prerequisites**: Verify Java 11+ and Maven 3.6+ installed
2. **Verify Shared Folder**: Check DFC and other JARs available
3. **Test Compilation**: Run `mvn clean compile` from SFS folder
4. **Run Export**: Execute `compile-and-run-export.bat` from Export folder
5. **Verify Output**: Check `data/` folder for CSV files
6. **Review Logs**: Check `logs/sfs_export.log` for details
7. **Confirm Success**: Look for "Export Completed Successfully" message
8. **Next Steps 2-4**: Await user's import requirements
