package com.smartstudy.common;

import static org.assertj.core.api.Assertions.assertThat;

import com.smartstudy.common.jdbc.SqlBuilder;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SqlBuilderTest {

    @Test
    void skipsNullFiltersAndBindsValues() {
        SqlBuilder q = new SqlBuilder("SELECT * FROM questions WHERE 1=1")
                .andAlways("owner_user_id = :userId", "userId", "u1")
                .and("subject_id = :subjectId", "subjectId", null)
                .and("marks = :marks", "marks", 5)
                .orderBy(null, Set.of("marks"), "created_at DESC")
                .page(2, 20);
        assertThat(q.sql()).isEqualTo("SELECT * FROM questions WHERE 1=1 AND owner_user_id = :userId AND marks = :marks"
                + " ORDER BY created_at DESC LIMIT :limit OFFSET :offset");
        assertThat(q.params().getValue("offset")).isEqualTo(40L);
        assertThat(q.params().hasValue("subjectId")).isFalse();
    }

    @Test
    void unknownSortColumnsCannotInjectSql() {
        SqlBuilder q = new SqlBuilder("SELECT * FROM t WHERE 1=1")
                .orderBy("created_at; DROP TABLE users--,desc", Set.of("created_at"), "id ASC");
        assertThat(q.sql()).endsWith("ORDER BY id ASC").doesNotContain("DROP");
    }

    @Test
    void allowedSortColumnWithDirection() {
        assertThat(new SqlBuilder("SELECT 1 WHERE 1=1").orderBy("marks,desc", Set.of("marks"), "id").sql())
                .endsWith("ORDER BY marks DESC");
    }

    @Test
    void countSqlWrapsFiltersWithoutPaging() {
        SqlBuilder q = new SqlBuilder("SELECT * FROM t WHERE 1=1").and("a = :a", "a", 1).page(0, 10);
        assertThat(q.countSql()).isEqualTo("SELECT count(*) FROM (SELECT * FROM t WHERE 1=1 AND a = :a) AS counted");
    }
}
