package banking;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("White-box tests (statement / branch / condition / path)")
class WhiteBoxTest {
    private static final double EPS = 1e-9;

    @Nested
    @DisplayName("Account.deposit()")
    class DepositCoverage {
        @Test
        @DisplayName("WB-D1 | P1 | C1=T: Closed account -> false, balance unchanged")
        void closedAccountTakesTrueBranch() {
            Account acc = new Account("A1", 100, "Closed");
            assertFalse(acc.deposit(50));
            assertEquals(100, acc.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-D2 | P2 | C1=F, C2=T: amount = 0 -> false")
        void zeroAmountTakesTrueBranchThroughSecondCondition() {
            Account acc = new Account("A1", 100, "Verified");
            assertFalse(acc.deposit(0));
            assertEquals(100, acc.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-D3 | P2 | C1=F, C2=T: negative amount -> false")
        void negativeAmountTakesTrueBranch() {
            Account acc = new Account("A1", 100, "Verified");
            assertFalse(acc.deposit(-10));
            assertEquals(100, acc.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-D4 | P3 | C1=F, C2=F: valid deposit -> true, balance += amount")
        void validDepositTakesFalseBranch() {
            Account acc = new Account("A1", 100, "Verified");
            assertTrue(acc.deposit(50));
            assertEquals(150, acc.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-D5 | MC/DC: C1 alone flips the outcome (Closed vs Verified, same amount)")
        void mcdcFirstCondition() {
            assertFalse(new Account("A", 0, "Closed").deposit(10));
            assertTrue(new Account("A", 0, "Verified").deposit(10));
        }

        @Test
        @DisplayName("WB-D6 | MC/DC: C2 alone flips the outcome (amount 0 vs 10, same status)")
        void mcdcSecondCondition() {
            assertFalse(new Account("A", 0, "Verified").deposit(0));
            assertTrue(new Account("A", 0, "Verified").deposit(10));
        }

        @Test
        @DisplayName("WB-BUG1 | null status -> NullPointerException at C1")
        void nullStatusThrows() {
            Account acc = new Account("A1", 100, null);
            assertThrows(NullPointerException.class, () -> acc.deposit(50));
        }
    }

    @Nested
    @DisplayName("Account.withdraw()")
    class WithdrawCoverage {
        @Test
        @DisplayName("WB-W1 | P1 | C1=T: Closed account -> false")
        void closed() {
            Account acc = new Account("A1", 100, "Closed");
            assertFalse(acc.withdraw(50));
            assertEquals(100, acc.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-W2 | P2 | C1=F, C2=T: Suspended account -> false")
        void suspended() {
            Account acc = new Account("A1", 100, "Suspended");
            assertFalse(acc.withdraw(50));
            assertEquals(100, acc.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-W3 | P3 | C1=F, C2=F, C3=T: negative amount -> false")
        void negativeAmount() {
            Account acc = new Account("A1", 100, "Verified");
            assertFalse(acc.withdraw(-50));
            assertEquals(100, acc.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-W4 | P3 | C3=T at its boundary: amount = 0 -> false")
        void zeroAmount() {
            Account acc = new Account("A1", 100, "Verified");
            assertFalse(acc.withdraw(0));
            assertEquals(100, acc.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-W5 | P4 | C4=T: amount > balance (overdraft) -> false")
        void overdraft() {
            Account acc = new Account("A1", 100, "Verified");
            assertFalse(acc.withdraw(150));
            assertEquals(100, acc.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-W6 | P5 | C4=F: valid withdrawal -> true, balance -= amount")
        void success() {
            Account acc = new Account("A1", 100, "Verified");
            assertTrue(acc.withdraw(40));
            assertEquals(60, acc.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-W7 | P5 | C4=F at its boundary: amount == balance -> true, balance 0")
        void exactBalance() {
            Account acc = new Account("A1", 100, "Verified");
            assertTrue(acc.withdraw(100));
            assertEquals(0, acc.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-BUG1 | null status -> NullPointerException at C1")
        void nullStatusThrows() {
            Account acc = new Account("A1", 100, null);
            assertThrows(NullPointerException.class, () -> acc.withdraw(50));
        }
    }

    @Nested
    @DisplayName("Account.transfer()")
    class TransferCoverage {
        private static final double LIMIT = 1000.0;

        @ParameterizedTest(name = "{0}")
        @CsvSource({
                "'WB-T1 | P1 | C1=T: source Closed',         Closed,    100, Verified",
                "'WB-T2 | P2 | C2=T: source Suspended',      Suspended, 100, Verified",
                "'WB-T3 | P3 | C3=T: amount <= 0',            Verified,  0,   Verified",
                "'WB-T4 | P4 | C4=T: amount > limit',         Verified,  1500, Verified",
                "'WB-T5 | P5 | C5=T: amount > balance',       Verified,  600, Verified",
                "'WB-T7 | P7 | C7=T: target Closed',          Verified,  100, Closed"
        })
        void rejectedPaths(String id, String sourceStatus, double amount, String targetStatus) {
            Account source = new Account("S", 500, sourceStatus);
            Account target = new Account("T", 0, targetStatus);
            assertFalse(source.transfer(target, amount, LIMIT));
            assertEquals(500, source.getBalance(), EPS);
            assertEquals(0, target.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-T4b | P4 | C4=T with amount <= balance: only the limit rejects it")
        void limitRejectsEvenWhenFundsAreEnough() {
            Account source = new Account("S", 5000, "Verified");
            Account target = new Account("T", 0, "Verified");
            assertFalse(source.transfer(target, 1000.01, LIMIT));
            assertEquals(5000, source.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-T6 | P6 | C6=T: target == null -> false")
        void nullTarget() {
            Account source = new Account("S", 500, "Verified");
            assertFalse(source.transfer(null, 100, LIMIT));
            assertEquals(500, source.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-T8 | P8 | all conditions F: success, money moves source -> target")
        void success() {
            Account source = new Account("S", 500, "Verified");
            Account target = new Account("T", 50, "Verified");
            assertTrue(source.transfer(target, 200, LIMIT));
            assertEquals(300, source.getBalance(), EPS);
            assertEquals(250, target.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-T9 | P8 | boundaries amount == limit and amount == balance are accepted")
        void boundariesAccepted() {
            Account source = new Account("S", 1000, "Verified");
            Account target = new Account("T", 0, "Verified");
            assertTrue(source.transfer(target, 1000, LIMIT));
            assertEquals(0, source.getBalance(), EPS);
            assertEquals(1000, target.getBalance(), EPS);
        }
    }

    @Nested
    @DisplayName("Account.updateStatus()")
    class UpdateStatusCoverage {
        @ParameterizedTest(name = "{0}: {1} --{2}--> {3}")
        @CsvSource({
                "WB-S1 Verify/if-T,       Unverified, Verify,      Verified",
                "WB-S2 Verify/if-F,       Suspended,  Verify,      Suspended",
                "WB-S3 Violation/if-T,    Verified,   Violation,   Suspended",
                "WB-S4 Violation/if-F,    Unverified, Violation,   Unverified",
                "WB-S5 AdminAction,       Verified,   AdminAction, Closed",
                "WB-S6 Appeal/if-T,       Suspended,  Appeal,      Verified",
                "WB-S7 Appeal/if-F,       Closed,     Appeal,      Closed",
                "WB-S8 default,           Verified,   Unknown,     Verified"
        })
        void everySwitchBranch(String id, String from, String trigger, String expected) {
            Account acc = new Account("A1", 0, from);
            acc.updateStatus(trigger);
            assertEquals(expected, acc.getStatus());
        }

        @Test
        @DisplayName("WB-BUG2 | updateStatus(null) -> NullPointerException (switch on null String)")
        void nullTriggerThrows() {
            Account acc = new Account("A1", 0, "Verified");
            assertThrows(NullPointerException.class, () -> acc.updateStatus(null));
        }

        @Test
        @DisplayName("WB-S9 | getters and setStatus are executed (statement coverage)")
        void accessors() {
            Account acc = new Account("ACC-9", 10, "Verified");
            acc.setStatus("Suspended");
            assertEquals("Suspended", acc.getStatus());
            assertEquals("ACC-9", acc.getAccountNumber());
            assertEquals(10, acc.getBalance(), EPS);
        }
    }

    @Nested
    @DisplayName("AccountService")
    class AccountServiceCoverage {
        private AccountService service;

        @BeforeEach
        void setUp() {
            service = new AccountService();
        }

        @Test
        @DisplayName("WB-L1 | loop 0 iterations: empty list -> null")
        void zeroIterations() {
            assertNull(service.findAccount("A1"));
        }

        @Test
        @DisplayName("WB-L2 | loop 1 iteration, if-T: single account found")
        void oneIterationHit() {
            Account a = new Account("A1", 0, "Verified");
            service.addAccount(a);
            assertSame(a, service.findAccount("A1"));
        }

        @Test
        @DisplayName("WB-L3 | loop 1 iteration, if-F: single account, no match -> null")
        void oneIterationMiss() {
            service.addAccount(new Account("A1", 0, "Verified"));
            assertNull(service.findAccount("ZZZ"));
        }

        @Test
        @DisplayName("WB-L4 | loop many iterations: hit first, middle and last")
        void manyIterationsHit() {
            Account a = new Account("A1", 0, "Verified");
            Account b = new Account("A2", 0, "Verified");
            Account c = new Account("A3", 0, "Verified");
            service.addAccount(a);
            service.addAccount(b);
            service.addAccount(c);
            assertSame(a, service.findAccount("A1"));
            assertSame(b, service.findAccount("A2"));
            assertSame(c, service.findAccount("A3"));
        }

        @Test
        @DisplayName("WB-L5 | loop many iterations, never matches -> null")
        void manyIterationsMiss() {
            service.addAccount(new Account("A1", 0, "Verified"));
            service.addAccount(new Account("A2", 0, "Verified"));
            service.addAccount(new Account("A3", 0, "Verified"));
            assertNull(service.findAccount("A4"));
        }

        @Test
        @DisplayName("WB-BUG3 | stored account with null number -> NullPointerException in findAccount")
        void nullAccountNumberInListThrows() {
            service.addAccount(new Account(null, 0, "Verified"));
            assertThrows(NullPointerException.class, () -> service.findAccount("A1"));
        }

        @Test
        @DisplayName("WB-AS1 | processDeposit: acc == null branch -> false")
        void processDepositUnknownAccount() {
            assertFalse(service.processDeposit("NOPE", 50));
        }

        @Test
        @DisplayName("WB-AS2 | processDeposit: acc found branch -> delegates to deposit()")
        void processDepositFound() {
            Account a = new Account("A1", 100, "Verified");
            service.addAccount(a);
            assertTrue(service.processDeposit("A1", 50));
            assertEquals(150, a.getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-AS3 | processWithdrawal: acc == null branch -> false")
        void processWithdrawalUnknownAccount() {
            assertFalse(service.processWithdrawal("NOPE", 50));
        }

        @Test
        @DisplayName("WB-AS4 | processWithdrawal: acc found branch -> delegates to withdraw()")
        void processWithdrawalFound() {
            Account a = new Account("A1", 100, "Verified");
            service.addAccount(a);
            assertTrue(service.processWithdrawal("A1", 30));
            assertEquals(70, a.getBalance(), EPS);
        }
    }

    @Nested
    @DisplayName("ClientController")
    class ClientControllerCoverage {
        private AccountService service;
        private ClientController controller;

        @BeforeEach
        void setUp() {
            service = new AccountService();
            service.addAccount(new Account("SRC", 500, "Verified"));
            service.addAccount(new Account("DST", 0, "Verified"));
            controller = new ClientController(service);
        }

        @Test
        @DisplayName("WB-C1 | handleDeposit if-T: success message")
        void depositSuccess() {
            assertEquals("Deposit successful", controller.handleDeposit("SRC", 10));
        }

        @Test
        @DisplayName("WB-C2 | handleDeposit if-F: failure message")
        void depositFailure() {
            assertEquals("Deposit failed: Invalid amount or account closed", controller.handleDeposit("SRC", -1));
        }

        @Test
        @DisplayName("WB-C3 | handleWithdrawal if-T: success message")
        void withdrawalSuccess() {
            assertEquals("Withdrawal successful", controller.handleWithdrawal("SRC", 10));
        }

        @Test
        @DisplayName("WB-C4 | handleWithdrawal if-F: failure message")
        void withdrawalFailure() {
            assertEquals("Withdrawal failed: Insufficient funds, suspended/closed account, or invalid amount",
                    controller.handleWithdrawal("SRC", 9999));
        }

        @Test
        @DisplayName("WB-C5 | handleTransfer: source == null (C1=T) -> not found")
        void transferSourceMissing() {
            assertEquals("Transfer failed: Account not found", controller.handleTransfer("NOPE", "DST", 10));
        }

        @Test
        @DisplayName("WB-C6 | handleTransfer: source ok, target == null (C1=F, C2=T) -> not found")
        void transferTargetMissing() {
            assertEquals("Transfer failed: Account not found", controller.handleTransfer("SRC", "NOPE", 10));
        }

        @Test
        @DisplayName("WB-C7 | handleTransfer: both found, transfer succeeds")
        void transferSuccess() {
            assertEquals("Transfer successful", controller.handleTransfer("SRC", "DST", 100));
            assertEquals(400, service.findAccount("SRC").getBalance(), EPS);
            assertEquals(100, service.findAccount("DST").getBalance(), EPS);
        }

        @Test
        @DisplayName("WB-C8 | handleTransfer: both found, transfer rejected -> message shows the limit")
        void transferFailure() {
            assertEquals("Transfer failed: Check status, balance, or transfer limit ($1000.0)",
                    controller.handleTransfer("SRC", "DST", 1000.01));
        }
    }

    @Nested
    @DisplayName("TransactionProcessor.validateTransactionMetrics()")
    class TransactionProcessorCoverage {
        @ParameterizedTest(name = "{0} -> {5}")
        @CsvSource({
                "'WB-TP1 | P1 | A=T: Closed',                             50,     1000,   Closed,    700,   false",
                "'WB-TP2 | P2 | B=T: amount = 0',                          0,      1000,   Verified,  700,   false",
                "'WB-TP3 | P2 | B=T: amount < 0',                          -5,     1000,   Verified,  700,   false",
                "'WB-TP4 | P3 | C=T, D=T: Suspended and amount > 100',     150,    1000,   Suspended, 700,   false",
                "'WB-TP5 | P4 | C=T, D=F, E=T, F=F: Suspended, low score', 50,     1000,   Suspended, 500,   true",
                "'WB-TP6 | P5 | C=F, E=T, F=T: low score, amount > 500',   600,    1000,   Verified,  550,   false",
                "'WB-TP7 | P6 | C=F, E=T, F=F: low score, amount <= 500',  200,    1000,   Verified,  550,   true",
                "'WB-TP8 | P7 | C=F, E=F: good score, large amount',       900,    1000,   Verified,  750,   true",
                "'WB-TP9 | P8 | C=T, D=F, E=F: Suspended, good score',     100,    1000,   Suspended, 650,   true"
        })
        void allFeasiblePaths(String id, double amount, double balance, String status, int score, boolean expected) {
            assertEquals(expected, TransactionProcessor.validateTransactionMetrics(amount, balance, status, score));
        }

        @ParameterizedTest(name = "{0} -> {5}")
        @CsvSource({
                "'WB-MC1 | N3 C=T, D=T -> rejected',         150, 0, Suspended, 700, false",
                "'WB-MC2 | N3 C=F, D=T -> passes N3 (C decides)', 150, 0, Verified,  700, true",
                "'WB-MC3 | N3 C=T, D=F -> passes N3 (D decides)', 100, 0, Suspended, 700, true",
                "'WB-MC4 | N4 E=T, F=T -> rejected',         501, 0, Verified,  599, false",
                "'WB-MC5 | N4 E=F, F=T -> passes N4 (E decides)', 501, 0, Verified,  600, true",
                "'WB-MC6 | N4 E=T, F=F -> passes N4 (F decides)', 500, 0, Verified,  599, true"
        })
        void conditionAndMcdcCoverage(String id, double amount, double balance, String status, int score, boolean expected) {
            assertEquals(expected, TransactionProcessor.validateTransactionMetrics(amount, balance, status, score));
        }

        @Test
        @DisplayName("WB-TP10 | balance parameter is unused: same result for any balance")
        void balanceIsNeverRead() {
            boolean withMoney = TransactionProcessor.validateTransactionMetrics(300, 1_000_000, "Verified", 700);
            boolean broke = TransactionProcessor.validateTransactionMetrics(300, 0, "Verified", 700);
            assertEquals(withMoney, broke);
            assertTrue(broke, "an amount larger than the balance is still 'valid' because balance is never checked");
        }

        @Test
        @DisplayName("WB-TP11 | static utility class can be instantiated (default constructor line)")
        void defaultConstructor() {
            assertNotNull(new TransactionProcessor());
        }
    }
}
