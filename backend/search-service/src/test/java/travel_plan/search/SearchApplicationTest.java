package travel_plan.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SearchApplicationTest {

    @Test
    void applicationClassIsLoadable() {
        assertThat(SearchApplication.class).isNotNull();
    }
}
