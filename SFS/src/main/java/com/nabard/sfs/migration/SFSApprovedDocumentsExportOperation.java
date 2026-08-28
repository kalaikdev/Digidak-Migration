package com.nabard.sfs.migration;

import com.documentum.fc.client.DfQuery;
import com.documentum.fc.client.IDfCollection;
import com.documentum.fc.client.IDfQuery;
import com.documentum.fc.client.IDfSession;
import com.documentum.fc.client.IDfSysObject;
import com.documentum.fc.common.DfException;
import com.documentum.fc.common.DfId;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

/**
 * Exports approved SFS documents from production environment
 * Step 4: Export approved documents with approval workflow attributes
 */
public class SFSApprovedDocumentsExportOperation {
    private static final Logger logger = LogManager.getLogger(SFSApprovedDocumentsExportOperation.class);

    public static void main(String[] args) {
        IDfSession session = null;
        try {
            long startTime = System.currentTimeMillis();
            logger.info("========== SFS APPROVED DOCUMENTS EXPORT ==========");

            // Load properties to get repository name and settings
            Properties props = new Properties();
            InputStream input = Thread.currentThread().getContextClassLoader().getResourceAsStream("application.properties");
            if (input == null) {
                logger.error("Unable to find application.properties");
                System.exit(1);
            }
            props.load(input);

            String repoName = props.getProperty("dctm.repository");
            String userName = props.getProperty("dctm.username");
            String password = props.getProperty("dctm.password");

            logger.info("Repository: " + repoName);
            logger.info("User: " + userName);

            // Initialize session manager with credentials
            DocumentumSessionManager.initSessionManager(repoName, userName, password);

            // Get session
            session = DocumentumSessionManager.getSession(repoName);
            if (session == null) {
                logger.error("Failed to establish session to Documentum repository");
                System.exit(1);
            }

            logger.info("Connected to Docbase: " + session.getDocbaseName());

            // Create export directories
            String exportPath = "data/sfsApproved_documents";
            File exportDir = new File(exportPath);
            if (!exportDir.exists()) {
                exportDir.mkdirs();
                logger.info("Created export directory: " + exportPath);
            }

            String documentsDir = exportPath + "/sfs_approved_documents";
            File docDir = new File(documentsDir);
            if (!docDir.exists()) {
                docDir.mkdirs();
                logger.info("Created documents directory: " + documentsDir);
            }

            // Export approved documents
            String csvFile = exportPath + "/SFS_Approved_Documents_Export.csv";
            logger.info("========== STEP 1: EXPORTING APPROVED DOCUMENTS ==========");
            exportApprovedDocuments(session, csvFile, documentsDir);

            // Release session
            DocumentumSessionManager.releaseSession(session);

            long endTime = System.currentTimeMillis();
            long totalTime = endTime - startTime;
            long minutes = (totalTime / 1000) / 60;
            long seconds = (totalTime / 1000) % 60;

            logger.info("========== EXPORT COMPLETED SUCCESSFULLY ==========");
            logger.info("Total Execution Time: " + minutes + " min " + seconds + " sec (" + totalTime + " ms)");
            logger.info("Exported documents stored in: " + exportPath);

        } catch (Exception e) {
            logger.error("Error during export: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        } finally {
            if (session != null) {
                try {
                    DocumentumSessionManager.releaseSession(session);
                } catch (Exception e) {
                    logger.warn("Error releasing session: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Export approved documents with approval workflow attributes
     * Uses the SAME approach as Step 1 (SFSExportOperation) for consistent document downloading
     */
    private static void exportApprovedDocuments(IDfSession session, String csvFile, String documentsDir) throws DfException, IOException {
        BufferedWriter csvWriter = null;
        IDfCollection collection = null;
        int documentCount = 0;
        int contentExportCount = 0;
        int failureCount = 0;

        File docsDir = new File(documentsDir);
        if (!docsDir.exists()) {
            docsDir.mkdirs();
            logger.info("Created documents directory: " + docsDir.getAbsolutePath());
        }

        try {
            csvWriter = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(csvFile), StandardCharsets.UTF_8));

            // Write CSV header
            String header = "r_object_id,i_folder_id,object_name,r_object_type,user_name,uin,ho_ro,department,ro_name," +
                    "from_digitization,subject,document_type,document_category,document_serial_number,page_start," +
                    "page_end,total_pages,is_approved,approved_by,approved_on,approver_comments,requested_by," +
                    "requestor_comments,download_status,error_message";
            csvWriter.write(header);
            csvWriter.newLine();

            // DQL Query: Export approved documents with approval workflow attributes
            String dqlQuery = "SELECT r_object_id,i_folder_id,object_name,r_object_type,user_name,uin,ho_ro,department,ro_name," +
                    "from_digitization,subject,document_type,document_category,document_serial_number,page_start," +
                    "page_end,total_pages,is_approved,approved_by,approved_on,approver_comments,requested_by," +
                    "requestor_comments FROM edmapp_sfs_document WHERE FOLDER('/SFS',DESCEND) AND is_approved = true " +
                    "AND subject != 'Approved' ORDER BY uin";

            logger.info("Executing DQL query for approved documents...");

            // Execute query using proper DFC API
            IDfQuery query = new DfQuery();
            query.setDQL(dqlQuery);
            collection = query.execute(session, IDfQuery.DF_READ_QUERY);

            logger.info("Query executed successfully. Processing documents...");

            // Step 1: Export metadata to CSV and get all document IDs
            while (collection.next()) {
                documentCount++;

                if (documentCount % 100 == 0) {
                    logger.info("Progress: Processed " + documentCount + " documents...");
                }

                try {
                    // Extract document attributes from collection
                    String rObjectId = collection.getString("r_object_id");
                    String iFolderId = collection.getString("i_folder_id");
                    String objectName = collection.getString("object_name");
                    String rObjectType = collection.getString("r_object_type");
                    String userName = collection.getString("user_name");
                    String uin = collection.getString("uin");
                    String hoRo = collection.getString("ho_ro");
                    String department = collection.getString("department");
                    String roName = collection.getString("ro_name");
                    String fromDigitization = collection.getString("from_digitization");
                    String subject = collection.getString("subject");
                    String documentType = collection.getString("document_type");
                    String documentCategory = collection.getString("document_category");
                    String documentSerialNumber = collection.getString("document_serial_number");
                    String pageStart = collection.getString("page_start");
                    String pageEnd = collection.getString("page_end");
                    String totalPages = collection.getString("total_pages");
                    String isApproved = collection.getString("is_approved");
                    String approvedBy = collection.getString("approved_by");
                    String approvedOn = collection.getString("approved_on");
                    String approverComments = collection.getString("approver_comments");
                    String requestedBy = collection.getString("requested_by");
                    String requestorComments = collection.getString("requestor_comments");

                    String downloadStatus = "Pending";
                    String errorMessage = "";

                    // Try to download content
                    try {
                        IDfSysObject sysObj = (IDfSysObject) session.getObject(new DfId(rObjectId));
                        double contentSize = sysObj.getContentSize();

                        if (contentSize > 0) {
                            // Get file format extension from Documentum (SAME AS STEP 1)
                            String ext = "";
                            try {
                                ext = sysObj.getFormat().getDOSExtension();
                            } catch (Exception e) {
                                // Ignore format errors, default to empty extension
                                logger.debug("Could not get format for " + objectName + ": " + e.getMessage());
                            }

                            // Create UIN-based folder structure
                            String uinFolder = uin != null && !uin.isEmpty() ? uin : "NO_UIN";
                            File uinDir = new File(docsDir, uinFolder);
                            if (!uinDir.exists()) {
                                uinDir.mkdirs();
                                logger.info("Created UIN folder: " + uinDir.getAbsolutePath());
                            }

                            // Sanitize filename (SAME AS STEP 1)
                            String safeFileName = objectName.replaceAll("[\\\\/:*?\"<>|]", "_");
                            if (ext != null && !ext.isEmpty()) {
                                safeFileName += "." + ext;
                            }

                            // Handle duplicate filenames (SAME AS STEP 1)
                            File destFile = new File(uinDir, safeFileName);
                            if (destFile.exists()) {
                                safeFileName = objectName.replaceAll("[\\\\/:*?\"<>|]", "_") + "_" + rObjectId;
                                if (ext != null && !ext.isEmpty()) {
                                    safeFileName += "." + ext;
                                }
                                destFile = new File(uinDir, safeFileName);
                            }

                            // Download file (SAME AS STEP 1)
                            sysObj.getFile(destFile.getAbsolutePath());
                            downloadStatus = "Success";
                            contentExportCount++;
                            logger.info("Downloaded: " + uinFolder + "/" + safeFileName + " (" + (long) contentSize + " bytes)");
                        } else {
                            downloadStatus = "No Content";
                            errorMessage = "Content size is 0";
                            logger.debug("No content for: " + objectName + " (UIN: " + uin + ")");
                        }
                    } catch (Exception e) {
                        downloadStatus = "Failed";
                        String msg = e.getMessage();
                        if (msg != null && msg.length() > 100) {
                            msg = msg.substring(0, 100);
                        }
                        errorMessage = msg != null ? msg : e.getClass().getSimpleName();
                        logger.debug("Error downloading " + objectName + " (UIN: " + uin + "): " + e.getMessage());
                    }

                    // Write CSV row
                    String csvLine = escapeCsvField(rObjectId) + "," +
                            escapeCsvField(iFolderId) + "," +
                            escapeCsvField(objectName) + "," +
                            escapeCsvField(rObjectType) + "," +
                            escapeCsvField(userName) + "," +
                            escapeCsvField(uin) + "," +
                            escapeCsvField(hoRo) + "," +
                            escapeCsvField(department) + "," +
                            escapeCsvField(roName) + "," +
                            escapeCsvField(fromDigitization) + "," +
                            escapeCsvField(subject) + "," +
                            escapeCsvField(documentType) + "," +
                            escapeCsvField(documentCategory) + "," +
                            escapeCsvField(documentSerialNumber) + "," +
                            escapeCsvField(pageStart) + "," +
                            escapeCsvField(pageEnd) + "," +
                            escapeCsvField(totalPages) + "," +
                            escapeCsvField(isApproved) + "," +
                            escapeCsvField(approvedBy) + "," +
                            escapeCsvField(approvedOn) + "," +
                            escapeCsvField(approverComments) + "," +
                            escapeCsvField(requestedBy) + "," +
                            escapeCsvField(requestorComments) + "," +
                            escapeCsvField(downloadStatus) + "," +
                            escapeCsvField(errorMessage);
                    csvWriter.write(csvLine);
                    csvWriter.newLine();

                } catch (Exception e) {
                    failureCount++;
                    logger.error("Critical error processing document " + documentCount + ": " + e.getMessage());
                }
            }

            logger.info("========== APPROVED DOCUMENTS EXPORT SUMMARY ==========");
            logger.info("Total Documents Found: " + documentCount);
            logger.info("Total Metadata Exported to CSV: " + (documentCount - failureCount));
            logger.info("Total Document Content Downloaded: " + contentExportCount);
            logger.info("Total Processing Failures: " + failureCount);
            logger.info("CSV File: " + csvFile);
            logger.info("Content Directory: " + docsDir.getAbsolutePath());

        } finally {
            if (csvWriter != null) {
                try {
                    csvWriter.close();
                } catch (IOException e) {
                    logger.warn("Error closing CSV writer: " + e.getMessage());
                }
            }
            if (collection != null) {
                try {
                    collection.close();
                } catch (Exception e) {
                    logger.warn("Error closing collection: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Escape CSV field values
     */
    private static String escapeCsvField(String field) {
        if (field == null || field.isEmpty()) {
            return "";
        }
        if (field.contains(",") || field.contains("\"") || field.contains("\n")) {
            return "\"" + field.replace("\"", "\"\"") + "\"";
        }
        return field;
    }
}
