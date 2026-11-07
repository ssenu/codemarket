package kr.ac.mjc.codemarket.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import kr.ac.mjc.codemarket.support.IntegrationTestBase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** 실제 MySQL에 만들어진 테이블을 확인한다. */
class SchemaTest extends IntegrationTestBase {

    @Autowired
    private JdbcTemplate jdbc;

    private String columnType(String table, String column) {
        return jdbc.queryForObject("""
                SELECT DATA_TYPE FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = ? AND COLUMN_NAME = ?
                """, String.class, table, column);
    }

    @Test
    void coreTablesExist() {
        List<String> tables = jdbc.queryForList("SHOW TABLES", String.class);
        assertThat(tables).contains(
                "users", "seller_profile", "email_token", "stored_file", "notification",
                "product", "license_tier", "product_version", "orders", "license", "payment",
                "issue", "issue_comment", "ai_estimate",
                "outsourcing_request", "proposal", "chat_room", "message", "quote", "contract", "milestone", "delivery",
                "seller_tech_stack", "product_screenshot", "product_os", "product_tech_stack");
    }

    @Test
    void enumColumnsAreVarcharSoNewValuesNeedNoMigration() {
        List<Map<String, Object>> enums = jdbc.queryForList("""
                SELECT TABLE_NAME, COLUMN_NAME FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE() AND DATA_TYPE = 'enum'
                """);
        assertThat(enums).isEmpty();
    }

    @Test
    void jsonAndLongTextColumnsHaveTheRightType() {
        assertThat(columnType("quote", "milestones")).isEqualTo("json");
        assertThat(columnType("ai_estimate", "result")).isEqualTo("json");
        assertThat(columnType("product", "description")).isEqualTo("mediumtext");
        assertThat(columnType("issue", "body")).isEqualTo("text");
        assertThat(columnType("message", "body")).isEqualTo("text");
    }

    @Test
    void moneyColumnsAreBigint() {
        assertThat(columnType("orders", "amount")).isEqualTo("bigint");
        assertThat(columnType("contract", "total")).isEqualTo("bigint");
        assertThat(columnType("milestone", "amount")).isEqualTo("bigint");
    }

    @Test
    void lookupIndexesExist() {
        List<String> columns = jdbc.queryForList("""
                SELECT COLUMN_NAME FROM information_schema.STATISTICS
                WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'message' AND SEQ_IN_INDEX = 2
                """, String.class);
        assertThat(columns).contains("id");
    }

    @Test
    void paymentHasAtMostOneRowPerOrderAndPerContract() {
        for (String column : List.of("order_id", "contract_id")) {
            Integer unique = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM information_schema.STATISTICS s
                    WHERE s.TABLE_SCHEMA = DATABASE() AND s.TABLE_NAME = 'payment' AND s.NON_UNIQUE = 0
                      AND s.COLUMN_NAME = ? AND s.SEQ_IN_INDEX = 1
                      AND (SELECT COUNT(*) FROM information_schema.STATISTICS x
                           WHERE x.TABLE_SCHEMA = s.TABLE_SCHEMA AND x.TABLE_NAME = s.TABLE_NAME
                             AND x.INDEX_NAME = s.INDEX_NAME) = 1
                    """, Integer.class, column);
            assertThat(unique).as(column).isEqualTo(1);
        }
    }
}
