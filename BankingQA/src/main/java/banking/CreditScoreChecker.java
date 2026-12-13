package banking;

import java.util.HashMap;
import java.util.Map;

/**
 * New feature built with TDD: "Client Credit Score Check".
 * Tests: src/test/java/banking/CreditScoreTddTest.java (written first; the stub is shown there).
 */
class CreditScoreChecker {

    static final int MIN_SCORE = 300;
    static final int MAX_SCORE = 850;
    static final int APPROVAL_THRESHOLD = 600;

    private final AccountService accountService;
    private final Map<String, Integer> scores = new HashMap<>();

    CreditScoreChecker(AccountService accountService) {
        if (accountService == null) {
            throw new IllegalArgumentException("AccountService is required");
        }
        this.accountService = accountService;
    }

    static boolean isValidScore(int score) {
        return score >= MIN_SCORE && score <= MAX_SCORE;
    }

    static String getRating(int score) {
        if (!isValidScore(score)) {
            throw new IllegalArgumentException("Credit score must be between " + MIN_SCORE + " and " + MAX_SCORE);
        }
        if (score < 580) return "Poor";
        if (score < 670) return "Fair";
        if (score < 740) return "Good";
        if (score < 800) return "Very Good";
        return "Excellent";
    }

    void recordScore(String accountNumber, int score) {
        if (!isValidScore(score)) {
            throw new IllegalArgumentException("Credit score must be between " + MIN_SCORE + " and " + MAX_SCORE);
        }
        if (accountNumber == null || accountService.findAccount(accountNumber) == null) {
            throw new IllegalArgumentException("Account not found: " + accountNumber);
        }
        scores.put(accountNumber, score);
    }

    boolean hasScore(String accountNumber) {
        return scores.containsKey(accountNumber);
    }

    int getScore(String accountNumber) {
        Integer score = scores.get(accountNumber);
        if (score == null) {
            throw new IllegalStateException("No credit score on file for " + accountNumber);
        }
        return score;
    }

    boolean isApproved(String accountNumber) {
        return hasScore(accountNumber) && getScore(accountNumber) >= APPROVAL_THRESHOLD;
    }

    /** Reuses the existing business rule in TransactionProcessor with the client's recorded score. */
    boolean checkTransaction(String accountNumber, double amount) {
        Account account = accountService.findAccount(accountNumber);
        if (account == null || !hasScore(accountNumber)) {
            return false;
        }
        return TransactionProcessor.validateTransactionMetrics(
                amount, account.getBalance(), account.getStatus(), getScore(accountNumber));
    }

    /** Message for the GUI notification box. */
    String handleCreditCheck(String accountNumber) {
        if (accountService.findAccount(accountNumber) == null) {
            return "Credit check failed: Account not found";
        }
        if (!hasScore(accountNumber)) {
            return "Credit check failed: No credit score on file";
        }
        int score = getScore(accountNumber);
        String result = isApproved(accountNumber) ? "passed" : "failed";
        return "Credit check " + result + ": " + getRating(score) + " (" + score + ")";
    }
}
