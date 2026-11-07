package kr.ac.mjc.codemarket.ai.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import kr.ac.mjc.codemarket.ai.model.Difficulty;
import kr.ac.mjc.codemarket.market.model.ProductCategory;

/**
 * AiEstimator가 돌려주는 분석 결과. kind는 셋 중 하나다.
 * <ul>
 *   <li>ESTIMATED: 견적을 낼 수 있는 설명. 기능 목록, 변동 요인, 카테고리, 기술 태그가 있다.</li>
 *   <li>NOT_RELEVANT: 소프트웨어 개발과 관계없는 설명(AI의 relevant=false). rejectReason에 이유가 있다.</li>
 *   <li>REFUSED: 모델이 응답을 거절했다(stop_reason "refusal").</li>
 * </ul>
 * AI가 준 값을 그대로 믿지 않는다. 만들 때 앞뒤 공백을 지우고, 이름이 비었거나 난이도가 없는 항목을 빼고,
 * 길이와 개수를 자른다. 태그는 대소문자를 무시하고 겹치는 것을 뺀다. 카테고리가 없으면 기타(ETC)다.
 */
public record AiAnalysis(Kind kind, String rejectReason, List<Feature> features, List<Factor> factors,
        ProductCategory category, List<String> tags) {

    public enum Kind {
        ESTIMATED, NOT_RELEVANT, REFUSED
    }

    public record Feature(String name, String description, Difficulty difficulty) {
    }

    public record Factor(String name, String description) {
    }

    public static final int MAX_FEATURES = 20;
    public static final int MAX_FACTORS = 6;
    public static final int MAX_TAGS = 8;
    public static final int NAME_LENGTH = 40;
    public static final int DESCRIPTION_LENGTH = 150;
    public static final int TAG_LENGTH = 30;
    public static final int REASON_LENGTH = 200;

    public AiAnalysis {
        Objects.requireNonNull(kind, "kind");
        boolean estimated = kind == Kind.ESTIMATED;
        rejectReason = kind == Kind.NOT_RELEVANT ? emptyToNull(cut(rejectReason, REASON_LENGTH)) : null;
        features = estimated ? cleanFeatures(features) : List.of();
        factors = estimated ? cleanFactors(factors) : List.of();
        tags = estimated ? cleanTags(tags) : List.of();
        category = category == null ? ProductCategory.ETC : category;
    }

    public static AiAnalysis estimated(List<Feature> features, List<Factor> factors, ProductCategory category, List<String> tags) {
        return new AiAnalysis(Kind.ESTIMATED, null, features, factors, category, tags);
    }

    public static AiAnalysis notRelevant(String reason) {
        return new AiAnalysis(Kind.NOT_RELEVANT, reason, null, null, null, null);
    }

    public static AiAnalysis refused() {
        return new AiAnalysis(Kind.REFUSED, null, null, null, null, null);
    }

    public List<Difficulty> difficulties() {
        return features.stream().map(Feature::difficulty).toList();
    }

    private static List<Feature> cleanFeatures(List<Feature> raw) {
        List<Feature> result = new ArrayList<>();
        for (Feature feature : raw == null ? List.<Feature>of() : raw) {
            if (result.size() == MAX_FEATURES) {
                break;
            }
            String name = feature == null ? "" : cut(feature.name(), NAME_LENGTH);
            if (!name.isEmpty() && feature.difficulty() != null) {
                result.add(new Feature(name, cut(feature.description(), DESCRIPTION_LENGTH), feature.difficulty()));
            }
        }
        return List.copyOf(result);
    }

    private static List<Factor> cleanFactors(List<Factor> raw) {
        List<Factor> result = new ArrayList<>();
        for (Factor factor : raw == null ? List.<Factor>of() : raw) {
            if (result.size() == MAX_FACTORS) {
                break;
            }
            String name = factor == null ? "" : cut(factor.name(), NAME_LENGTH);
            if (!name.isEmpty()) {
                result.add(new Factor(name, cut(factor.description(), DESCRIPTION_LENGTH)));
            }
        }
        return List.copyOf(result);
    }

    private static List<String> cleanTags(List<String> raw) {
        Map<String, String> unique = new LinkedHashMap<>();
        for (String tag : raw == null ? List.<String>of() : raw) {
            String value = cut(tag, TAG_LENGTH);
            if (!value.isEmpty() && unique.size() < MAX_TAGS) {
                unique.putIfAbsent(value.toLowerCase(Locale.ROOT), value);
            }
        }
        return List.copyOf(unique.values());
    }

    /** 앞뒤 공백을 지우고 max 글자(코드 포인트)까지 자른다. 이모지 같은 두 칸짜리 문자를 반으로 가르지 않는다. */
    private static String cut(String value, int max) {
        if (value == null) {
            return "";
        }
        String trimmed = value.strip();
        if (trimmed.codePointCount(0, trimmed.length()) <= max) {
            return trimmed;
        }
        return trimmed.substring(0, trimmed.offsetByCodePoints(0, max)).strip();
    }

    private static String emptyToNull(String value) {
        return value.isEmpty() ? null : value;
    }
}
