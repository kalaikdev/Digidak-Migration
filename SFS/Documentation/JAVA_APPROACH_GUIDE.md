# SFS Migration - Java/DFC Approach - Technical Guide

## Overview

The SFS Migration uses a **Java/DFC Application** approach, identical to the existing Digidak migration. This guide explains:
- Why we chose Java/DFC
- How it works
- Architecture and components
- Key classes and methods

---

## Why Java/DFC Approach?

### vs. DQL Command Line
| Aspect | Java/DFC | DQL CLI |
|--------|----------|---------|
| **Installation** | Requires Java + Maven + DFC | Requires DQL tool in PATH |
| **Availability** | DFC widely available | DQL tool may not be installed |
| **Control** | Full programmatic control | Limited to DQL queries |
| **Error Handling** | Comprehensive error handling | Basic error handling |
| **Threading** | Multi-threaded for performance | Single-threaded typically |
| **Consistency** | Same approach as Digidak | Different approach |

**Decision**: Java/DFC matches your existing Digidak infrastructure and is more robust.

---

## Architecture

### Component Diagram

```
┌─────────────────────────────────────────────────┐
│   SFSExportOperation (Main Class)               │
│   - extractSFSFoldersCSV()                      │
│   - extractSFSDocumentsCSV()                    │
│   - exportToCSV() [internal]                    │
│   - writeLine() [CSV utility]                   │
└──────────────────────┬──────────────────────────┘
                       │
                       │ uses
                       ▼
┌─────────────────────────────────────────────────┐
│   DocumentumSessionManager                      │
│   - initSessionManager()                        │
│   - getSession()                                │
│   - releaseSession()                            │
└──────────────────────┬──────────────────────────┘
                       │
                       │ via DFC API
                       ▼
┌─────────────────────────────────────────────────┐
│   Documentum Repository (EDMS)                  │
│   - edmapp_sfs_folder objects                   │
│   - edmapp_sfs_document objects                 │
└─────────────────────────────────────────────────┘
```

---

## Key Components

### 1. SFSExportOperation

**Purpose**: Main class that handles SFS export operations

**Key Methods**:

#### `extractSFSFoldersCSV()`
Exports all folders under `/SFS Digitization` path

```java
public void extractSFSFoldersCSV(IDfSession session, String outputFilePath, 
        String repoName, int threadCount, int timeoutHours)
```

**Exports**:
- Queries edmapp_sfs_folder objects
- Exports attributes: r_object_id, object_name, r_object_type, owner_name, user_name, uin, ho_ro, department, ro_name, from_digitization
- Outputs to: SFS_Folders_Export.csv

#### `extractSFSDocumentsCSV()`
Exports all documents under `/SFS Digitization` path

```java
public void extractSFSDocumentsCSV(IDfSession session, String outputFilePath, 
        String repoName, int threadCount, int timeoutHours)
```

**Exports**:
- Queries edmapp_sfs_document objects
- Exports attributes: r_object_id, object_name, r_object_type, owner_name, user_name, uin, ho_ro, department, ro_name, from_digitization, total_pages
- Outputs to: SFS_Documents_Export.csv

#### `exportToCSV()` [Internal]
Internal method that handles the actual DQL query execution and CSV writing

```java
private void exportToCSV(IDfSession session, String outputBasePath, String dql, 
        String repoName, int threadCount, int timeoutHours, String csvFileName)
```

**Process**:
1. Execute DQL query against EDMS repository
2. For each result row, create a worker thread from thread pool
3. Write CSV row with export status and error message
4. Wait for all threads to complete

**Thread Safety**:
```java
synchronized (writer) {
    writeLine(writer, row.toArray(new String[0]));
}
```
- Multiple threads safely write to single CSV file
- Each thread owns its row data
- Writer synchronization prevents concurrent writes

#### `writeLine()` [Utility]
Handles CSV escaping and formatting

```java
private void writeLine(BufferedWriter writer, String[] values) throws IOException
```

**CSV Escaping Rules**:
- Values with commas, quotes, or newlines are quoted
- Double quotes within values are escaped as ""
- Example: `"value, with comma"` → `"value, with comma"`
- Example: `value"with"quotes` → `"value""with""quotes"`

### 2. DocumentumSessionManager

**Purpose**: Manages Documentum session lifecycle

**Key Methods**:

#### `initSessionManager()`
Initialize connection to EDMS repository once

```java
public static void initSessionManager(String repoName, String userName, String password)
```

**Process**:
1. Get DfClient (Documentum client singleton)
2. Create new IDfSessionManager
3. Set login credentials
4. Establish identity with repository

**Called**: Once at application startup from `main()`

#### `getSession()`
Get a session from the pool

```java
public static IDfSession getSession(String repoName)
```

**Returns**: IDfSession connected to specified repository
**Pooling**: Sessions are managed from a pool, not created fresh each time

#### `releaseSession()`
Release session back to pool for reuse

```java
public static void releaseSession(IDfSession session)
```

**Important**: Always call this when done with a session to avoid connection leaks

---

## DQL Queries

### Folder Query
```sql
SELECT r_object_id, object_name, r_object_type, owner_name, user_name, 
       uin, ho_ro, department, ro_name, from_digitization
FROM edmapp_sfs_folder 
WHERE FOLDER('/SFS Digitization', DESCEND)
```

**Attributes**:
- `r_object_id`: Unique object ID
- `object_name`: Folder name
- `r_object_type`: Object type (should be edmapp_sfs_folder)
- `owner_name`: Owner of the folder
- `user_name`: Current user
- `uin`: User ID number
- `ho_ro`: Headquarters/Regional Office
- `department`: Department
- `ro_name`: Regional Office name
- `from_digitization`: Source digitization indicator

### Document Query
```sql
SELECT r_object_id, object_name, r_object_type, owner_name, user_name, 
       uin, ho_ro, department, ro_name, from_digitization, total_pages
FROM edmapp_sfs_document 
WHERE FOLDER('/SFS Digitization', DESCEND)
```

**Additional Attributes**:
- `total_pages`: Number of pages in document

---

## Configuration

### application.properties

Located: `src/main/resources/application.properties`

```properties
# Repository Configuration
dctm.repository=EDMS
dctm.username=dm_bof_registry
dctm.password=dm_bof_registry

# Export Settings
path.export=data
export.thread.count=10
export.timeout.hours=24

# Logging
logging.level=INFO
logging.path=logs
```

**Key Settings**:
- `dctm.repository`: Repository name (EDMS)
- `dctm.username/password`: Credentials
- `path.export`: Output directory (relative to execution directory)
- `export.thread.count`: Number of parallel threads
- `export.timeout.hours`: Max wait time for all threads

### log4j2.xml

Located: `src/main/resources/log4j2.xml`

**Appenders**:
- Console: Real-time console output
- ExportFile: Dedicated sfs_export.log
- RollingFile: Auto-rotating general log

**Loggers**:
- com.nabard.sfs.migration: SFS-specific logs
- Root: General application logs

---

## Execution Flow

### Main Method Flow

```
main()
  ├─ Load application.properties
  ├─ Create logs/ directory
  ├─ Parse configuration
  │  ├─ dctm.repository
  │  ├─ dctm.username
  │  ├─ dctm.password
  │  └─ export settings
  ├─ Initialize DocumentumSessionManager
  ├─ Get session from pool
  ├─ Log connection info
  ├─ Create SFSExportOperation instance
  ├─ Call extractSFSFoldersCSV()
  │  └─ exportToCSV() → Execute DQL → Write CSV
  ├─ Call extractSFSDocumentsCSV()
  │  └─ exportToCSV() → Execute DQL → Write CSV
  ├─ Release session
  ├─ Log execution time
  └─ Exit
```

### Export Method Flow

```
exportToCSV()
  ├─ Create output directory
  ├─ Create/open output CSV file
  ├─ Create DfQuery
  ├─ Set DQL query string
  ├─ Execute query against session
  ├─ Write CSV headers
  ├─ Create thread pool (size = threadCount)
  ├─ For each result row:
  │  ├─ Extract values from collection
  │  ├─ Submit to thread pool
  │  └─ Thread adds status + error + writes CSV
  ├─ Shutdown thread pool
  ├─ Wait for all threads (up to timeoutHours)
  ├─ Log final count
  └─ Close resources
```

---

## Dependencies

### Maven Dependencies (pom.xml)

1. **DFC** (Documentum Foundation Classes)
   - Source: ../Shared/dfc.jar
   - Provides: DfClient, DfQuery, IDfSession, etc.

2. **Commons-Lang**
   - Source: ../Shared/commons-lang-2.6.jar
   - Provides: Utility functions

3. **Log4j2**
   - Sources: ../Shared/log4j-*.jar
   - Provides: Logging framework

4. **Jakarta XML Bind**
   - Maven Central
   - Provides: XML binding for Java 11+

---

## Build Process

### Maven Compilation

```bash
mvn clean compile
```

**Steps**:
1. `clean`: Remove target/ directory (old builds)
2. `compile`: 
   - Read pom.xml
   - Download dependencies (if not cached)
   - Set classpath from dependencies
   - Compile Java files from src/main/java/
   - Place .class files in target/classes/

**Output**:
- Compiled classes: `target/classes/com/nabard/sfs/migration/`
- Resources: `src/main/resources/` copied to target/classes/

### Classpath Construction (run-export.bat)

```
CLASSPATH = src/main/resources + target/classes + ../Shared/*.jar
```

- `src/main/resources`: application.properties, log4j2.xml
- `target/classes`: Compiled SFSExportOperation, DocumentumSessionManager
- `../Shared/*.jar`: dfc.jar, commons-lang, log4j2 JARs

---

## Threading Model

### Thread Pool
- Size: Configurable (default 10)
- Type: Fixed-size ExecutorService
- Purpose: Parallel processing of export rows

### Synchronization
- Writer synchronization: Prevents concurrent CSV writes
- Each thread processes independently until writing

### Timeout
- Default: 24 hours
- If threads don't complete within timeout: Force shutdown
- Important for preventing hanging processes

---

## Error Handling

### Connection Errors
```java
catch (DfException | IOException e) {
    logger.error("Error in exportToCSV", e);
}
```
- Logged with stack trace
- Export continues if possible
- Status set to "Failed" for affected rows

### CSV Writing Errors
```java
catch (IOException e) {
    logger.error("Error writing to CSV: " + e.getMessage());
}
```
- Logged but doesn't stop other threads
- Isolated to specific row

### Thread Pool Errors
```java
finally {
    executor.shutdown();
    if (!executor.awaitTermination(timeoutHours, TimeUnit.HOURS)) {
        executor.shutdownNow();
    }
}
```
- Graceful shutdown: Wait for threads
- Forceful shutdown: If timeout exceeded

---

## Output Files

### SFS_Folders_Export.csv
```
r_object_id,object_name,r_object_type,owner_name,user_name,...,export_status,error_message
09019100800088ff,Folder1,edmapp_sfs_folder,user1,user1,...,Success,
09019100800088ffa,Folder2,edmapp_sfs_folder,user2,user2,...,Success,
```

### SFS_Documents_Export.csv
```
r_object_id,object_name,r_object_type,...,total_pages,export_status,error_message
09019100800088fe,Doc1,edmapp_sfs_document,...,5,Success,
09019100800088ff,Doc2,edmapp_sfs_document,...,10,Success,
```

---

## Performance Characteristics

### Thread Count
- Default: 10 threads
- Higher = More parallel processing but more memory
- Lower = Less parallel but lower resource usage
- Optimal: Number of CPU cores

### Batch Processing
- Current: All rows in memory during export
- For large datasets: Consider implementing pagination

### CSV Escaping
- Character-by-character checking
- Slight performance impact on large strings
- Necessary for data integrity

---

## Comparison with Digidak Approach

| Aspect | SFS | Digidak |
|--------|-----|---------|
| **Export Classes** | 1 (SFSExportOperation) | Multiple (for different record types) |
| **Complexity** | Simple (folders + documents) | Complex (movement register, repeating attrs) |
| **DQL Queries** | 2 (folders + documents) | Multiple queries |
| **Threading** | Simple (same thread logic) | Advanced (per-record processing) |
| **File Structure** | Flat CSV files | Hierarchical (folders per record) |

**Lessons from Digidak**:
- DocumentumSessionManager: Reused with minor changes
- CSV writing approach: Same writeLine() pattern
- Thread pooling: Proven approach for parallel export
- Error handling: Comprehensive try-catch blocks

---

## Future Enhancements

Potential improvements:
1. **Incremental Export**: Only export changed records since last run
2. **Data Validation**: Verify exported data integrity
3. **Performance Metrics**: Track export speed, rows/sec
4. **Compression**: Gzip export files for storage
5. **Database Integration**: Write to database instead of CSV
6. **Retry Logic**: Auto-retry failed rows
7. **Metadata Export**: Export relationships and XCP aspects
