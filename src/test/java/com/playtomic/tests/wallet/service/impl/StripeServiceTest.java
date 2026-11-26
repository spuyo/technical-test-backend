package com.playtomic.tests.wallet.service.impl;

import com.playtomic.tests.wallet.service.Payment;
import com.playtomic.tests.wallet.service.StripeAmountTooSmallException;
import com.playtomic.tests.wallet.service.StripeRestTemplateResponseErrorHandler;
import com.playtomic.tests.wallet.service.StripeService;
import com.playtomic.tests.wallet.service.StripeServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.math.BigDecimal;
import java.net.URI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * I am using a mock server in order to avoid using a real RestTemplate call
 */

class StripeServiceTest {

    private final URI chargesUri = URI.create("http://localhost:8080/charges");
    private final URI refundsUri = URI.create("http://localhost:8080/refunds");

    private MockRestServiceServer mockServer;
    private StripeService stripeService;

    @BeforeEach
    void setUp() {
        RestTemplate rt = new RestTemplate();
        rt.setErrorHandler(new StripeRestTemplateResponseErrorHandler());
        mockServer = MockRestServiceServer.bindTo(rt).build();
        RestTemplateBuilder builder = Mockito.mock(RestTemplateBuilder.class);
        when(builder.errorHandler(any())).thenReturn(builder);
        when(builder.build()).thenReturn(rt);
        stripeService = new StripeService(chargesUri, refundsUri, builder);
    }

    @Test
    public void test_exception() {
        mockServer.expect(requestTo(chargesUri))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY));

        assertThrows(StripeAmountTooSmallException.class, () ->
                stripeService.charge("4242 4242 4242 4242", new BigDecimal("5"))
        );

        mockServer.verify();
    }

    @Test
    public void test_ok() throws StripeServiceException {
        mockServer.expect(requestTo(chargesUri))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"id\":\"pay_12345\"}", MediaType.APPLICATION_JSON));

        Payment payment = stripeService.charge("4242 4242 4242 4242", new BigDecimal("15"));

        assertNotNull(payment);
        assertEquals("pay_12345", payment.getId());
        mockServer.verify();
    }
}