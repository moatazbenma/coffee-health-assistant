package com.coffee.payment;

import com.coffee.auth.CurrentUser;
import com.coffee.payment.PaymentDtos.PaymentDto;
import com.coffee.payment.PaymentDtos.SimulateRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** CUSTOMER only (see SecurityConfig). Always the logged-in customer's own payments. */
@RestController
@RequestMapping("/api/payments")
public class PaymentController {

    private final PaymentService paymentService;
    private final PaymentProvider paymentProvider;
    private final CurrentUser currentUser;

    public PaymentController(PaymentService paymentService, PaymentProvider paymentProvider, CurrentUser currentUser) {
        this.paymentService = paymentService;
        this.paymentProvider = paymentProvider;
        this.currentUser = currentUser;
    }

    /** The payment page polls this every 2 seconds. */
    @GetMapping("/{id}")
    public PaymentDto get(@PathVariable long id) {
        return paymentService.getOwn(currentUser.id(), id);
    }

    /**
     * Asks the mock provider to pay (or fail). The provider calls our webhook over HTTP, like a real one.
     * The three steps are separate transactions on purpose: the webhook runs in another request and must
     * be able to update the payment while this request waits.
     */
    @PostMapping("/{id}/simulate")
    public ResponseEntity<PaymentDto> simulate(@PathVariable long id, @Valid @RequestBody SimulateRequest request) {
        long userId = currentUser.id();
        Payment payment = paymentService.requirePendingOwn(userId, id);
        paymentProvider.simulate(payment.getReference(), payment.getAmountIdr(), request.outcome().name());
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(paymentService.getOwn(userId, id));
    }
}
