package com.school.api;

import com.school.utility.ExcelExporter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** File answers of the API. */
final class ApiFiles {

    private ApiFiles() {
    }

    static ResponseEntity<byte[]> pdf(byte[] bytes, String fileName) {
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + ExcelExporter.safeFileName(fileName) + "\"")
                .body(bytes);
    }
}
