package com.playtomic.tests.wallet.api;

import com.playtomic.tests.wallet.service.StripeAmountTooSmallException;
import com.playtomic.tests.wallet.service.StripeServiceException;
import com.playtomic.tests.wallet.service.WalletNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.net.URI;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(WalletNotFoundException.class)
    public ProblemDetail handleWalletNotFound(WalletNotFoundException ex) {
        log.warn("Wallet not found: walletId={}", ex.getWalletId());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problem.setTitle("Wallet Not Found");
        problem.setType(URI.create("https://api.wallet.local/errors/wallet-not-found"));
        return problem;
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ProblemDetail handleInvalidUuid(MethodArgumentTypeMismatchException ex) {
        log.warn("Invalid request parameter '{}': value='{}'", ex.getName(), ex.getValue());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST,
                "Invalid parameter '" + ex.getName() + "': expected a valid UUID"
        );
        problem.setTitle("Bad Request");
        problem.setType(URI.create("https://api.wallet.local/errors/invalid-parameter"));
        return problem;
    }

    @ExceptionHandler(StripeAmountTooSmallException.class)
    public ProblemDetail handleAmountTooSmall(StripeAmountTooSmallException ex) {
        log.warn("Stripe rejected amount as too small: {}", ex.getMessage());
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problem.setTitle("Amount Too Small");
        problem.setType(URI.create("https://api.wallet.local/errors/amount-too-small"));
        return problem;
    }

    @ExceptionHandler(StripeServiceException.class)
    public ProblemDetail handleStripeError(StripeServiceException ex) {
        log.error("Unexpected Stripe gateway error", ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_GATEWAY,
                "Payment provider error"
        );
        problem.setTitle("Payment Gateway Error");
        problem.setType(URI.create("https://api.wallet.local/errors/payment-gateway-error"));
        return problem;
    }

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        log.error("Unhandled error while processing request", ex);
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal server error"
        );
        problem.setTitle("Internal Server Error");
        problem.setType(URI.create("https://api.wallet.local/errors/internal-server-error"));
        return problem;
    }
}