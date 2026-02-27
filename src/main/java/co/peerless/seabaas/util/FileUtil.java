package co.peerless.seabaas.util;

import co.peerless.seabaas.exceptions.UnProcessableEntityException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/**
 * Utility class for file operations, particularly for handling temporary files
 * created from MultipartFile uploads.
 */
@Slf4j
public class FileUtil {

    /**
     * Creates a temporary file from a MultipartFile with a default prefix.
     *
     * @param file the MultipartFile to create a temporary file from
     * @return the created temporary File
     * @throws RuntimeException if file creation fails
     */
    public static File createTempFile(MultipartFile file) {
        return createTempFile(file, "temp_upload_");
    }

    /**
     * Creates a temporary file from a MultipartFile with a custom prefix.
     *
     * @param file the MultipartFile to create a temporary file from
     * @param prefix the prefix for the temporary file name
     * @return the created temporary File
     * @throws RuntimeException if file creation fails
     */
    public static File createTempFile(MultipartFile file, String prefix) {
        return createTempFile(file, prefix, ".xlsx");
    }

    /**
     * Creates a temporary file from a MultipartFile with a custom prefix and suffix.
     *
     * @param file the MultipartFile to create a temporary file from
     * @param prefix the prefix for the temporary file name
     * @param suffix the suffix (file extension) for the temporary file
     * @return the created temporary File
     * @throws RuntimeException if file creation fails
     */
    public static File createTempFile(MultipartFile file, String prefix, String suffix) {
        try {
            File tempFile = Files.createTempFile(prefix, suffix).toFile();
            file.transferTo(tempFile);
            log.info("FileUtil | createTempFile | Temporary file created: {}", tempFile.getAbsolutePath());
            return tempFile;
        } catch (IOException e) {
            log.error("FileUtil | createTempFile | Error creating temporary file: {}", e.getMessage(), e);
            throw new UnProcessableEntityException("Failed to create temporary file", e);
        }
    }

    /**
     * Deletes a temporary file if it exists.
     *
     * @param tempFile the temporary file to delete
     */
    public static void deleteTempFile(File tempFile) {
        if (tempFile != null && tempFile.exists()) {
            try {
                Files.deleteIfExists(tempFile.toPath());
                log.info("FileUtil | deleteTempFile | Temporary file deleted: {}", tempFile.getAbsolutePath());
            } catch (IOException e) {
                log.error("FileUtil | deleteTempFile | Failed to delete temporary file: {}", tempFile.getAbsolutePath(), e);
            }
        }
    }
}

