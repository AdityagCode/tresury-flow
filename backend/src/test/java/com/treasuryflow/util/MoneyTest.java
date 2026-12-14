package com.treasuryflow.util;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class MoneyTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
            "0, 0.00",
            "5, 5.00",
            "999.5, 999.50",
            "1000, '1,000.00'",
            "100000, '1,00,000.00'",
            "2500000, '25,00,000.00'",
            "123456789.129, '12,34,56,789.13'",
            "-200000, '-2,00,000.00'"
    })
    void usesIndianGrouping(String amount, String expected) {
        assertThat(Money.format(new BigDecimal(amount))).isEqualTo(expected);
    }
}
