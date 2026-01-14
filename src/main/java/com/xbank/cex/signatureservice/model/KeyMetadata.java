package com.xbank.cex.signatureservice.model;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Column;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "key_metadata")
@Data
@NoArgsConstructor
@AllArgsConstructor
public class KeyMetadata {

    @Id
    @Column(name = "key_label", nullable = false, unique = true)
    private String keyLabel;

    @Column(name = "public_key_base64", length = 2048)
    private String publicKeyBase64;

    @Column(name = "curve")
    private String curve;

    @Column(name = "fingerprint", unique = true)
    private String fingerprint;

    @Lob
    @Column(name = "key_blob")
    private byte[] keyBlob;

    @Column(name = "created_at")
    private Instant createdAt;
}
