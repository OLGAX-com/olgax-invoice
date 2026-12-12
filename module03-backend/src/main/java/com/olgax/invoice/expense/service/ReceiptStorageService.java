package com.olgax.invoice.expense.service;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.*;
import java.util.UUID;

@Service
public class ReceiptStorageService {

    private final Path uploadFolder =
            Path.of("uploads", "receipts")
                    .toAbsolutePath()
                    .normalize();

    public String store(MultipartFile file) {

        String extension =
                "image/png".equals(file.getContentType())
                        ? ".png" : ".jpg";

        String fileName =
                UUID.randomUUID() + extension;

        try {

            Files.createDirectories(uploadFolder);

            Path destination =
                    uploadFolder.resolve(fileName);

            try (var input = file.getInputStream()) {
                Files.copy(input, destination);
            }

            return fileName;

        } catch (IOException ex) {

            throw new IllegalStateException(
                    "Unable to store receipt", ex);
        }
    }
}