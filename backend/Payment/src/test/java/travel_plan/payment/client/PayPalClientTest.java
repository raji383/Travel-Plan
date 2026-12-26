package travel_plan.payment.client;

import travel_plan.payment.config.PayPalProperties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import travel_plan.payment.model.enums.PaymentMethod;

class PayPalClientTest {

    @Test
    void obtainsTokenOnceAndUsesItForCreateCaptureAndRefund() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://paypal.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PayPalClient client = new PayPalClient(builder.build(),
                new PayPalProperties("https://paypal.test", "client", "secret", "https://paypal.test/checkoutnow"));

        server.expect(requestTo("https://paypal.test/v1/oauth2/token"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("""
                        {"access_token":"access-token","expires_in":3600}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://paypal.test/v2/checkout/orders"))
                .andExpect(header("Authorization", "Bearer access-token"))
                .andExpect(header("PayPal-Request-Id", "order-key"))
                .andExpect(jsonPath("$.payment_source.paypal.experience_context.landing_page").value("LOGIN"))
                .andRespond(withSuccess("""
                        {"id":"order-1","status":"CREATED","links":[{"href":"https://paypal.test/approve","rel":"approve","method":"GET"}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://paypal.test/v2/checkout/orders/order-1/capture"))
                .andExpect(header("Authorization", "Bearer access-token"))
                .andRespond(withSuccess("""
                        {"id":"order-1","status":"COMPLETED","purchase_units":[{"payments":{"captures":[{"id":"capture-1","status":"COMPLETED","amount":{"currency_code":"USD","value":"10.00"}}]}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://paypal.test/v2/checkout/orders/order-1"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer access-token"))
                .andRespond(withSuccess("""
                        {"id":"order-1","status":"COMPLETED","purchase_units":[{"payments":{"captures":[{"id":"capture-1","status":"COMPLETED","amount":{"currency_code":"USD","value":"10.00"}}]}}]}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://paypal.test/v2/payments/captures/capture-1/refund"))
                .andExpect(header("Authorization", "Bearer access-token"))
                .andRespond(withSuccess("""
                        {"id":"refund-1","status":"COMPLETED"}
                        """, MediaType.APPLICATION_JSON));

        var order = client.createOrder(new BigDecimal("10.00"), "USD", "payment-1",
                "Travel Plan subscription", "order-key", PaymentMethod.PAYPAL,
                "https://travel.test/checkout/return", "https://travel.test/checkout/cancel");
        var capture = client.captureOrder(order.id(), "capture-key");
        var orderDetails = client.getOrder(order.id());
        var refund = client.refundCapture("capture-1", new BigDecimal("10.00"), "USD", "refund-key");

        assertThat(client.getAccessToken()).isEqualTo("access-token");
        assertThat(order.id()).isEqualTo("order-1");
        assertThat(order.links().get(0).rel()).isEqualTo("approve");
        assertThat(capture.purchaseUnits().get(0).payments().captures().get(0).id()).isEqualTo("capture-1");
        assertThat(orderDetails.purchaseUnits().get(0).payments().captures().get(0).id()).isEqualTo("capture-1");
        assertThat(refund.id()).isEqualTo("refund-1");
        server.verify();
    }

    @Test
    void createsPayoutAndReadsItsDetails() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://paypal.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PayPalClient client = new PayPalClient(builder.build(),
                new PayPalProperties("https://paypal.test", "client", "secret", "https://paypal.test/checkoutnow"));

        server.expect(requestTo("https://paypal.test/v1/oauth2/token"))
                .andRespond(withSuccess("""
                        {"access_token":"access-token","expires_in":3600}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://paypal.test/v1/payments/payouts"))
                .andExpect(header("Authorization", "Bearer access-token"))
                .andExpect(header("PayPal-Request-Id", "batch-request-1"))
                .andExpect(jsonPath("$.sender_batch_header.sender_batch_id").value("batch-request-1"))
                .andExpect(jsonPath("$.items[0].receiver").value("manager@example.test"))
                .andExpect(jsonPath("$.items[0].amount.value").value("90.00"))
                .andRespond(withSuccess("""
                        {"batch_header":{"payout_batch_id":"batch-1","batch_status":"PENDING"}}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://paypal.test/v1/payments/payouts/batch-1"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer access-token"))
                .andRespond(withSuccess("""
                        {"batch_header":{"payout_batch_id":"batch-1","batch_status":"SUCCESS"},
                         "items":[{"payout_item_id":"item-1","transaction_status":"SUCCESS",
                                    "payout_item":{"sender_item_id":"earning-1"}}]}
                        """, MediaType.APPLICATION_JSON));

        var payout = client.createPayout("batch-request-1", "manager@example.test",
                new BigDecimal("90.00"), "USD", "item-1");
        var details = client.getPayoutBatch(payout.batchHeader().payoutBatchId());

        assertThat(payout.batchHeader().payoutBatchId()).isEqualTo("batch-1");
        assertThat(details.batchHeader().batchStatus()).isEqualTo("SUCCESS");
        assertThat(details.items().get(0).transactionStatus()).isEqualTo("SUCCESS");
        assertThat(details.items().get(0).payoutItem().senderItemId()).isEqualTo("earning-1");
        server.verify();
    }

    @Test
    void rejectsPayoutResponsesWithoutABatchHeader() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://paypal.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PayPalClient client = new PayPalClient(builder.build(),
                new PayPalProperties("https://paypal.test", "client", "secret", "https://paypal.test/checkoutnow"));

        server.expect(requestTo("https://paypal.test/v1/oauth2/token"))
                .andRespond(withSuccess("""
                        {"access_token":"access-token","expires_in":3600}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://paypal.test/v1/payments/payouts"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.createPayout("batch-request-1", "manager@example.test",
                new BigDecimal("90.00"), "USD", "item-1"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("invalid payout response");
        server.verify();
    }

    @Test
    void createsCardOrderWithGuestBillingCheckout() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://paypal.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PayPalClient client = new PayPalClient(builder.build(),
                new PayPalProperties("https://paypal.test", "client", "secret", "https://paypal.test/checkoutnow"));

        server.expect(requestTo("https://paypal.test/v1/oauth2/token"))
                .andRespond(withSuccess("""
                        {"access_token":"access-token","expires_in":3600}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://paypal.test/v2/checkout/orders"))
                .andExpect(jsonPath("$.payment_source.paypal.experience_context.landing_page").value("BILLING"))
                .andExpect(jsonPath("$.payment_source.paypal.experience_context.user_action").value("PAY_NOW"))
                .andRespond(withSuccess("""
                        {"id":"card-order","status":"CREATED","links":[]}
                        """, MediaType.APPLICATION_JSON));

        var order = client.createOrder(new BigDecimal("10.00"), "USD", "payment-card",
                "Travel Plan subscription", "card-order-key", PaymentMethod.CARD,
                "https://travel.test/checkout/return", "https://travel.test/checkout/cancel");

        assertThat(order.id()).isEqualTo("card-order");
        server.verify();
    }

    @Test
    void rejectsExpiredOrIncompleteOAuthResponses() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://paypal.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PayPalClient client = new PayPalClient(builder.build(),
                new PayPalProperties("https://paypal.test", "client", "secret", "https://paypal.test/checkoutnow"));
        server.expect(requestTo("https://paypal.test/v1/oauth2/token"))
                .andRespond(withSuccess("""
                        {"access_token":"access-token","expires_in":0}
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(client::getAccessToken)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("invalid token response");
        server.verify();
    }

    @Test
    void rejectsPayPalResponsesWithoutAnOrderId() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://paypal.test");
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        PayPalClient client = new PayPalClient(builder.build(),
                new PayPalProperties("https://paypal.test", "client", "secret", "https://paypal.test/checkoutnow"));
        server.expect(requestTo("https://paypal.test/v1/oauth2/token"))
                .andRespond(withSuccess("""
                        {"access_token":"access-token","expires_in":3600}
                        """, MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://paypal.test/v2/checkout/orders"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.createOrder(new BigDecimal("10.00"), "USD",
                "payment-1", "description", "order-key", PaymentMethod.PAYPAL,
                "https://travel.test/checkout/return", "https://travel.test/checkout/cancel"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("invalid order response");
        server.verify();
    }
}
