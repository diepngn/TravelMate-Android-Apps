package com.travelmate.data;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

class TravelDestinationSqlTest {

    private static final Path DB_SQL = Path.of("../database/schema/travelmate_db.sql");
    private static final List<String> REQUIRED_SLUGS = List.of(
            "da-lat",
            "nha-trang",
            "da-nang",
            "hoi-an",
            "sa-pa",
            "ha-giang",
            "ninh-binh",
            "ha-noi",
            "phu-quoc",
            "ho-chi-minh",
            "can-tho",
            "quang-ninh",
            "yen-bai",
            "son-la",
            "lao-cai"
    );

    @Test
    void sqlCreatesAndInitializesHomepageDestinations() throws IOException {
        String sql = Files.readString(DB_SQL);
        String lower = sql.toLowerCase(Locale.ROOT);

        assertThat(lower).contains("create table `travel_destinations`");
        assertThat(lower).contains("`slug` varchar(120)");
        assertThat(lower).contains("unique key `slug` (`slug`)");
        assertThat(lower).contains("insert into `travel_destinations`");

        for (String slug : REQUIRED_SLUGS) {
            assertThat(sql)
                    .as("destination slug %s should be initialized for homepage demo", slug)
                    .contains("'" + slug + "'");
        }
    }
}
