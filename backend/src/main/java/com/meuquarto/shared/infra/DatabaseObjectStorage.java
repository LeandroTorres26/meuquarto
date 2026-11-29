package com.meuquarto.shared.infra;

import com.meuquarto.shared.storage.ObjectStorage;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * {@link ObjectStorage} that keeps each object as a row of {@code stored_objects}, through JPA. Avatars
 * are small (re-encoded and limited in size), so a {@code bytea} column is enough.
 */
@Component
class DatabaseObjectStorage implements ObjectStorage {

    private final StoredObjectRepository repository;

    DatabaseObjectStorage(StoredObjectRepository repository) {
        this.repository = repository;
    }

    @Override
    public void put(String key, byte[] content, String contentType) {
        // The key is set by us, so save() inserts a new row or replaces the one with the same key.
        repository.save(new StoredObjectEntity(key, content, contentType));
    }

    @Override
    public Optional<StoredObject> get(String key) {
        return repository.findById(key).map(row -> new StoredObject(row.content(), row.contentType()));
    }

    /**
     * Runs in a transaction of its own: the avatar code deletes the old picture after the profile's
     * transaction has committed, and without a new transaction JPA would never write the delete.
     */
    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void delete(String key) {
        repository.deleteById(key); // a key that is not there is simply ignored
    }
}
