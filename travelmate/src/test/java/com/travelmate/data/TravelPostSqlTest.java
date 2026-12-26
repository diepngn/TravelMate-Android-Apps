package com.travelmate.data;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

class TravelPostSqlTest {

    private static final Path DB_SQL = Path.of("../database/schema/travelmate_db.sql");
    private static final List<String> DEMO_DESTINATION_SLUGS = List.of(
            "da-lat",
            "nha-trang",
            "hoi-an",
            "da-nang",
            "sa-pa",
            "phu-quoc"
    );
    private static final List<String> REQUIRED_ALIAS_TEST_SLUGS = List.of(
            "da-lat",
            "nha-trang",
            "da-nang",
            "hoi-an",
            "sa-pa",
            "lao-cai",
            "ha-giang",
            "ninh-binh",
            "ha-noi",
            "phu-quoc",
            "ho-chi-minh",
            "can-tho",
            "quang-ninh",
            "yen-bai",
            "son-la"
    );

    @Test
    void travelPostsInitContainsAtLeastTwoVisiblePostsForEachDemoDestination() throws IOException {
        String travelPostsInsert = travelPostsInsertBlocks();

        for (String slug : DEMO_DESTINATION_SLUGS) {
            assertThat(countLiteral(travelPostsInsert, "'" + slug + "'"))
                    .as("destination_slug %s should have at least 2 default posts", slug)
                    .isGreaterThanOrEqualTo(2);
        }

        assertThat(countLiteral(travelPostsInsert, "'VISIBLE'"))
                .as("all demo travel posts should be visible to users")
                .isGreaterThanOrEqualTo(12);
    }

    @Test
    void travelPostsInitCoversAllDestinationAliasTestCases() throws IOException {
        String travelPostsInsert = travelPostsInsertBlocks();

        for (String slug : REQUIRED_ALIAS_TEST_SLUGS) {
            assertThat(countLiteral(travelPostsInsert, "'" + slug + "'"))
                    .as("destination_slug %s should have default travel suggestions", slug)
                    .isGreaterThanOrEqualTo(1);
        }
    }

    @Test
    void travelPostSchemaStoresDestinationNameAndSlug() throws IOException {
        String lower = Files.readString(DB_SQL).toLowerCase(Locale.ROOT);

        assertThat(lower).contains("create table `travel_posts`");
        assertThat(lower).contains("`destination_name` varchar(100)");
        assertThat(lower).contains("`destination_slug` varchar(120)");
        assertThat(lower).contains("unique key `uk_tp_source_url` (`source_url`)");
        assertThat(lower).contains("insert into `travel_posts`");
    }

    @Test
    void travelPostSourceUrlsAreRealExternalUrls() throws IOException {
        String travelPostsInsert = travelPostsInsertBlocks();
        Matcher matcher = Pattern.compile("'Vietnam\\.travel',\\s*'(https://[^']+)'").matcher(travelPostsInsert);
        int sourceUrlCount = 0;

        while (matcher.find()) {
            String sourceUrl = matcher.group(1);
            sourceUrlCount++;
            assertThat(sourceUrl).startsWith("https://vietnam.travel/");
            assertThat(sourceUrl)
                    .doesNotContain("localhost")
                    .doesNotContain("javascript:")
                    .doesNotEndWith("#");
        }

        assertThat(sourceUrlCount)
                .as("each default travel post should have a real source_url")
                .isGreaterThanOrEqualTo(20);
        assertThat(travelPostsInsert)
                .doesNotContain("'#'")
                .doesNotContain("javascript:void(0)")
                .doesNotContain("localhost");
    }

    @Test
    void sqlAddsAccommodationDataForTravelPostOnlyDestinations() throws IOException {
        String sql = Files.readString(DB_SQL);

        assertThat(sql).contains("Sapa Cloud Valley Hotel");
        assertThat(sql).contains("Sunset Pearl Resort Phú Quốc");
        assertThat(sql).contains("Azerai Cần Thơ Resort");
    }

    private static String travelPostsInsertBlocks() throws IOException {
        String sql = Files.readString(DB_SQL);
        Matcher matcher = Pattern.compile("(?m)^\\s*INSERT INTO `?travel_posts`?[\\s\\S]*?\\);\\s*$").matcher(sql);
        StringBuilder blocks = new StringBuilder();
        while (matcher.find()) {
            blocks.append(matcher.group()).append('\n');
        }
        assertThat(blocks)
                .as("travel_posts insert blocks should exist")
                .isNotEmpty();
        return blocks.toString();
    }

    private static int countLiteral(String source, String literal) {
        int count = 0;
        int index = 0;
        while ((index = source.indexOf(literal, index)) >= 0) {
            count++;
            index += literal.length();
        }
        return count;
    }
}
