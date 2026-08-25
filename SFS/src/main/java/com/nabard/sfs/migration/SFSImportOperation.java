package com.nabard.sfs.migration;

import com.documentum.fc.client.IDfSession;
import com.documentum.fc.client.IDfSysObject;
import com.documentum.fc.common.DfException;
import com.documentum.fc.common.DfId;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Import Operation for SFS.
 * Imports folders and documents from exported CSV files to target environment.
 */
public class SFSImportOperation {

    private static final Logger logger = LogManager.getLogger(SFSImportOperation.class);
    private static final String CABINET_PATH = "/SFS Digitization";
    private static final String FOLDER_TYPE = "cms_sfs_folder";
    private static final String DOCUMENT_TYPE = "cms_sfs_document";

    /**
     * Imports SFS Folders from CSV file.
     *
     * @param session Target environment Documentum session
     * @param csvFilePath Path to SFS_Folders_Export.csv
     */
    public void importFoldersFromCSV(IDfSession session, String csvFilePath) {
        logger.info("========== IMPORTING SFS FOLDERS ==========");
        logger.info("Reading CSV file: " + csvFilePath);

        int importedCount = 0;
        int failedCount = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader(csvFilePath))) {
            String line;
            boolean isHeader = true;
            String[] headers = null;

            while ((line = reader.readLine()) != null) {
                if (isHeader) {
                    headers = parseCSVLine(line);
                    isHeader = false;
                    logger.info("CSV Headers: " + String.join(", ", headers));
                    continue;
                }

                try {
                    String[] values = parseCSVLine(line);
                    Map<String, String> rowData = mapHeadersToValues(headers, values);

                    if (createFolder(session, rowData)) {
                        importedCount++;
                        logger.info("Folder imported successfully: " + rowData.get("object_name"));
                    } else {
                        failedCount++;
                        logger.error("Failed to import folder: " + rowData.get("object_name"));
                    }
                } catch (Exception e) {
                    failedCount++;
                    logger.error("Error processing CSV row: " + e.getMessage());
                }
            }

            logger.info("========== FOLDER IMPORT SUMMARY ==========");
            logger.info("Total Imported: " + importedCount);
            logger.info("Total Failed: " + failedCount);

        } catch (IOException e) {
            logger.error("Error reading CSV file: " + e.getMessage());
        }
    }

    /**
     * Imports SFS Documents from CSV file.
     *
     * @param session Target environment Documentum session
     * @param csvFilePath Path to SFS_Documents_Export.csv
     * @param documentContentPath Path to sfs_documents folder
     */
    public void importDocumentsFromCSV(IDfSession session, String csvFilePath, String documentContentPath) {
        logger.info("========== IMPORTING SFS DOCUMENTS ==========");
        logger.info("Reading CSV file: " + csvFilePath);
        logger.info("Document content path: " + documentContentPath);

        int importedCount = 0;
        int failedCount = 0;

        try (BufferedReader reader = new BufferedReader(new FileReader(csvFilePath))) {
            String line;
            boolean isHeader = true;
            String[] headers = null;

            while ((line = reader.readLine()) != null) {
                if (isHeader) {
                    headers = parseCSVLine(line);
                    isHeader = false;
                    logger.info("CSV Headers: " + String.join(", ", headers));
                    continue;
                }

                try {
                    String[] values = parseCSVLine(line);
                    Map<String, String> rowData = mapHeadersToValues(headers, values);

                    if (createDocument(session, rowData, documentContentPath)) {
                        importedCount++;
                        logger.info("Document imported successfully: " + rowData.get("object_name"));
                    } else {
                        failedCount++;
                        logger.error("Failed to import document: " + rowData.get("object_name"));
                    }
                } catch (Exception e) {
                    failedCount++;
                    logger.error("Error processing CSV row: " + e.getMessage());
                }
            }

            logger.info("========== DOCUMENT IMPORT SUMMARY ==========");
            logger.info("Total Imported: " + importedCount);
            logger.info("Total Failed: " + failedCount);

        } catch (IOException e) {
            logger.error("Error reading CSV file: " + e.getMessage());
        }
    }

    /**
     * Creates a folder in Documentum based on CSV data.
     */
    private boolean createFolder(IDfSession session, Map<String, String> rowData) {
        try {
            String objectName = rowData.get("object_name");
            String department = rowData.get("department");
            String fromDigitization = rowData.get("from_digitization");
            String hoRo = rowData.get("ho_ro");
            String uin = rowData.get("uin");
            String userName = rowData.get("user_name");
            String roName = rowData.get("ro_name");
            String rObjectId = rowData.get("r_object_id");

            logger.info("Creating folder: " + objectName + " with type: " + FOLDER_TYPE);

            // Create folder object
            IDfSysObject folder = (IDfSysObject) session.newObject(FOLDER_TYPE);
            folder.setObjectName(objectName);
            folder.setString("department", department != null ? department : "");
            folder.setString("from_digitization", fromDigitization != null ? fromDigitization : "");
            folder.setString("office_type", hoRo != null ? hoRo : "");
            folder.setString("uin", uin != null ? uin : "");
            folder.setString("user_name", userName != null ? userName : "");
            folder.setString("location", roName != null ? roName : "");
            folder.setBoolean("is_migrated", true);
            folder.setString("migrated_id", rObjectId != null ? rObjectId : "");

            // Link to parent cabinet
            IDfSysObject cabinet = (IDfSysObject) session.getObjectByPath(CABINET_PATH);
            folder.link(cabinet.getObjectId().toString());

            // Save the folder
            folder.save();

            logger.info("Folder created successfully: " + objectName + " with ID: " + folder.getObjectId());
            return true;

        } catch (DfException e) {
            logger.error("Error creating folder: " + e.getMessage());
            return false;
        }
    }

    /**
     * Creates a document in Documentum based on CSV data and uploads content.
     */
    private boolean createDocument(IDfSession session, Map<String, String> rowData, String documentContentPath) {
        try {
            String objectName = rowData.get("object_name");
            String folderName = extractFolderName(objectName);
            String hoRo = rowData.get("ho_ro");
            String uin = rowData.get("uin");
            String userName = rowData.get("user_name");
            String roName = rowData.get("ro_name");
            String fromDigitization = rowData.get("from_digitization");
            String totalPages = rowData.get("total_pages");
            String department = rowData.get("department");
            String rObjectId = rowData.get("r_object_id");

            logger.info("Creating document: " + objectName);

            // Create document object
            IDfSysObject document = (IDfSysObject) session.newObject(DOCUMENT_TYPE);
            document.setObjectName(objectName);

            // Set metadata attributes
            document.setString("office_type", hoRo != null ? hoRo : "");
            document.setString("uin", uin != null ? uin : "");
            document.setString("user_name", userName != null ? userName : "");
            document.setString("location", roName != null ? roName : "");
            document.setString("from_digitization", fromDigitization != null ? fromDigitization : "");
            document.setString("total_pages", totalPages != null ? totalPages : "0");
            document.setString("department", department != null ? department : "");
            document.setBoolean("is_migrated", true);
            document.setString("migrated_id", rObjectId != null ? rObjectId : "");

            // Prepare and set content file
            String fileName = objectName.endsWith(".pdf") ? objectName : objectName + ".pdf";
            File contentFile = new File(documentContentPath, fileName);

            if (contentFile.exists()) {
                logger.info("Found content file for " + objectName + ": " + contentFile.getAbsolutePath() + " (Size: " + contentFile.length() + " bytes)");
                try {
                    // Set content type BEFORE setting file
                    document.setString("a_content_type", "pdf");
                    logger.info("Content type set to pdf for document: " + objectName);

                    // Set the file content with content type already defined
                    document.setFile(contentFile.getAbsolutePath());
                    logger.info("File content uploaded for document: " + objectName);
                } catch (DfException e) {
                    logger.error("Could not set file content: " + e.getMessage());
                    logger.info("Document structure created successfully even though content upload failed.");
                    // Document created without content - metadata still preserved
                }
            } else {
                logger.warn("Document content file not found: " + contentFile.getAbsolutePath());
            }

            // Save the document (with or without content)
            document.save();
            logger.info("Document created successfully: " + objectName + " with ID: " + document.getObjectId());

            // Link document to parent folder
            String folderPath = CABINET_PATH + "/" + folderName;
            try {
                IDfSysObject parentFolder = (IDfSysObject) session.getObjectByPath(folderPath);
                document.link(parentFolder.getObjectId().toString());
                logger.info("Document linked to folder: " + folderPath);
            } catch (DfException e) {
                logger.warn("Could not link document to folder: " + folderPath + ". Error: " + e.getMessage());
            }

            // Save again after linking
            document.save();

            logger.info("Document created successfully: " + objectName + " with ID: " + document.getObjectId());
            return true;

        } catch (DfException e) {
            logger.error("Error creating document: " + e.getMessage());
            return false;
        }
    }

    /**
     * Extracts folder name from document name.
     * If document name is "3075.pdf", returns "3075"
     */
    private String extractFolderName(String documentName) {
        if (documentName == null || documentName.isEmpty()) {
            return documentName;
        }
        int dotIndex = documentName.lastIndexOf('.');
        if (dotIndex > 0) {
            return documentName.substring(0, dotIndex);
        }
        return documentName;
    }

    /**
     * Parses a CSV line, handling quoted values.
     */
    private String[] parseCSVLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);

            if (c == '"') {
                inQuotes = !inQuotes;
            } else if (c == ',' && !inQuotes) {
                values.add(current.toString().trim());
                current = new StringBuilder();
            } else {
                current.append(c);
            }
        }

        values.add(current.toString().trim());
        return values.toArray(new String[0]);
    }

    /**
     * Maps CSV headers to values.
     */
    private Map<String, String> mapHeadersToValues(String[] headers, String[] values) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < headers.length && i < values.length; i++) {
            map.put(headers[i], values[i]);
        }
        return map;
    }

    /**
     * Main entry point for SFS Import Operation.
     */
    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();

        // Ensure logs directory exists
        File logsDir = new File("logs");
        if (!logsDir.exists()) {
            logsDir.mkdirs();
        }

        Properties prop = new Properties();
        try (InputStream input = SFSImportOperation.class.getClassLoader().getResourceAsStream("application.properties")) {

            if (input == null) {
                logger.error("Sorry, unable to find application.properties");
                return;
            }
            prop.load(input);

            String repoName = prop.getProperty("dctm.repository");
            String userName = prop.getProperty("dctm.username");
            String password = prop.getProperty("dctm.password");
            String importPath = prop.getProperty("path.import");

            logger.info(
                    "====================================================================================================");
            logger.info("Starting SFS Import Operation (Step 2)");
            logger.info("Repository: " + repoName);
            logger.info("User: " + userName);
            logger.info("Import Path: " + importPath);
            logger.info(
                    "====================================================================================================");

            if (importPath == null || importPath.trim().isEmpty()) {
                importPath = "data";
            }

            // Initialize Session Manager
            DocumentumSessionManager.initSessionManager(repoName, userName, password);

            // Get Session
            IDfSession session = DocumentumSessionManager.getSession(repoName);
            logger.info("Session created. Connected to Docbase: " + session.getDocbaseName());

            // Run Import
            SFSImportOperation importer = new SFSImportOperation();

            // Step 2.1: Import Folders
            logger.info("\n========== STEP 2.1: IMPORTING FOLDERS ==========");
            String foldersCSV = new File(importPath, "SFS_Folders_Export.csv").getAbsolutePath();
            importer.importFoldersFromCSV(session, foldersCSV);

            // Step 2.2: Import Documents
            logger.info("\n========== STEP 2.2: IMPORTING DOCUMENTS ==========");
            String documentsCSV = new File(importPath, "SFS_Documents_Export.csv").getAbsolutePath();
            String documentContentPath = new File(importPath, "cms_sfs_document").getAbsolutePath();
            importer.importDocumentsFromCSV(session, documentsCSV, documentContentPath);

            // Release Session
            DocumentumSessionManager.releaseSession(session);

            long endTime = System.currentTimeMillis();
            long totalTime = endTime - startTime;

            long minutes = (totalTime / 1000) / 60;
            long seconds = (totalTime / 1000) % 60;

            logger.info(
                    "====================================================================================================");
            logger.info("SFS Import Completed Successfully");
            logger.info("Total Execution Time: " + minutes + " min " + seconds + " sec (" + totalTime + " ms)");
            logger.info(
                    "====================================================================================================");

        } catch (Exception e) {
            logger.error("SFS Import operation failed", e);
            e.printStackTrace();
        }
    }
}
