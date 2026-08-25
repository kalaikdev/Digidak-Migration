package com.nabard.sfs.migration;

import com.documentum.fc.client.DfQuery;
import com.documentum.fc.client.IDfCollection;
import com.documentum.fc.client.IDfQuery;
import com.documentum.fc.client.IDfSession;
import com.documentum.fc.client.IDfSysObject;
import com.documentum.fc.common.DfException;
import com.documentum.fc.common.DfId;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Export Operation for SFS Records.
 * Extracts SFS folders and documents metadata from legacy Documentum repository.
 */
public class SFSExportOperation {

    private static final Logger logger = LogManager.getLogger(SFSExportOperation.class);

    /**
     * Extracts SFS Folders metadata to CSV file.
     *
     * @param session Documentum session
     * @param outputFilePath Output directory path
     * @param repoName Repository name
     * @param threadCount Number of threads for parallel processing
     * @param timeoutHours Timeout in hours
     */
    public void extractSFSFoldersCSV(IDfSession session, String outputFilePath, String repoName,
            int threadCount, int timeoutHours) {

        // DQL Query for SFS Folders from source schema: edmapp_sfs_folder
        String dql = "SELECT r_object_id, object_name, r_object_type, owner_name, user_name, uin, " +
                "ho_ro, department, ro_name, from_digitization " +
                "FROM edmapp_sfs_folder WHERE FOLDER('/SFS Digitization', DESCEND)";

        logger.info("========== Exporting SFS FOLDERS ==========");
        exportToCSV(session, outputFilePath, dql, repoName, threadCount, timeoutHours, "SFS_Folders_Export.csv");
    }

    /**
     * Extracts SFS Documents metadata to CSV file AND downloads document content.
     *
     * @param session Documentum session
     * @param outputFilePath Output directory path
     * @param repoName Repository name
     * @param threadCount Number of threads for parallel processing
     * @param timeoutHours Timeout in hours
     */
    public void extractSFSDocumentsCSV(IDfSession session, String outputFilePath, String repoName,
            int threadCount, int timeoutHours) {

        // DQL Query for SFS Documents from source schema: edmapp_sfs_document
        String dql = "SELECT r_object_id, object_name, r_object_type, owner_name, user_name, uin, " +
                "ho_ro, department, ro_name, from_digitization, total_pages " +
                "FROM edmapp_sfs_document WHERE FOLDER('/SFS Digitization', DESCEND)";

        logger.info("========== Exporting SFS DOCUMENTS ==========");
        exportToCSV(session, outputFilePath, dql, repoName, threadCount, timeoutHours, "SFS_Documents_Export.csv");

        // Also export document content
        logger.info("========== Downloading SFS DOCUMENT CONTENT ==========");
        exportDocumentContent(session, outputFilePath, repoName);
    }

    /**
     * Downloads actual document content files.
     */
    private void exportDocumentContent(IDfSession session, String outputBasePath, String repoName) {
        String dql = "SELECT r_object_id, object_name FROM edmapp_sfs_document WHERE FOLDER('/SFS Digitization', DESCEND)";

        File baseDir = new File(outputBasePath);
        File docsDir = new File(baseDir, "sfs_documents");
        if (!docsDir.exists()) {
            docsDir.mkdirs();
        }

        IDfCollection collection = null;
        int downloadCount = 0;
        try {
            IDfQuery query = new DfQuery();
            query.setDQL(dql);
            collection = query.execute(session, IDfQuery.DF_READ_QUERY);

            while (collection.next()) {
                String objectId = collection.getString("r_object_id");
                String objectName = collection.getString("object_name");

                try {
                    IDfSysObject sysObj = (IDfSysObject) session.getObject(new DfId(objectId));
                    double contentSize = sysObj.getContentSize();

                    if (contentSize > 0) {
                        String ext = "";
                        try {
                            ext = sysObj.getFormat().getDOSExtension();
                        } catch (Exception e) {
                            // Ignore format errors
                        }

                        // Sanitize filename
                        String safeFileName = objectName.replaceAll("[\\\\/:*?\"<>|]", "_");
                        if (ext != null && !ext.isEmpty()) {
                            safeFileName += "." + ext;
                        }

                        File destFile = new File(docsDir, safeFileName);
                        if (destFile.exists()) {
                            safeFileName = objectName.replaceAll("[\\\\/:*?\"<>|]", "_") + "_" + objectId;
                            if (ext != null && !ext.isEmpty()) {
                                safeFileName += "." + ext;
                            }
                            destFile = new File(docsDir, safeFileName);
                        }

                        sysObj.getFile(destFile.getAbsolutePath());
                        downloadCount++;
                        logger.info("Downloaded: " + safeFileName);
                    }
                } catch (Exception e) {
                    logger.error("Error downloading document " + objectName + ": " + e.getMessage());
                }
            }

            logger.info("Downloaded " + downloadCount + " document files to: " + docsDir.getAbsolutePath());

        } catch (Exception e) {
            logger.error("Error in exportDocumentContent: " + e.getMessage());
        } finally {
            if (collection != null) {
                try {
                    collection.close();
                } catch (Exception e) {
                    logger.error("Error closing collection: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Internal method to export data to CSV file.
     *
     * @param session Documentum session
     * @param outputBasePath Base path for output
     * @param dql DQL Query to execute
     * @param repoName Repository name
     * @param threadCount Number of threads for parallel processing
     * @param timeoutHours Timeout in hours
     * @param csvFileName CSV file name
     */
    private void exportToCSV(IDfSession session, String outputBasePath, String dql, String repoName,
            int threadCount, int timeoutHours, String csvFileName) {

        logger.info("Executing Query: " + dql);

        // Determine output file path
        File baseDir = new File(outputBasePath);
        if (!baseDir.exists()) {
            baseDir.mkdirs();
        }
        String outputFilePath = new File(baseDir, csvFileName).getAbsolutePath();

        IDfCollection collection = null;
        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(outputFilePath), StandardCharsets.UTF_8))) {

            IDfQuery query = new DfQuery();
            query.setDQL(dql);
            collection = query.execute(session, IDfQuery.DF_READ_QUERY);

            // Determine headers based on CSV file name
            String[] headers = null;
            if (csvFileName.contains("Folders")) {
                headers = new String[]{
                        "r_object_id", "object_name", "r_object_type", "owner_name", "user_name",
                        "uin", "ho_ro", "department", "ro_name", "from_digitization"
                };
            } else if (csvFileName.contains("Documents")) {
                headers = new String[]{
                        "r_object_id", "object_name", "r_object_type", "owner_name", "user_name",
                        "uin", "ho_ro", "department", "ro_name", "from_digitization", "total_pages"
                };
            }

            if (headers == null) {
                logger.error("Unknown CSV file type: " + csvFileName);
                return;
            }

            // Write Headers
            List<String> outputHeaders = new ArrayList<>(Arrays.asList(headers));
            outputHeaders.add("export_status");
            outputHeaders.add("error_message");
            writeLine(writer, outputHeaders.toArray(new String[0]));

            logger.info("Initializing Thread Pool with size: " + threadCount);
            ExecutorService executor = Executors.newFixedThreadPool(threadCount);

            int count = 0;
            logger.info("Starting export to " + csvFileName + "...");

            while (collection.next()) {
                final List<String> row = new ArrayList<>();

                // Extract all data from collection while the cursor is strictly on this row
                for (String header : headers) {
                    String val = "";
                    if (collection.hasAttr(header)) {
                        val = collection.getString(header);
                    }
                    row.add(val);
                }

                final String objectId = collection.getString("r_object_id");
                final String objectName = collection.getString("object_name");
                final int currentCount = count + 1;

                // Add to thread pool for processing (currently just adds status)
                executor.submit(() -> {
                    String exportStatus = "Success";
                    String exportError = "";

                    if (!objectId.isEmpty() && !objectName.isEmpty()) {
                        logger.info("Processing record " + currentCount + ": " + objectName);
                        try {
                            // Add any specific processing here if needed
                            // For now, just mark as success
                        } catch (Exception e) {
                            exportStatus = "Failed";
                            exportError = e.getMessage();
                            logger.error("  -> Export failed (" + objectName + "): " + e.getMessage());
                        }
                    }

                    row.add(exportStatus);
                    row.add(exportError);

                    // Synchronize writing to the shared CSV file
                    synchronized (writer) {
                        try {
                            writeLine(writer, row.toArray(new String[0]));
                        } catch (IOException e) {
                            logger.error("Error writing to CSV: " + e.getMessage());
                        }
                    }
                });

                count++;
            }

            // Wait for all threads to finish
            executor.shutdown();
            try {
                if (!executor.awaitTermination(timeoutHours, TimeUnit.HOURS)) {
                    executor.shutdownNow();
                }
            } catch (InterruptedException ie) {
                executor.shutdownNow();
                Thread.currentThread().interrupt();
            }

            logger.info("Exported " + count + " rows to " + outputFilePath);

        } catch (DfException | IOException e) {
            logger.error("Error in exportToCSV", e);
        } finally {
            if (collection != null) {
                try {
                    collection.close();
                } catch (DfException e) {
                    logger.error("Error closing collection: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Writes a CSV line with proper escaping.
     */
    private void writeLine(BufferedWriter writer, String[] values) throws IOException {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.length; i++) {
            String value = values[i];
            if (value == null) {
                value = "";
            }
            // CSV Escaping
            boolean needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n")
                    || value.contains("\r");

            if (needsQuotes) {
                value = value.replace("\"", "\"\"");
                sb.append("\"").append(value).append("\"");
            } else {
                sb.append(value);
            }

            if (i < values.length - 1) {
                sb.append(",");
            }
        }
        sb.append(System.lineSeparator());
        writer.write(sb.toString());
    }

    /**
     * Extracts SFS Metadata to CSV file.
     *
     * @param session Documentum session
     * @param outputFilePath Output directory path
     * @param threadCount Number of threads for parallel processing
     * @param timeoutHours Timeout in hours
     */
    public void extractSFSMetadataCSV(IDfSession session, String outputFilePath,
            int threadCount, int timeoutHours) {

        // DQL Query for SFS Metadata from edmapp_sfs_metadata table
        String dql = "SELECT r_object_id, object_name, r_object_type, uin, document_category, " +
                "document_type, department_name, start_page, end_page, serial_number, " +
                "source_object_id, task_completed, ho_ro, ro_name FROM edmapp_sfs_metadata";

        logger.info("========== Exporting SFS METADATA ==========");
        exportMetadataToCSV(session, outputFilePath, dql, threadCount, timeoutHours, "SFS_Metadata_Export.csv");
    }

    /**
     * Internal method to export metadata to CSV file.
     */
    private void exportMetadataToCSV(IDfSession session, String outputBasePath, String dql,
            int threadCount, int timeoutHours, String csvFileName) {

        logger.info("Executing Query: " + dql);

        File baseDir = new File(outputBasePath);
        if (!baseDir.exists()) {
            baseDir.mkdirs();
        }
        String outputFilePath = new File(baseDir, csvFileName).getAbsolutePath();

        IDfCollection collection = null;
        try (BufferedWriter writer = new BufferedWriter(new OutputStreamWriter(new FileOutputStream(outputFilePath), StandardCharsets.UTF_8))) {

            IDfQuery query = new DfQuery();
            query.setDQL(dql);
            collection = query.execute(session, IDfQuery.DF_READ_QUERY);

            String[] headers = {
                    "r_object_id", "object_name", "r_object_type", "uin", "document_category",
                    "document_type", "department_name", "start_page", "end_page", "serial_number",
                    "source_object_id", "task_completed", "ho_ro", "ro_name"
            };

            // Write Headers
            List<String> outputHeaders = new ArrayList<>(Arrays.asList(headers));
            outputHeaders.add("export_status");
            outputHeaders.add("error_message");
            writeLine(writer, outputHeaders.toArray(new String[0]));

            int count = 0;
            logger.info("Starting metadata export to " + csvFileName + "...");

            while (collection.next()) {
                final List<String> row = new ArrayList<>();

                for (String header : headers) {
                    String val = "";
                    if (collection.hasAttr(header)) {
                        val = collection.getString(header);
                    }
                    row.add(val);
                }

                String exportStatus = "Success";
                String exportError = "";

                row.add(exportStatus);
                row.add(exportError);

                synchronized (writer) {
                    writeLine(writer, row.toArray(new String[0]));
                }

                count++;
            }

            logger.info("Exported " + count + " metadata rows to " + outputFilePath);

        } catch (DfException | IOException e) {
            logger.error("Error in exportMetadataToCSV", e);
        } finally {
            if (collection != null) {
                try {
                    collection.close();
                } catch (DfException e) {
                    logger.error("Error closing collection: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Main entry point for SFS Export Operation.
     */
    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();

        // Ensure logs directory exists
        File logsDir = new File("logs");
        if (!logsDir.exists()) {
            logsDir.mkdirs();
        }

        Properties prop = new Properties();
        try (InputStream input = SFSExportOperation.class.getClassLoader().getResourceAsStream("application.properties")) {

            if (input == null) {
                logger.error("Sorry, unable to find application.properties");
                return;
            }
            prop.load(input);

            String repoName = prop.getProperty("dctm.repository");
            String userName = prop.getProperty("dctm.username");
            String password = prop.getProperty("dctm.password");
            String exportPath = prop.getProperty("path.export");

            int threadCount = 10;
            String threadCountStr = prop.getProperty("export.thread.count");
            if (threadCountStr != null && !threadCountStr.isEmpty()) {
                try {
                    threadCount = Integer.parseInt(threadCountStr);
                } catch (NumberFormatException e) {
                    logger.warn("Invalid export.thread.count property. Using default: " + threadCount);
                }
            }

            int timeoutHours = 24;
            String timeoutStr = prop.getProperty("export.timeout.hours");
            if (timeoutStr != null && !timeoutStr.isEmpty()) {
                try {
                    timeoutHours = Integer.parseInt(timeoutStr);
                } catch (NumberFormatException e) {
                    logger.warn("Invalid export.timeout.hours property. Using default: " + timeoutHours);
                }
            }

            logger.info(
                    "====================================================================================================");
            logger.info("Starting SFS Export Operation (Step 1: Folders, Documents, Content)");
            logger.info("Repository: " + repoName);
            logger.info("User: " + userName);
            logger.info("Export Path: " + exportPath);
            logger.info("Thread Count: " + threadCount);
            logger.info("Timeout (Hours): " + timeoutHours);
            logger.info(
                    "====================================================================================================");

            if (exportPath == null || exportPath.trim().isEmpty()) {
                exportPath = "data";
            }

            // Ensure export directory exists
            File exportDir = new File(exportPath);
            if (!exportDir.exists()) {
                boolean created = exportDir.mkdirs();
                if (created) {
                    logger.info("Created export directory: " + exportDir.getAbsolutePath());
                }
            }

            // Initialize Session Manager
            DocumentumSessionManager.initSessionManager(repoName, userName, password);

            // Get Session
            IDfSession session = DocumentumSessionManager.getSession(repoName);
            logger.info("Session created. Connected to Docbase: " + session.getDocbaseName());

            // Run Export
            SFSExportOperation exporter = new SFSExportOperation();

            // Step 1: Export SFS Folders and Documents
            logger.info("\n========== STEP 1: EXPORTING FOLDERS AND DOCUMENTS ==========");
            exporter.extractSFSFoldersCSV(session, exportPath, repoName, threadCount, timeoutHours);
            exporter.extractSFSDocumentsCSV(session, exportPath, repoName, threadCount, timeoutHours);

            // Release Session
            DocumentumSessionManager.releaseSession(session);

            long endTime = System.currentTimeMillis();
            long totalTime = endTime - startTime;

            long minutes = (totalTime / 1000) / 60;
            long seconds = (totalTime / 1000) % 60;

            logger.info(
                    "====================================================================================================");
            logger.info("SFS Export Completed Successfully");
            logger.info("Total Execution Time: " + minutes + " min " + seconds + " sec (" + totalTime + " ms)");
            logger.info(
                    "====================================================================================================");

        } catch (Exception e) {
            logger.error("SFS Export operation failed", e);
            e.printStackTrace();
        }
    }
}
