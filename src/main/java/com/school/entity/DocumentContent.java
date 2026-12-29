package com.school.entity;

import jakarta.persistence.*;

/** Bytes of a {@link Document}, read only for a download. */
@Entity
@Table(name = "document_contents")
public class DocumentContent extends SchoolEntity {

    @Column(nullable = false, updatable = false)
    private Long documentId;

    /** The length makes Hibernate expect LONGBLOB on MySQL, see {@link MediaContent}. */
    @Lob
    @Column(nullable = false, length = Integer.MAX_VALUE)
    private byte[] content;

    public Long getDocumentId() {
        return documentId;
    }

    public void setDocumentId(Long documentId) {
        this.documentId = documentId;
    }

    public byte[] getContent() {
        return content;
    }

    public void setContent(byte[] content) {
        this.content = content;
    }
}
