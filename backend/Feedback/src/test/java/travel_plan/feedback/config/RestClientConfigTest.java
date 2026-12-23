package travel_plan.feedback.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class RestClientConfigTest {

    @Test
    void restClientBuilderReturnsBuilder() {
        var config = new RestClientConfig();
        var builder = config.restClientBuilder();
        assertThat(builder).isNotNull();
    }

    @Test
    void clockReturnsSystemUtc() {
        var config = new RestClientConfig();
        var clock = config.clock();
        assertThat(clock).isNotNull();
        assertThat(clock.getZone()).isEqualTo(ZoneOffset.UTC);
    }
}
