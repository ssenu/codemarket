package kr.ac.mjc.codemarket.order.dto;

/** 권한 확인을 마친 다운로드 대상. 파일을 보내는 동안 DB 연결을 잡지 않도록 트랜잭션 밖으로 이 값만 넘긴다. */
public record DownloadFile(String storageKey, String filename) {
}
