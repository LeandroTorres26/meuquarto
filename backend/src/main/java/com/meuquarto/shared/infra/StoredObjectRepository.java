package com.meuquarto.shared.infra;

import org.springframework.data.jpa.repository.JpaRepository;

/** The rows of {@code stored_objects}; the key is the id. */
interface StoredObjectRepository extends JpaRepository<StoredObjectEntity, String> {}
