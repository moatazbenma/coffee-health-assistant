package com.coffee.recommendation;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/** The ML call has one total budget: connect + read timeout together never exceed app.ml.timeout-ms. */
class MlClientTimeoutTest {

    @Test
    void defaultBudgetOfTwoSecondsIsSplitIntoConnect500AndRead1500() {
        assertThat(MlClient.connectTimeoutMs(2000)).isEqualTo(500);
        assertThat(MlClient.readTimeoutMs(2000)).isEqualTo(1500);
    }

    @Test
    void smallBudgetUsesAQuarterForConnecting() {
        assertThat(MlClient.connectTimeoutMs(1000)).isEqualTo(250);
        assertThat(MlClient.readTimeoutMs(1000)).isEqualTo(750);
    }
}
