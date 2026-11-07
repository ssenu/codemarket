package kr.ac.mjc.codemarket.common.file.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "stored_file")
public class StoredFile extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false)
    private User owner;

    @Column(nullable = false)
    private String originalName;

    @Column(nullable = false, unique = true)
    private String storageKey;

    @Column(nullable = false)
    private long sizeBytes;

    @Column(nullable = false, length = 100)
    private String contentType;

    @Column(name = "is_public", nullable = false)
    private boolean publicFile;

    protected StoredFile() {
    }

    public StoredFile(User owner, String originalName, String storageKey, long sizeBytes, String contentType, boolean publicFile) {
        this.owner = owner;
        this.originalName = originalName;
        this.storageKey = storageKey;
        this.sizeBytes = sizeBytes;
        this.contentType = contentType;
        this.publicFile = publicFile;
    }

    public User getOwner() {
        return owner;
    }

    public String getOriginalName() {
        return originalName;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getContentType() {
        return contentType;
    }

    public boolean isPublicFile() {
        return publicFile;
    }
}
