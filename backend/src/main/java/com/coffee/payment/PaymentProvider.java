package com.coffee.payment;

/** A payment provider. This project has only one, the simulated {@link MockQrisProvider}. */
public interface PaymentProvider {

    /** The text shown as a QR code. */
    String createQrPayload(String reference, long amountIdr);

    /** Asks the provider to finish the payment with outcome "PAID" or "FAILED". It answers through the webhook. */
    void simulate(String reference, long amountIdr, String outcome);
}
