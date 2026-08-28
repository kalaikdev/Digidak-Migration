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
 * Import Operation for SFS Approved Documents (Step 5).
 * Imports approved documents from SFS_Approved_Documents_Export.csv to /SFS cabinet.
 *
 * Key differences from Step 2:
 * - Imports to /SFS cabinet (NOT /SFS Digitization)
 * - Creates folders from UIN values
 * - Includes approval workflow attributes (approved_by, approved_on, approver_comments, etc.)
 * - Uses SFS_Approved_Documents_Export.csv (single CSV file)
 */
public class SFSApprovedDocumentsImportOperation {

    private static final Logger logger = LogManager.getLogger(SFSApprovedDocumentsImportOperation.class);
    private static final String CABINET_PATH = "/SFS";  // DIFFERENT: /SFS NOT /SFS Digitization
    private static final String FOLDER_TYPE = "cms_sfs_folder";
    private static final String DOCUMENT_TYPE = "cms_sfs_document";

    /**
     * Imports SFS Approved Documents from CSV file.
     * Creates folders based on UIN values and imports documents with approval attributes.
     *
     * @param session Target environment Documentum session
     * @param csvFilePath Path to SFS_Approved_Documents_Export.csv
     * @param documentBasePath Path to sfs_approved_documents folder with UIN subfolders
     */
    public void importApprovedDocumentsFromCSV(IDfSession session, String csvFilePath, String documentBasePath) {
        logger.info("========== IMPORTING SFS APPROVED DOCUMENTS ==========");
        logger.info("Reading CSV file: " + csvFilePath);
        logger.info("Document base path: " + documentBasePath);
        logger.info("Target cabinet: " + CABINET_PATH);

        int totalProcessed = 0;
        int foldersCreated = 0;
        int documentsImported = 0;
        int failureCount = 0;

        Map<String, String> uinToFolderId = new HashMap<>();  // Cache UIN -> Folder ID mappings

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

                totalProcessed++;
                if (totalProcessed % 100 == 0) {
                    logger.info("Progress: Processed " + totalProcessed + " records...");
                }

                try {
                    String[] values = parseCSVLine(line);
                    Map<String, String> rowData = mapHeadersToValues(headers, values);

                    // Extract key attributes
                    String rObjectId = rowData.get("r_object_id");
                    String objectName = rowData.get("object_name");
                    String uin = rowData.get("uin");

                    // Step 1: Ensure UIN folder exists (create if not already created)
                    String folderId = null;
                    if (!uinToFolderId.containsKey(uin)) {
                        folderId = createUINFolder(session, uin, rowData);
                        if (folderId != null) {
                            uinToFolderId.put(uin, folderId);
                            foldersCreated++;
                        } else {
                            logger.error("Failed to create folder for UIN: " + uin);
                            failureCount++;
                            continue;
                        }
                    } else {
                        folderId = uinToFolderId.get(uin);
                    }

                    // Step 2: Import document with approval attributes
                    if (importDocument(session, rowData, documentBasePath, folderId)) {
                        documentsImported++;
                    } else {
                        failureCount++;
                    }

                } catch (Exception e) {
                    failureCount++;
                    logger.error("Error processing CSV row " + totalProcessed + ": " + e.getMessage());
                }
            }

            logger.info("========== APPROVED DOCUMENTS IMPORT SUMMARY ==========");
            logger.info("Total Records Processed: " + totalProcessed);
            logger.info("Total Folders Created: " + foldersCreated);
            logger.info("Total Documents Imported: " + documentsImported);
            logger.info("Total Failures: " + failureCount);

        } catch (IOException e) {
            logger.error("Error reading CSV file: " + e.getMessage());
        }
    }

    /**
     * Creates a folder for the given UIN value under /SFS cabinet.
     */
    private String createUINFolder(IDfSession session, String uin, Map<String, String> rowData) {
        try {
            String folderName = uin != null && !uin.isEmpty() ? uin : "NO_UIN";
            String department = rowData.get("department");
            String fromDigitization = rowData.get("from_digitization");
            String hoRo = rowData.get("ho_ro");
            String userName = rowData.get("user_name");
            String roName = rowData.get("ro_name");
            String rObjectId = rowData.get("r_object_id");

            logger.info("Creating folder: " + folderName + " under " + CABINET_PATH);

            // Create folder object
            IDfSysObject folder = (IDfSysObject) session.newObject(FOLDER_TYPE);
            folder.setObjectName(folderName);
            folder.setString("department", department != null ? department : "");
            folder.setString("from_digitization", fromDigitization != null ? fromDigitization : "false");
            folder.setString("office_type", hoRo != null ? hoRo : "");
            folder.setString("uin", uin != null ? uin : "");
            folder.setString("user_name", userName != null ? userName : "");
            folder.setString("location", roName != null ? roName : "");
            folder.setBoolean("is_migrated", true);
            folder.setString("migrated_id", rObjectId != null ? rObjectId : "");

            // Link to parent cabinet (/SFS)
            IDfSysObject cabinet = (IDfSysObject) session.getObjectByPath(CABINET_PATH);
            folder.link(cabinet.getObjectId().toString());

            // Save the folder
            folder.save();

            logger.info("Folder created successfully: " + folderName + " with ID: " + folder.getObjectId());
            return folder.getObjectId().toString();

        } catch (DfException e) {
            logger.error("Error creating folder for UIN " + uin + ": " + e.getMessage());
            return null;
        }
    }

    /**
     * Imports a document with approval workflow attributes.
     */
    private boolean importDocument(IDfSession session, Map<String, String> rowData, String documentBasePath, String parentFolderId) {
        try {
            String objectName = rowData.get("object_name");
            String uin = rowData.get("uin");
            String hoRo = rowData.get("ho_ro");
            String userName = rowData.get("user_name");
            String roName = rowData.get("ro_name");
            String fromDigitization = rowData.get("from_digitization");
            String totalPages = rowData.get("total_pages");
            String department = rowData.get("department");
            String rObjectId = rowData.get("r_object_id");
            String iFolderId = rowData.get("i_folder_id");  // Extract i_folder_id from CSV

            // Approval workflow attributes
            String approverComments = rowData.get("approver_comments");
            String documentCategory = rowData.get("document_category");
            String documentType = rowData.get("document_type");
            String isApproved = rowData.get("is_approved");
            String pageEnd = rowData.get("page_end");
            String pageStart = rowData.get("page_start");
            String requestedBy = rowData.get("requested_by");
            String requestorComments = rowData.get("requestor_comments");
            String serialNumber = rowData.get("document_serial_number");
            String subject = rowData.get("subject");
            String approvedBy = rowData.get("approved_by");
            String approvedOn = rowData.get("approved_on");

            logger.info("Creating document: " + objectName + " (UIN: " + uin + ")");

            // Create document object
            IDfSysObject document = (IDfSysObject) session.newObject(DOCUMENT_TYPE);
            document.setObjectName(objectName);

            // Set core metadata attributes
            document.setString("office_type", hoRo != null ? hoRo : "");
            document.setString("uin", uin != null ? uin : "");
            document.setString("user_name", userName != null ? userName : "");
            document.setString("location", roName != null ? roName : "");
            document.setString("from_digitization", fromDigitization != null ? fromDigitization : "false");
            document.setString("total_pages", totalPages != null ? totalPages : "0");
            document.setString("department", department != null ? department : "");
            document.setBoolean("is_migrated", true);
            document.setString("migrated_id", iFolderId != null ? iFolderId : "");  // Set migrated_id to i_folder_id from CSV
            document.setString("document_status", "Approved");  // Set document_status for cms_sfs_document

            // Set approval workflow attributes (with graceful handling of missing attributes)
            setAttributeIfSupported(document, "approver_comments", approverComments != null ? approverComments : "");
            setAttributeIfSupported(document, "document_category", documentCategory != null ? documentCategory : "");
            setAttributeIfSupported(document, "document_type", documentType != null ? documentType : "");
            setAttributeIfSupported(document, "is_approved", isApproved != null ? isApproved : "false");
            setAttributeIfSupported(document, "page_end", pageEnd != null ? pageEnd : "");
            setAttributeIfSupported(document, "page_start", pageStart != null ? pageStart : "");
            setAttributeIfSupported(document, "requested_by", requestedBy != null ? requestedBy : "");
            setAttributeIfSupported(document, "requestor_comments", requestorComments != null ? requestorComments : "");
            setAttributeIfSupported(document, "serial_number", serialNumber != null ? serialNumber : "");
            setAttributeIfSupported(document, "subject", subject != null ? subject : "");
            setAttributeIfSupported(document, "approved_by", approvedBy != null ? approvedBy : "");
            setAttributeIfSupported(document, "approved_on", approvedOn != null ? approvedOn : "");

            // Try to attach document content
            String uinFolderName = uin != null && !uin.isEmpty() ? uin : "NO_UIN";
            String documentContentPath = documentBasePath + File.separator + uinFolderName;

            // Sanitize filename the same way it was done during export (replace special chars with _)
            String sanitizedName = objectName.replaceAll("[\\\\/:*?\"<>|]", "_");
            String fileName = sanitizedName.endsWith(".pdf") ? sanitizedName : sanitizedName + ".pdf";
            File contentFile = new File(documentContentPath, fileName);

            if (contentFile.exists()) {
                logger.info("Found content file for " + objectName + ": " + contentFile.getAbsolutePath() + " (Size: " + contentFile.length() + " bytes)");
                try {
                    // Set content type BEFORE setting file (critical for cms_sfs_document)
                    document.setString("a_content_type", "pdf");
                    logger.info("Content type set to pdf for document: " + objectName);

                    // Set the file content
                    document.setFile(contentFile.getAbsolutePath());
                    logger.info("File content uploaded for document: " + objectName);
                } catch (DfException e) {
                    logger.error("Could not set file content: " + e.getMessage());
                    logger.info("Document created without content - metadata preserved.");
                }
            } else {
                logger.warn("Document content file not found: " + contentFile.getAbsolutePath());
            }

            // Save the document
            document.save();
            logger.info("Document created successfully: " + objectName + " with ID: " + document.getObjectId());

            // Link document to parent UIN folder
            try {
                IDfSysObject parentFolder = (IDfSysObject) session.getObject(new DfId(parentFolderId));
                document.link(parentFolder.getObjectId().toString());
                document.save();
                logger.info("Document linked to folder: " + uinFolderName);
            } catch (DfException e) {
                logger.warn("Could not link document to folder: " + e.getMessage());
            }

            return true;

        } catch (DfException e) {
            logger.error("Error creating document: " + e.getMessage());
            return false;
        }
    }

    /**
     * Sets an attribute on a document, gracefully handling missing attributes.
     * Some attributes may not exist on the target repository's cms_sfs_document type.
     */
    private void setAttributeIfSupported(IDfSysObject document, String attributeName, String value) {
        try {
            document.setString(attributeName, value != null ? value : "");
        } catch (DfException e) {
            if (e.getMessage().contains("BADATTRNAME") || e.getMessage().contains("Bad attribute")) {
                logger.warn("Attribute '" + attributeName + "' not supported on cms_sfs_document in this repository - skipping");
            } else {
                logger.error("Error setting attribute '" + attributeName + "': " + e.getMessage());
            }
        }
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
     * Main entry point for SFS Approved Documents Import Operation (Step 5).
     */
    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();

        // Ensure logs directory exists
        File logsDir = new File("logs");
        if (!logsDir.exists()) {
            logsDir.mkdirs();
        }

        Properties prop = new Properties();
        try (InputStream input = SFSApprovedDocumentsImportOperation.class.getClassLoader().getResourceAsStream("application.properties")) {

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
            logger.info("Starting SFS Approved Documents Import Operation (Step 5)");
            logger.info("Repository: " + repoName);
            logger.info("User: " + userName);
            logger.info("Import Path: " + importPath);
            logger.info("Target Cabinet: " + CABINET_PATH);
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
            SFSApprovedDocumentsImportOperation importer = new SFSApprovedDocumentsImportOperation();

            // Import Approved Documents (Step 5)
            logger.info("\n========== STEP 5: IMPORTING APPROVED DOCUMENTS ==========");
            String csvFile = new File(importPath, "sfsApproved_documents/SFS_Approved_Documents_Export.csv").getAbsolutePath();
            String documentPath = new File(importPath, "sfsApproved_documents/sfs_approved_documents").getAbsolutePath();

            importer.importApprovedDocumentsFromCSV(session, csvFile, documentPath);

            // Release Session
            DocumentumSessionManager.releaseSession(session);

            long endTime = System.currentTimeMillis();
            long totalTime = endTime - startTime;

            long minutes = (totalTime / 1000) / 60;
            long seconds = (totalTime / 1000) % 60;

            logger.info(
                    "====================================================================================================");
            logger.info("SFS Approved Documents Import Completed Successfully");
            logger.info("Total Execution Time: " + minutes + " min " + seconds + " sec (" + totalTime + " ms)");
            logger.info(
                    "====================================================================================================");

        } catch (Exception e) {
            logger.error("SFS Approved Documents Import operation failed", e);
            e.printStackTrace();
        }
    }
}
