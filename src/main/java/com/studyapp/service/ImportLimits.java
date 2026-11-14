package com.studyapp.service;

import java.io.File;

import com.studyapp.controller.CustomException;

/** Limits that keep an import from exhausting memory. */
public final class ImportLimits {

    /** Import files are read into memory in one go, so very large ones are refused. */
    public static final long MAX_IMPORT_BYTES = 10L * 1024 * 1024;

    private ImportLimits() {
    }

    /** @throws CustomException if the file is larger than {@link #MAX_IMPORT_BYTES} */
    public static void requireWithinLimit(File file) throws CustomException {
        requireWithinLimit(file, MAX_IMPORT_BYTES);
    }

    static void requireWithinLimit(File file, long maxBytes) throws CustomException {
        // length() is 0 for a missing file; the caller reports that case when it opens the file.
        if (file != null && file.length() > maxBytes) {
            throw new CustomException("The file is too large to import. The limit is "
                    + (maxBytes / (1024 * 1024)) + " MB.");
        }
    }
}
