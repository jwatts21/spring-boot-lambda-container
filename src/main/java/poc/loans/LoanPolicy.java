package poc.loans;

import static java.math.MathContext.DECIMAL64;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The bank's lending rule. The rate and the limits are invented for the demo. */
final class LoanPolicy {
  enum Decision { APPROVED, MANUAL_REVIEW, DECLINED }

  private static final BigDecimal MONTHLY_RATE = new BigDecimal("0.08").divide(new BigDecimal(12), DECIMAL64);
  private static final BigDecimal APPROVE_UP_TO = new BigDecimal("0.36");
  private static final BigDecimal REVIEW_UP_TO = new BigDecimal("0.43");

  private LoanPolicy() {}

  /** Standard fixed-rate loan formula: amount * r * (1+r)^n / ((1+r)^n - 1). */
  static BigDecimal monthlyPayment(BigDecimal amount, int termMonths) {
    BigDecimal growth = BigDecimal.ONE.add(MONTHLY_RATE).pow(termMonths, DECIMAL64);
    return amount.multiply(MONTHLY_RATE).multiply(growth)
        .divide(growth.subtract(BigDecimal.ONE), 2, RoundingMode.HALF_UP);
  }

  /** The share of monthly income that goes to debt, including the new loan. */
  static BigDecimal debtToIncome(BigDecimal monthlyIncome, BigDecimal monthlyDebt, BigDecimal newPayment) {
    return monthlyDebt.add(newPayment).divide(monthlyIncome, 4, RoundingMode.HALF_UP);
  }

  static Decision decide(BigDecimal debtToIncome) {
    if (debtToIncome.compareTo(APPROVE_UP_TO) <= 0) return Decision.APPROVED;
    if (debtToIncome.compareTo(REVIEW_UP_TO) <= 0) return Decision.MANUAL_REVIEW;
    return Decision.DECLINED;
  }
}
