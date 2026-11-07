package kr.ac.mjc.codemarket.outsourcing.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.error.BusinessException;
import kr.ac.mjc.codemarket.common.file.model.StoredFile;
import kr.ac.mjc.codemarket.common.model.BaseEntity;

@Entity
@Table(name = "delivery")
public class Delivery extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "milestone_id", nullable = false)
    private Milestone milestone;

    @Column(columnDefinition = "TEXT")
    private String note;

    @Column(length = 500)
    private String link;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "file_id")
    private StoredFile file;

    @Column(columnDefinition = "TEXT")
    private String revisionReason;

    protected Delivery() {
    }

    public Delivery(Milestone milestone, String note, String link, StoredFile file) {
        boolean empty = (note == null || note.isBlank()) && (link == null || link.isBlank()) && file == null;
        if (empty) {
            throw BusinessException.badRequest("설명, 링크, 파일 중 하나는 있어야 합니다.");
        }
        this.milestone = milestone;
        this.note = note;
        this.link = link;
        this.file = file;
    }

    public void recordRevisionReason(String reason) {
        if (reason == null || reason.isBlank()) {
            throw BusinessException.badRequest("수정 요청 사유를 입력해 주세요.");
        }
        this.revisionReason = reason;
    }

    public Milestone getMilestone() {
        return milestone;
    }

    public String getNote() {
        return note;
    }

    public String getLink() {
        return link;
    }

    public StoredFile getFile() {
        return file;
    }

    public String getRevisionReason() {
        return revisionReason;
    }
}
