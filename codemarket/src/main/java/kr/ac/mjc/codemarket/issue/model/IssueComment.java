package kr.ac.mjc.codemarket.issue.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import kr.ac.mjc.codemarket.common.model.BaseEntity;
import kr.ac.mjc.codemarket.user.model.User;

@Entity
@Table(name = "issue_comment")
public class IssueComment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "issue_id", nullable = false)
    private Issue issue;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "varchar(30)")
    private IssueCommentKind kind;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    protected IssueComment() {
    }

    public IssueComment(Issue issue, User author, IssueCommentKind kind, String body) {
        this.issue = issue;
        this.author = author;
        this.kind = kind;
        this.body = body;
    }

    public Issue getIssue() {
        return issue;
    }

    public User getAuthor() {
        return author;
    }

    public IssueCommentKind getKind() {
        return kind;
    }

    public String getBody() {
        return body;
    }
}
