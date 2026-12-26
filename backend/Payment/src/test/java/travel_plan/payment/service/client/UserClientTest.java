package travel_plan.payment.service.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Optional;
import java.util.UUID;

import feign.FeignException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import travel_plan.payment.dto.feignclient.UserPaypalEmailResponse;

@ExtendWith(MockitoExtension.class)
class UserClientTest {

    private static final UUID MANAGER_ID = UUID.fromString("48d5b972-6d51-4e8d-a397-c560ef05ea8f");

    @Mock
    private UserServiceFeignClient client;

    @Test
    void returnsTrimmedPaypalEmailForManager() {
        when(client.getPaypalEmail(MANAGER_ID))
                .thenReturn(new UserPaypalEmailResponse(MANAGER_ID, " manager@example.test "));

        assertThat(new UserClient(client).getPaypalEmail(MANAGER_ID.toString()))
                .contains("manager@example.test");
        verify(client).getPaypalEmail(MANAGER_ID);
    }

    @Test
    void skipsInvalidManagersAndMissingEmails() {
        UserClient userClient = new UserClient(client);

        assertThat(userClient.getPaypalEmail("not-a-uuid")).isEmpty();
        when(client.getPaypalEmail(MANAGER_ID)).thenReturn(null);
        assertThat(userClient.getPaypalEmail(MANAGER_ID.toString())).isEqualTo(Optional.empty());
        when(client.getPaypalEmail(MANAGER_ID))
                .thenReturn(new UserPaypalEmailResponse(MANAGER_ID, " "));
        assertThat(userClient.getPaypalEmail(MANAGER_ID.toString())).isEmpty();
    }

    @Test
    void treatsMissingManagerAsUnavailableForPayout() {
        when(client.getPaypalEmail(MANAGER_ID)).thenThrow(mock(FeignException.NotFound.class));

        assertThat(new UserClient(client).getPaypalEmail(MANAGER_ID.toString())).isEmpty();
    }
}