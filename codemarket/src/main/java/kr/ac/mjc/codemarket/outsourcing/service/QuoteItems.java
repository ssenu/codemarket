package kr.ac.mjc.codemarket.outsourcing.service;

import java.util.List;
import kr.ac.mjc.codemarket.outsourcing.model.QuoteMilestone;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** quote.milestones JSON 컬럼과 마일스톤 목록 사이의 변환(스펙 5.1 "JSON 컬럼은 서비스에서 변환"). 날짜는 "2026-11-30" 문자열이다. */
@Component
public class QuoteItems {

    private static final TypeReference<List<QuoteMilestone>> LIST = new TypeReference<>() {
    };

    private final JsonMapper jsonMapper;

    public QuoteItems(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public List<QuoteMilestone> read(String json) {
        return jsonMapper.readValue(json, LIST);
    }

    public String write(List<QuoteMilestone> items) {
        return jsonMapper.writeValueAsString(items);
    }
}
