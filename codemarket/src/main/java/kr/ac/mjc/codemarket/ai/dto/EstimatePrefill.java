package kr.ac.mjc.codemarket.ai.dto;

import kr.ac.mjc.codemarket.outsourcing.model.Platform;

/** 외주 요청서(5단계, /outsourcing/new?estimateId=)에 미리 채울 값. platform은 "잘 모르겠어요"였으면 null이다. */
public record EstimatePrefill(long estimateId, String input, Platform platform, long minPrice, long maxPrice) {
}
