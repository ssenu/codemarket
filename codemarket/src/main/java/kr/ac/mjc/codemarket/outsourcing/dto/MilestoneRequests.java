package kr.ac.mjc.codemarket.outsourcing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 마일스톤 API의 요청(스펙 7.5 마일스톤). */
public final class MilestoneRequests {

    private MilestoneRequests() {
    }

    /**
     * 설명(note), 링크(link), 파일(fileId) 중 하나는 있어야 한다. 링크는 http(s) 주소만, 파일은 먼저 POST /api/files(purpose=DELIVERY)로
     * 올린 제작자 본인의 파일만 받는다.
     */
    public record DeliverRequest(
            @Size(max = 2000, message = "납품 설명은 2,000자까지 쓸 수 있습니다.") String note,
            @Size(max = 500, message = "링크는 500자까지 넣을 수 있습니다.") String link,
            Long fileId) {
        public DeliverRequest {
            note = note == null || note.isBlank() ? null : note.strip();
            link = link == null || link.isBlank() ? null : link.strip();
        }
    }

    public record RevisionRequest(
            @NotBlank(message = "수정 요청 사유를 입력해 주세요.") @Size(max = 1000, message = "수정 요청 사유는 1,000자까지 쓸 수 있습니다.") String reason) {
        public RevisionRequest {
            reason = reason == null ? null : reason.strip();
        }
    }
}
