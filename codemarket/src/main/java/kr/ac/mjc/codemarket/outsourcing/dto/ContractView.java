package kr.ac.mjc.codemarket.outsourcing.dto;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.dto.MessageView.FileView;

/**
 * 계약 화면(O04). 금액은 원이다. 보관 중(held)은 저장하지 않고 예치 총액에서 승인된 마일스톤 합을 뺀 값이다(스펙 7.5).
 * client는 보는 사람이 의뢰인인지다. can으로 시작하는 값은 지금 보는 사람이 누를 수 있는 버튼이다.
 * termsHtml은 MarkdownRenderer의 결과라 th:utext로 그린다. autoApproval은 승인 대기 중인 단계가 있을 때만 있다.
 */
public record ContractView(long id, String title, String status, String statusLabel, String statusBadge, boolean client,
        String clientName, String sellerName, Long sellerProfileId, String contractDate, long roomId,
        boolean prePayment, Agreement clientAgreement, Agreement sellerAgreement, boolean canAgree, boolean canPay, boolean canCancel,
        boolean paid, String paidDate, long total, long paidOut, long held, int approvedCount, int milestoneCount, int percent,
        String finalDue, AutoApproval autoApproval, List<MilestoneRow> milestones,
        int revisionLimit, String deliverables, String feeRateLabel, String termsHtml) {

    /**
     * role은 "의뢰인"·"제작자", at은 서명한 시각("2026.11.16 10:00")이고 아직이면 null이다. signaturePath는 손으로 쓴 서명의 SVG 경로
     * (viewBox 0 0 600 200), typedSignature는 이름 입력 서명이다. 둘 다 null인데 at이 있으면 서명 기능 전에 버튼으로 동의한 계약이다.
     */
    public record Agreement(String role, String name, String at, String signaturePath, String typedSignature) {
    }

    /** deadline은 "2026년 11월 23일 (월) 오전 10:00", daysLeft는 남은 날(올림, 지났으면 0)이다. */
    public record AutoApproval(int seq, String title, String deadline, long daysLeft) {
    }

    /**
     * schedule은 "기한 11.30 · 납품 11.20 · 승인 11.21"처럼 있는 날짜만 이은 것이다. stepClass는 타임라인의 점 모양이다:
     * done(승인), current(진행 중·납품됨·수정 요청), 빈 값(대기). canDeliver와 canStartRevision은 제작자, canApprove와
     * canRequestRevision은 의뢰인에게만 true다.
     */
    public record MilestoneRow(long id, int seq, String title, String description, long amount, String schedule, String status,
            String statusLabel, String statusBadge, String stepClass, boolean autoApproved, List<DeliveryRow> deliveries,
            boolean canDeliver, boolean canStartRevision, boolean canApprove, boolean canRequestRevision) {
    }

    /** link는 http(s) 주소일 때만 있다. revisionReason은 의뢰인이 이 납품에 대해 수정을 요청했을 때만 있다. */
    public record DeliveryRow(String date, String note, String link, FileView file, String revisionReason) {
    }
}
