package banking;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * TEST-DRIVEN DEVELOPMENT: new feature "Client Credit Score Check" (Section E)
 *
 * These tests were written BEFORE CreditScoreChecker existed. Each nested class is one
 * Red -> Green -> Refactor cycle, in the order it was done.
 *
 * ---------------------------------------------------------------------------------------------------
 *  TEST PLAN / EXPECTED BEHAVIOUR
 * ---------------------------------------------------------------------------------------------------
 *  R1  A credit score is valid only in the range 300..850 (inclusive).
 *  R2  Rating bands: 300-579 Poor | 580-669 Fair | 670-739 Good | 740-799 Very Good | 800-850 Excellent.
 *      Asking for the rating of an invalid score throws IllegalArgumentException.
 *  R3  A score can be recorded only for an account that exists in AccountService; recording again
 *      replaces the old score. Invalid score / unknown or null account -> IllegalArgumentException.
 *  R4  A client is "approved" when the recorded score is >= 600 (same threshold TransactionProcessor uses).
 *      No score on file -> not approved.
 *  R5  checkTransaction(account, amount) reuses TransactionProcessor.validateTransactionMetrics with the
 *      recorded score: low score (< 600) caps a transaction at 500, Suspended caps it at 100, Closed blocks.
 *      No score on file or unknown account -> false (no credit check means no approval).
 *  R6  handleCreditCheck(account) returns the message shown in the GUI notification box.
 *
 * ---------------------------------------------------------------------------------------------------
 *  RED -> GREEN -> REFACTOR LOG
 * ---------------------------------------------------------------------------------------------------
 *  Cycle 1 (R1)  RED: class did not compile.  GREEN: isValidScore with a range check.
 *  Cycle 2 (R2)  RED: stub returned null.     GREEN: if-chain on the band limits.
 *                REFACTOR: limits moved to named constants (MIN_SCORE, MAX_SCORE, APPROVAL_THRESHOLD).
 *  Cycle 3 (R3)  RED: getScore threw UnsupportedOperationException.  GREEN: Map<String,Integer> + AccountService lookup.
 *  Cycle 4 (R4)  RED: isApproved returned false.  GREEN: hasScore && score >= APPROVAL_THRESHOLD.
 *  Cycle 5 (R5)  RED: checkTransaction returned false.  GREEN: delegate to TransactionProcessor
 *                (REFACTOR: no duplicated business rule, the existing one is reused).
 *  Cycle 6 (R6)  RED: message was null.  GREEN: build the message from the rating.
 *
 *  Stub written first (every test RED against it):
 *  <pre>
 *  class CreditScoreChecker {
 *      static final int MIN_SCORE = 300, MAX_SCORE = 850, APPROVAL_THRESHOLD = 600;
 *      CreditScoreChecker(AccountService service) { }
 *      static boolean isValidScore(int score)                 { return false; }
 *      static String  getRating(int score)                    { return null; }
 *      void    recordScore(String accountNumber, int score)   { }
 *      boolean hasScore(String accountNumber)                 { return false; }
 *      int     getScore(String accountNumber)                 { throw new UnsupportedOperationException(); }
 *      boolean isApproved(String accountNumber)               { return false; }
 *      boolean checkTransaction(String accountNumber, double amount) { return false; }
 *      String  handleCreditCheck(String accountNumber)        { return null; }
 *  }
 *  </pre>
 *  Full implementation: src/main/java/banking/CreditScoreChecker.java
 */
@DisplayName("TDD: Client Credit Score Check")
class CreditScoreTddTest {

    private AccountService service;
    private CreditScoreChecker checker;

    @BeforeEach
    void setUp() {
        service = new AccountService();
        service.addAccount(new Account("VER-1", 2000, "Verified"));
        service.addAccount(new Account("SUS-1", 2000, "Suspended"));
        service.addAccount(new Account("CLS-1", 2000, "Closed"));
        checker = new CreditScoreChecker(service);
    }

    // =====================================================================================
    @Nested
    @DisplayName("Cycle 1 (R1): score range 300..850")
    class Cycle1_ScoreRange {

        @ParameterizedTest(name = "TDD-1.{index} | score {0} is valid")
        @ValueSource(ints = {300, 301, 600, 849, 850})
        void validScores(int score) {
            assertTrue(CreditScoreChecker.isValidScore(score));
        }

        @ParameterizedTest(name = "TDD-1.{index} | score {0} is invalid")
        @ValueSource(ints = {Integer.MIN_VALUE, -1, 0, 299, 851, 1000, Integer.MAX_VALUE})
        void invalidScores(int score) {
            assertFalse(CreditScoreChecker.isValidScore(score));
        }

        @Test
        @DisplayName("TDD-1.c | constants match the spec")
        void constants() {
            assertEquals(300, CreditScoreChecker.MIN_SCORE);
            assertEquals(850, CreditScoreChecker.MAX_SCORE);
            assertEquals(600, CreditScoreChecker.APPROVAL_THRESHOLD);
        }
    }

    // =====================================================================================
    @Nested
    @DisplayName("Cycle 2 (R2): rating bands")
    class Cycle2_Rating {

        @ParameterizedTest(name = "TDD-2 | score {0} -> {1}")
        @CsvSource({
                "300, Poor",      "579, Poor",
                "580, Fair",      "669, Fair",
                "670, Good",      "739, Good",
                "740, Very Good", "799, Very Good",
                "800, Excellent", "850, Excellent"
        })
        void bandBoundaries(int score, String expectedRating) {
            assertEquals(expectedRating, CreditScoreChecker.getRating(score));
        }

        @ParameterizedTest(name = "TDD-2 | rating of invalid score {0} throws")
        @ValueSource(ints = {299, 851, -5})
        void invalidScoreThrows(int score) {
            assertThrows(IllegalArgumentException.class, () -> CreditScoreChecker.getRating(score));
        }
    }

    // =====================================================================================
    @Nested
    @DisplayName("Cycle 3 (R3): record and read a client's score")
    class Cycle3_RecordScore {

        @Test
        @DisplayName("TDD-3.1 | recorded score can be read back")
        void recordAndGet() {
            checker.recordScore("VER-1", 720);
            assertTrue(checker.hasScore("VER-1"));
            assertEquals(720, checker.getScore("VER-1"));
        }

        @Test
        @DisplayName("TDD-3.2 | recording again replaces the old score")
        void overwrite() {
            checker.recordScore("VER-1", 720);
            checker.recordScore("VER-1", 550);
            assertEquals(550, checker.getScore("VER-1"));
        }

        @Test
        @DisplayName("TDD-3.3 | no score on file: hasScore false, getScore throws")
        void noScore() {
            assertFalse(checker.hasScore("VER-1"));
            assertThrows(IllegalStateException.class, () -> checker.getScore("VER-1"));
        }

        @ParameterizedTest(name = "TDD-3.4 | recording invalid score {0} is rejected and nothing is stored")
        @ValueSource(ints = {299, 851})
        void invalidScoreRejected(int score) {
            assertThrows(IllegalArgumentException.class, () -> checker.recordScore("VER-1", score));
            assertFalse(checker.hasScore("VER-1"));
        }

        @Test
        @DisplayName("TDD-3.5 | unknown account is rejected")
        void unknownAccount() {
            assertThrows(IllegalArgumentException.class, () -> checker.recordScore("GHOST", 700));
        }

        @Test
        @DisplayName("TDD-3.6 | null account number is rejected")
        void nullAccount() {
            assertThrows(IllegalArgumentException.class, () -> checker.recordScore(null, 700));
        }

        @Test
        @DisplayName("TDD-3.7 | the checker needs an AccountService")
        void nullServiceRejected() {
            assertThrows(IllegalArgumentException.class, () -> new CreditScoreChecker(null));
        }
    }

    // =====================================================================================
    @Nested
    @DisplayName("Cycle 4 (R4): approval threshold 600")
    class Cycle4_Approval {

        @ParameterizedTest(name = "TDD-4 | score {0} -> approved = {1}")
        @CsvSource({"300, false", "599, false", "600, true", "601, true", "850, true"})
        void threshold(int score, boolean approved) {
            checker.recordScore("VER-1", score);
            assertEquals(approved, checker.isApproved("VER-1"));
        }

        @Test
        @DisplayName("TDD-4.n | no score on file -> not approved")
        void noScoreNotApproved() {
            assertFalse(checker.isApproved("VER-1"));
        }
    }

    // =====================================================================================
    @Nested
    @DisplayName("Cycle 5 (R5): transaction check using the credit score")
    class Cycle5_TransactionCheck {

        @ParameterizedTest(name = "TDD-5 | {0}, score {1}, amount {2} -> {3}")
        @CsvSource({
                // low score caps the amount at 500
                "VER-1, 599, 500,    true",
                "VER-1, 599, 500.01, false",
                // good score: no cap from the credit rule
                "VER-1, 600, 500.01, true",
                "VER-1, 800, 1500,   true",
                // Suspended caps at 100 whatever the score
                "SUS-1, 800, 100,    true",
                "SUS-1, 800, 100.01, false",
                // Closed is always blocked
                "CLS-1, 850, 10,     false",
                // invalid amount
                "VER-1, 700, 0,      false"
        })
        void usesScoreAndStatus(String accountNumber, int score, double amount, boolean expected) {
            checker.recordScore(accountNumber, score);
            assertEquals(expected, checker.checkTransaction(accountNumber, amount));
        }

        @Test
        @DisplayName("TDD-5.n | no score on file -> transaction not approved")
        void noScore() {
            assertFalse(checker.checkTransaction("VER-1", 10));
        }

        @Test
        @DisplayName("TDD-5.u | unknown account -> false")
        void unknownAccount() {
            assertFalse(checker.checkTransaction("GHOST", 10));
        }

        @Test
        @DisplayName("TDD-5.s | the check follows a status change (Verified -> Suspended)")
        void followsStateChange() {
            checker.recordScore("VER-1", 700);
            assertTrue(checker.checkTransaction("VER-1", 300));
            service.findAccount("VER-1").updateStatus("Violation");
            assertFalse(checker.checkTransaction("VER-1", 300));
        }

        @Test
        @DisplayName("TDD-5.r | the check never changes the balance")
        void readOnly() {
            checker.recordScore("VER-1", 700);
            checker.checkTransaction("VER-1", 300);
            assertEquals(2000, service.findAccount("VER-1").getBalance(), 1e-9);
        }
    }

    // =====================================================================================
    @Nested
    @DisplayName("Cycle 6 (R6): GUI notification message")
    class Cycle6_Message {

        @Test
        @DisplayName("TDD-6.1 | approved client")
        void passed() {
            checker.recordScore("VER-1", 720);
            assertEquals("Credit check passed: Good (720)", checker.handleCreditCheck("VER-1"));
        }

        @Test
        @DisplayName("TDD-6.2 | client below the threshold")
        void failed() {
            checker.recordScore("VER-1", 550);
            assertEquals("Credit check failed: Poor (550)", checker.handleCreditCheck("VER-1"));
        }

        @Test
        @DisplayName("TDD-6.3 | threshold value 600 passes and is rated Fair")
        void thresholdMessage() {
            checker.recordScore("VER-1", 600);
            assertEquals("Credit check passed: Fair (600)", checker.handleCreditCheck("VER-1"));
        }

        @Test
        @DisplayName("TDD-6.4 | no score on file")
        void noScore() {
            assertEquals("Credit check failed: No credit score on file", checker.handleCreditCheck("VER-1"));
        }

        @Test
        @DisplayName("TDD-6.5 | unknown account")
        void unknownAccount() {
            assertEquals("Credit check failed: Account not found", checker.handleCreditCheck("GHOST"));
        }
    }
}
