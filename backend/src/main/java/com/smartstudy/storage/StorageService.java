package com.smartstudy.storage;

import java.io.InputStream;
import java.util.UUID;

/** Stores uploaded files outside the web root. Keys are opaque; the original filename is kept only in the database. */
public interface StorageService {

    /** Saves the bytes and returns the storage key ({@code {userId}/{uuid}}). */
    String store(UUID ownerId, byte[] content);

    InputStream open(String key);

    /** Deletes the file if it exists; missing files are ignored. */
    void delete(String key);
}
