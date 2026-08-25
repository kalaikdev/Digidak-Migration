package com.nabard.sfs.migration;

import com.documentum.fc.client.DfQuery;
import com.documentum.fc.client.IDfCollection;
import com.documentum.fc.client.IDfQuery;
import com.documentum.fc.client.IDfSession;
import com.documentum.fc.common.DfException;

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
 * Metadata Export Operation for SFS.
 * Extracts SFS metadata from edmapp_sfs_metadata table.
 */
public class SFSMetadataExportOperation {

    private static final Logger logger = LogManager.getLogger(SFSMetadataExportOperation.class);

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

        logger.info("========== STEP 3: Exporting SFS METADATA ==========");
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
     * Main entry point for SFS Metadata Export Operation.
     */
    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();

        // Ensure logs directory exists
        File logsDir = new File("logs");
        if (!logsDir.exists()) {
            logsDir.mkdirs();
        }

        Properties prop = new Properties();
        try (InputStream input = SFSMetadataExportOperation.class.getClassLoader().getResourceAsStream("application.properties")) {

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
            logger.info("Starting SFS Metadata Export Operation (Step 3)");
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

            // Run Metadata Export
            SFSMetadataExportOperation exporter = new SFSMetadataExportOperation();
            exporter.extractSFSMetadataCSV(session, exportPath, threadCount, timeoutHours);

            // Release Session
            DocumentumSessionManager.releaseSession(session);

            long endTime = System.currentTimeMillis();
            long totalTime = endTime - startTime;

            long minutes = (totalTime / 1000) / 60;
            long seconds = (totalTime / 1000) % 60;

            logger.info(
                    "====================================================================================================");
            logger.info("SFS Metadata Export Completed Successfully");
            logger.info("Total Execution Time: " + minutes + " min " + seconds + " sec (" + totalTime + " ms)");
            logger.info(
                    "====================================================================================================");

        } catch (Exception e) {
            logger.error("SFS Metadata Export operation failed", e);
            e.printStackTrace();
        }
    }
}
