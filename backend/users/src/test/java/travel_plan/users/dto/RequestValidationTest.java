package travel_plan.users.dto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import travel_plan.users.dto.request.LoginRequest;
import travel_plan.users.dto.request.PaypalEmailRequest;
import travel_plan.users.dto.request.RegisterRequest;

class RequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    private static RegisterRequest validRegister() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("reda");
        request.setEmail("reda@test.com");
        request.setPassword("Passw0rd!");
        request.setConfirmPassword("Passw0rd!");
        request.setLastName("User");
        request.setPhone("555-0100");
        return request;
    }

    private static Set<String> invalidFields(Set<? extends ConstraintViolation<?>> violations) {
        return violations.stream()
                .map(violation -> violation.getPropertyPath().toString())
                .collect(java.util.stream.Collectors.toSet());
    }

    @Test
    void registerRequest_acceptsValidData() {
        assertThat(validator.validate(validRegister())).isEmpty();
    }

    @Test
    void registerRequest_rejectsBlankAndMalformedFields() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername(" ");
        request.setEmail("not-an-email");
        request.setPassword("short");
        request.setConfirmPassword("");
        request.setLastName(" ");
        request.setPhone("");

        assertThat(invalidFields(validator.validate(request)))
                .containsExactlyInAnyOrder(
                        "username", "email", "password", "confirmPassword", "lastName", "phone");
    }

    @Test
    void registerRequest_rejectsTooLongEmail() {
        RegisterRequest request = validRegister();
        request.setEmail("a".repeat(250) + "@t.com");

        assertThat(invalidFields(validator.validate(request))).contains("email");
    }

    @Test
    void loginRequest_acceptsValidData() {
        LoginRequest request = new LoginRequest();
        request.setUsername("reda");
        request.setPassword("Passw0rd!");

        assertThat(validator.validate(request)).isEmpty();
    }

    @Test
    void loginRequest_rejectsMissingAndShortValues() {
        LoginRequest request = new LoginRequest();
        request.setUsername("ab");
        request.setPassword(null);

        assertThat(invalidFields(validator.validate(request)))
                .containsExactlyInAnyOrder("username", "password");
    }

            @Test
            void paypalEmailRequest_acceptsValidAndRejectsInvalidAddresses() {
            assertThat(validator.validate(new PaypalEmailRequest("payout@example.test"))).isEmpty();
            assertThat(invalidFields(validator.validate(new PaypalEmailRequest(" "))))
                .contains("paypalEmail");
            assertThat(invalidFields(validator.validate(new PaypalEmailRequest("not-an-email"))))
                .contains("paypalEmail");
            assertThat(invalidFields(validator.validate(new PaypalEmailRequest("a".repeat(120) + "@test.com"))))
                .contains("paypalEmail");
            }
}