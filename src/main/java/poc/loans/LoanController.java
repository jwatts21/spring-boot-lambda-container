package poc.loans;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class LoanController {
  record LoanApplication(
      @NotNull @Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 2) BigDecimal amount,
      @NotNull @Min(6) @Max(360) Integer termMonths,
      @NotNull @Positive @DecimalMax("1000000") @Digits(integer = 7, fraction = 2) BigDecimal monthlyIncome,
      @NotNull @PositiveOrZero @DecimalMax("1000000") @Digits(integer = 7, fraction = 2) BigDecimal monthlyDebt) {}

  record LoanResult(
      LoanPolicy.Decision decision,
      BigDecimal monthlyPayment,
      BigDecimal debtToIncome,
      int requestsServedByThisCopy) {}

  // Each Lambda copy has its own memory, so each copy counts only its own requests.
  private final AtomicInteger requestsServed = new AtomicInteger();

  @PostMapping("/loan-applications")
  LoanResult apply(@Valid @RequestBody LoanApplication application) {
    BigDecimal payment = LoanPolicy.monthlyPayment(application.amount(), application.termMonths());
    BigDecimal debtToIncome =
        LoanPolicy.debtToIncome(application.monthlyIncome(), application.monthlyDebt(), payment);
    return new LoanResult(
        LoanPolicy.decide(debtToIncome), payment, debtToIncome, requestsServed.incrementAndGet());
  }
}
