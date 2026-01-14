package com.xbank.cex.signatureservice.repository;

import com.xbank.cex.signatureservice.model.KeyMetadata;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface KeyMetadataRepository extends JpaRepository<KeyMetadata, String> {
    Optional<KeyMetadata> findByKeyLabel(String keyLabel);
    Optional<KeyMetadata> findByFingerprint(String fingerprint);
}
