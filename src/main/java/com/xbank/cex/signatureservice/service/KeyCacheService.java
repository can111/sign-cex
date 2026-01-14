package com.xbank.cex.signatureservice.service;

import org.springframework.stereotype.Service;
import com.xbank.cex.signatureservice.model.KeyMetadata;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory cache for key metadata (alias, publicKey, curve, fingerprint).
 * Used by both SoftHSM and CEX profiles to avoid repeated HSM queries.
 */
@Service
@lombok.RequiredArgsConstructor
public class KeyCacheService {

    // In-memory cache for speed (optional - could be removed if DB is fast enough,
    // but requested "KeyCache" implies caching)
    // We will use a simple map as a L1 cache, but write-through to DB.
    private final java.util.concurrent.ConcurrentHashMap<String, KeyMetadata> l1Cache = new java.util.concurrent.ConcurrentHashMap<>();

    private final com.xbank.cex.signatureservice.repository.KeyMetadataRepository keyRepository;

    @org.springframework.transaction.annotation.Transactional
    public void put(String alias, String publicKeyBase64, String curve, String publicKeyFingerprint, byte[] keyBlob) {
        if (alias == null || alias.isBlank())
            return;

        KeyMetadata meta = new KeyMetadata();
        meta.setKeyLabel(alias);
        meta.setPublicKeyBase64(publicKeyBase64);
        meta.setCurve(curve);
        meta.setFingerprint(publicKeyFingerprint);
        meta.setKeyBlob(keyBlob);
        meta.setCreatedAt(Instant.now());

        // Save to DB
        keyRepository.save(meta);

        // Update Cache
        l1Cache.put(alias, meta);
    }

    public void put(String alias, String publicKeyBase64, String curve, String publicKeyFingerprint) {
        put(alias, publicKeyBase64, curve, publicKeyFingerprint, null);
    }

    public Optional<Map<String, Object>> getKeyInfo(String alias) {
        // Check L1
        KeyMetadata meta = l1Cache.get(alias);

        if (meta == null) {
            // Check DB
            Optional<KeyMetadata> dbOpt = keyRepository.findByKeyLabel(alias);
            if (dbOpt.isEmpty())
                return Optional.empty();
            meta = dbOpt.get();
            l1Cache.put(alias, meta);
        }

        return Optional.of(Map.of(
                "keyLabel", meta.getKeyLabel(),
                "publicKey", meta.getPublicKeyBase64(),
                "curve", meta.getCurve(),
                "fingerprint", meta.getFingerprint(),
                "createdAt", meta.getCreatedAt().toString(),
                "hasKeyBlob", (meta.getKeyBlob() != null)));
    }

    public Optional<String> getPublicKeyBase64(String alias) {
        return getKeyMetadata(alias).map(KeyMetadata::getPublicKeyBase64);
    }

    public Optional<String> getCurve(String alias) {
        return getKeyMetadata(alias).map(KeyMetadata::getCurve);
    }

    public Optional<byte[]> getKeyBlob(String alias) {
        return getKeyMetadata(alias).map(KeyMetadata::getKeyBlob);
    }

    public Optional<String> resolveAliasByFingerprint(String publicKeyFingerprint) {
        // Check L1 first? Or DB directly to ensure global consistency?
        // Let's check DB for authority.
        return keyRepository.findByFingerprint(publicKeyFingerprint).map(KeyMetadata::getKeyLabel);
    }

    public List<Map<String, Object>> listKeyInfos() {
        // Fetch all from DB
        return keyRepository.findAll().stream().map(meta -> {
            l1Cache.put(meta.getKeyLabel(), meta); // Populate cache on list
            return Map.<String, Object>of(
                    "keyLabel", meta.getKeyLabel(),
                    "publicKey", meta.getPublicKeyBase64(),
                    "curve", meta.getCurve());
        }).collect(java.util.stream.Collectors.toList());
    }

    private Optional<KeyMetadata> getKeyMetadata(String alias) {
        if (l1Cache.containsKey(alias))
            return Optional.of(l1Cache.get(alias));
        return keyRepository.findByKeyLabel(alias).map(found -> {
            l1Cache.put(alias, found);
            return found;
        });
    }
}
