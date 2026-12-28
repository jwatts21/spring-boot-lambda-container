package poc.loans;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LoanPolicyTest {
  @Test
  void calculatesTheMonthlyPayment() {
    assertThat(LoanPolicy.monthlyPayment(new BigDecimal("10000"), 12)).isEqualByComparingTo("869.88");
  }

  @Test
  void addsTheNewPaymentToTheExistingDebt() {
    assertThat(LoanPolicy.debtToIncome(new BigDecimal("5000"), new BigDecimal("500"), new BigDecimal("1000")))
        .isEqualByComparingTo("0.30");
  }

  @ParameterizedTest
  @CsvSource({
    "0.3600, APPROVED", "0.3601, MANUAL_REVIEW", "0.4300, MANUAL_REVIEW", "0.4301, DECLINED"
  })
  void decidesAtEachLimit(BigDecimal debtToIncome, LoanPolicy.Decision expected) {
    assertThat(LoanPolicy.decide(debtToIncome)).isEqualTo(expected);
  }
}
