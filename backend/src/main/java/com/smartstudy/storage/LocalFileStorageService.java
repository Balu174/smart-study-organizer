package com.smartstudy.storage;

import com.smartstudy.common.config.AppProperties;
import com.smartstudy.common.exception.NotFoundException;
import com.smartstudy.common.exception.StorageException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;
import org.springframework.stereotype.Service;

/** Files live under {@code STORAGE_DIR/{userId}/{uuid}} — never under a folder the web server serves. */
@Service
public class LocalFileStorageService implements StorageService {

    private final Path root;

    public LocalFileStorageService(AppProperties app) {
        this.root = Path.of(app.storageDir()).toAbsolutePath().normalize();
    }

    @Override
    public String store(UUID ownerId, byte[] content) {
        String key = ownerId + "/" + UUID.randomUUID();
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content, StandardOpenOption.CREATE_NEW);
            return key;
        } catch (IOException e) {
            throw new StorageException("We couldn't save the file. Please try again.", e);
        }
    }

    @Override
    public InputStream open(String key) {
        try {
            return Files.newInputStream(resolve(key));
        } catch (NoSuchFileException e) {
            throw new NotFoundException("The file");
        } catch (IOException e) {
            throw new StorageException("We couldn't read the file. Please try again.", e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new StorageException("We couldn't delete the file. Please try again.", e);
        }
    }

    /** Refuses any key that would point outside the storage folder (e.g. "../"). */
    Path resolve(String key) {
        Path p = root.resolve(key).normalize();
        if (!p.startsWith(root) || p.equals(root)) {
            throw new IllegalArgumentException("Invalid storage key");
        }
        return p;
    }
}
