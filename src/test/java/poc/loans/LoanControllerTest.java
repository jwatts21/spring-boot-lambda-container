package poc.loans;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LoanController.class)
class LoanControllerTest {
  @Autowired MockMvc mvc;

  @Test
  void returnsADecision() throws Exception {
    mvc.perform(post("/loan-applications").contentType(MediaType.APPLICATION_JSON).content("""
            {"amount": 10000, "termMonths": 12, "monthlyIncome": 6000, "monthlyDebt": 500}"""))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.decision").value("APPROVED"))
        .andExpect(jsonPath("$.monthlyPayment").value(869.88));
  }

  @ParameterizedTest
  @ValueSource(strings = {
    "{}",
    "not json",
    "{\"amount\": -1, \"termMonths\": 12, \"monthlyIncome\": 6000, \"monthlyDebt\": 500}",
    "{\"amount\": 10000, \"termMonths\": 12, \"monthlyIncome\": 0, \"monthlyDebt\": 500}",
    // A tiny number with a huge scale passes the range limits but is very slow to add.
    "{\"amount\": 1e-100000000, \"termMonths\": 12, \"monthlyIncome\": 6000, \"monthlyDebt\": 500}",
    "{\"amount\": 10000, \"termMonths\": 12, \"monthlyIncome\": 1e-100000000, \"monthlyDebt\": 500}",
    "{\"amount\": 10000, \"termMonths\": 12, \"monthlyIncome\": 6000, \"monthlyDebt\": 1e-100000000}"
  })
  void rejectsABadApplication(String body) throws Exception {
    mvc.perform(post("/loan-applications").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest());
  }
}
