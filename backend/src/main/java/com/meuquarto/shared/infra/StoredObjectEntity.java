package com.meuquarto.shared.infra;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One row of {@code stored_objects}: a small file (today only avatars) kept in the database. */
@Entity
@Table(name = "stored_objects")
public class StoredObjectEntity {

    @Id
    private String key;

    @Column(nullable = false)
    private byte[] content;

    @Column(name = "content_type", nullable = false)
    private String contentType;

    protected StoredObjectEntity() {} // for JPA

    StoredObjectEntity(String key, byte[] content, String contentType) {
        this.key = key;
        this.content = content;
        this.contentType = contentType;
    }

    byte[] content() {
        return content;
    }

    String contentType() {
        return contentType;
    }
}
