package banking;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * MUTATION TESTING: Account.deposit() / withdraw() / transfer()
 * (follows Lecture 5, "AI based and Mutation Testing", and Tasks 1-4 of the project description)
 *
 * Process from the lecture (slide 18):
 *   1. start with the original program      -> banking.Account
 *   2. generate mutants                     -> M1..M16 below, one small change each
 *   3. run the test suite on every mutant   -> runSuite()
 *   4. record killed / survived             -> Task3 dynamic tests + printed kill table
 *   5. calculate the mutation score         -> Task4
 *   6. analyse survivors, 7. improve suite  -> "weak" suite (64.29%) vs final suite (100%)
 *
 * How it works: the test cases (T01..T14) are written once against a small interface
 * {@link Acct}. They run against the REAL banking.Account (original program) and against
 * 16 mutant copies of Account; each mutant overrides exactly one method with one small change.
 *
 * ---------------------------------------------------------------------------------------------------
 *  TASK 2: MUTANTS   (operator names from lecture slides 19-20)
 * ---------------------------------------------------------------------------------------------------
 *  ID   Operator                         Original statement                  Mutated statement                   Defect it represents
 *  M1   Relational operator replacement  amount <= 0          (deposit)      amount < 0                          zero deposit accepted
 *  M2   Statement / condition deletion   status.equals("Closed") || ...      (Closed check removed)              deposit into Closed account
 *  M3   Arithmetic operator replacement  balance += amount                   balance -= amount                   deposit takes money out
 *  M4   Relational operator replacement  amount > balance     (withdraw)     amount >= balance                   can't withdraw the full balance
 *  M5   Statement / condition deletion   ... || Suspended || ...             (Suspended check removed)           Suspended account can withdraw
 *  M6   Arithmetic operator replacement  balance -= amount                   balance += amount                   withdraw adds money
 *  M7   Logical operator replacement     Closed || amount <= 0  (deposit)    Closed && amount <= 0               negative deposits / Closed deposits accepted
 *  M8   Conditional negation             if (amount > balance)               if (!(amount > balance))            valid withdrawals rejected, overdrafts accepted
 *  M9   Constant replacement             amount <= 0          (deposit)      amount <= 1                         small deposits (0 < x <= 1) rejected
 *  M10  Return value modification        return true;         (deposit)      return false;                       success reported as failure
 *  M11  Statement deletion               balance -= amount;   (withdraw)     (deleted)                           withdraw doesn't change the balance
 *  M12  Statement / condition deletion   ... || amount <= 0   (withdraw)     (amount check removed)              negative withdrawal increases balance
 *  M13  Relational operator replacement  amount > transferLimit             amount >= transferLimit             transfer of exactly the limit rejected
 *  M14  Statement deletion               targetAccount.deposit(amount);      (deleted)                           transferred money disappears
 *  M15  EQUIVALENT (condition reorder)   Closed || amount <= 0  (deposit)    amount <= 0 || Closed               none, same result for every valid input
 *  M16  EQUIVALENT (algebraic rewrite)   amount > balance     (withdraw)     balance - amount < 0                none, same result for every double
 *
 *  Why M15 is equivalent: || is commutative for side-effect-free operands. Both operands only
 *    read state, so swapping them gives the same boolean for every amount and every status the
 *    spec allows (Unverified / Verified / Suspended / Closed). (The only difference is status == null,
 *    which the spec doesn't allow: the original throws an NPE and M15 returns false when amount <= 0.)
 *  Why M16 is equivalent: IEEE-754 subtraction is exactly rounded and has gradual underflow, so
 *    for finite doubles  b - a < 0  holds exactly when  a > b; NaN and infinities give the same
 *    answer on both sides too (checked by the random-input test in Task 4).
 *
 * ---------------------------------------------------------------------------------------------------
 *  TASK 3: KILL TABLE  (printed in full by Task3.killTable(); summary here)
 * ---------------------------------------------------------------------------------------------------
 *  Mutant  Killing test input                         Original result        Mutant result          Outcome
 *  M1      deposit(0), Verified, balance 100          false, balance 100     true,  balance 100     Killed (T03)
 *  M2      deposit(50), Closed, balance 100           false, balance 100     true,  balance 150     Killed (T07)
 *  M3      deposit(50), Verified, balance 100         true,  balance 150     true,  balance 50      Killed (T01)
 *  M4      withdraw(100), Verified, balance 100       true,  balance 0       false, balance 100     Killed (T09)
 *  M5      withdraw(50), Suspended, balance 100       false, balance 100     true,  balance 50      Killed (T06)
 *  M6      withdraw(30), Verified, balance 100        true,  balance 70      true,  balance 130     Killed (T02)
 *  M7      deposit(-50), Verified, balance 100        false, balance 100     true,  balance 50      Killed (T03,T04,T07)
 *  M8      withdraw(30), Verified, balance 100        true,  balance 70      false, balance 100     Killed (T02,...)
 *  M9      deposit(0.01), Verified, balance 100       true,  balance 100.01  false, balance 100     Killed (T13)
 *  M10     deposit(50), Verified, balance 100         true,  balance 150     false, balance 150     Killed (T01,...)
 *  M11     withdraw(30), Verified, balance 100        true,  balance 70      true,  balance 100     Killed (T02,...)
 *  M12     withdraw(-50), Verified, balance 100       false, balance 100     true,  balance 150     Killed (T14)
 *  M13     transfer(1000), limit 1000, balance 2000   true                   false                  Killed (T11)
 *  M14     transfer(200), Verified -> Verified        true,  target 200      true,  target 0        Killed (T10)
 *  M15     (all tests)                                same                   same                   Equivalent
 *  M16     (all tests)                                same                   same                   Equivalent
 *
 * ---------------------------------------------------------------------------------------------------
 *  TASK 4: MUTATION SCORE = 100 * Killed / (Total - Equivalent)
 * ---------------------------------------------------------------------------------------------------
 *  Weak suite (initial Task-1-style suite without boundary tests): 9 / (16 - 2) = 64.29 %
 *      survivors M1, M4, M9, M12, M13: all boundary / missing-input faults (lecture slide 22:
 *      "the test suite does not adequately test the equality boundary")
 *  Final suite (boundary tests T03, T09, T11, T13, T14 added):    14 / (16 - 2) = 100 %
 */
@DisplayName("Mutation testing (Tasks 1-4)")
class MutationTest {

    private static final double EPS = 1e-9;
    private static final double LIMIT = 1000.0;

    // =====================================================================================
    //  The common interface the test cases are written against
    // =====================================================================================
    interface Acct {
        boolean deposit(double amount);
        boolean withdraw(double amount);
        boolean transfer(Acct target, double amount, double limit);
        double getBalance();
        String getStatus();
    }

    @FunctionalInterface
    interface AccountFactory {
        Acct create(double balance, String status);
    }

    /** Original program: wraps the REAL banking.Account, no copy. */
    static final class Original implements Acct {
        final Account real;

        Original(double balance, String status) {
            real = new Account("ACC", balance, status);
        }

        public boolean deposit(double amount) { return real.deposit(amount); }
        public boolean withdraw(double amount) { return real.withdraw(amount); }
        public boolean transfer(Acct target, double amount, double limit) {
            return real.transfer(target == null ? null : ((Original) target).real, amount, limit);
        }
        public double getBalance() { return real.getBalance(); }
        public String getStatus() { return real.getStatus(); }
    }

    /**
     * Line-for-line copy of Account.deposit/withdraw/transfer. A mutant is a subclass that
     * overrides ONE method and changes ONE thing in it.
     */
    static class AccountCopy implements Acct {
        protected double balance;
        protected String status;

        AccountCopy(double balance, String status) {
            this.balance = balance;
            this.status = status;
        }

        public boolean deposit(double amount) {
            if (status.equals("Closed") || amount <= 0) {
                return false;
            }
            balance += amount;
            return true;
        }

        public boolean withdraw(double amount) {
            if (status.equals("Closed") || status.equals("Suspended") || amount <= 0) {
                return false;
            }
            if (amount > balance) {
                return false;
            }
            balance -= amount;
            return true;
        }

        public boolean transfer(Acct targetAccount, double amount, double transferLimit) {
            if (status.equals("Closed") || status.equals("Suspended")) {
                return false;
            }
            if (amount <= 0 || amount > transferLimit || amount > balance) {
                return false;
            }
            if (targetAccount == null || targetAccount.getStatus().equals("Closed")) {
                return false;
            }
            this.balance -= amount;
            targetAccount.deposit(amount);
            return true;
        }

        public double getBalance() { return balance; }
        public String getStatus() { return status; }
    }

    // =====================================================================================
    //  TASK 2: the mutants
    // =====================================================================================
    record Mutant(String id, String operator, String original, String mutated, String defect,
                  boolean equivalent, String probeInput, Function<AccountFactory, String> probe,
                  AccountFactory factory) {
        @Override
        public String toString() { return id + " (" + operator + ")"; }
    }

    static final List<Mutant> MUTANTS = List.of(
            new Mutant("M1", "Relational operator replacement", "amount <= 0", "amount < 0",
                    "zero deposit accepted", false,
                    "deposit(0), Verified, bal 100", f -> dep(f, 100, "Verified", 0),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean deposit(double amount) {
                            if (status.equals("Closed") || amount < 0) return false;          // <-- mutated
                            balance += amount;
                            return true;
                        }
                    }),
            new Mutant("M2", "Condition deletion", "status.equals(\"Closed\") || amount <= 0", "amount <= 0",
                    "deposit into a Closed account", false,
                    "deposit(50), Closed, bal 100", f -> dep(f, 100, "Closed", 50),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean deposit(double amount) {
                            if (amount <= 0) return false;                                     // <-- mutated
                            balance += amount;
                            return true;
                        }
                    }),
            new Mutant("M3", "Arithmetic operator replacement", "balance += amount", "balance -= amount",
                    "deposit takes money out", false,
                    "deposit(50), Verified, bal 100", f -> dep(f, 100, "Verified", 50),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean deposit(double amount) {
                            if (status.equals("Closed") || amount <= 0) return false;
                            balance -= amount;                                                 // <-- mutated
                            return true;
                        }
                    }),
            new Mutant("M4", "Relational operator replacement", "amount > balance", "amount >= balance",
                    "cannot withdraw the full balance", false,
                    "withdraw(100), Verified, bal 100", f -> wd(f, 100, "Verified", 100),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean withdraw(double amount) {
                            if (status.equals("Closed") || status.equals("Suspended") || amount <= 0) return false;
                            if (amount >= balance) return false;                               // <-- mutated
                            balance -= amount;
                            return true;
                        }
                    }),
            new Mutant("M5", "Condition deletion", "Closed || Suspended || amount <= 0", "Closed || amount <= 0",
                    "Suspended account can withdraw", false,
                    "withdraw(50), Suspended, bal 100", f -> wd(f, 100, "Suspended", 50),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean withdraw(double amount) {
                            if (status.equals("Closed") || amount <= 0) return false;          // <-- mutated
                            if (amount > balance) return false;
                            balance -= amount;
                            return true;
                        }
                    }),
            new Mutant("M6", "Arithmetic operator replacement", "balance -= amount", "balance += amount",
                    "withdraw adds money", false,
                    "withdraw(30), Verified, bal 100", f -> wd(f, 100, "Verified", 30),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean withdraw(double amount) {
                            if (status.equals("Closed") || status.equals("Suspended") || amount <= 0) return false;
                            if (amount > balance) return false;
                            balance += amount;                                                 // <-- mutated
                            return true;
                        }
                    }),
            new Mutant("M7", "Logical operator replacement", "Closed || amount <= 0", "Closed && amount <= 0",
                    "negative deposits and deposits into Closed accounts accepted", false,
                    "deposit(-50), Verified, bal 100", f -> dep(f, 100, "Verified", -50),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean deposit(double amount) {
                            if (status.equals("Closed") && amount <= 0) return false;          // <-- mutated
                            balance += amount;
                            return true;
                        }
                    }),
            new Mutant("M8", "Conditional negation", "if (amount > balance)", "if (!(amount > balance))",
                    "valid withdrawals rejected, overdrafts accepted", false,
                    "withdraw(30), Verified, bal 100", f -> wd(f, 100, "Verified", 30),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean withdraw(double amount) {
                            if (status.equals("Closed") || status.equals("Suspended") || amount <= 0) return false;
                            if (!(amount > balance)) return false;                             // <-- mutated
                            balance -= amount;
                            return true;
                        }
                    }),
            new Mutant("M9", "Constant replacement", "amount <= 0", "amount <= 1",
                    "deposits between 0 and 1 rejected", false,
                    "deposit(0.01), Verified, bal 100", f -> dep(f, 100, "Verified", 0.01),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean deposit(double amount) {
                            if (status.equals("Closed") || amount <= 1) return false;          // <-- mutated
                            balance += amount;
                            return true;
                        }
                    }),
            new Mutant("M10", "Return value modification", "return true;", "return false;",
                    "successful deposit reported as failure", false,
                    "deposit(50), Verified, bal 100", f -> dep(f, 100, "Verified", 50),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean deposit(double amount) {
                            if (status.equals("Closed") || amount <= 0) return false;
                            balance += amount;
                            return false;                                                      // <-- mutated
                        }
                    }),
            new Mutant("M11", "Statement deletion", "balance -= amount;", "(deleted)",
                    "withdraw does not change the balance", false,
                    "withdraw(30), Verified, bal 100", f -> wd(f, 100, "Verified", 30),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean withdraw(double amount) {
                            if (status.equals("Closed") || status.equals("Suspended") || amount <= 0) return false;
                            if (amount > balance) return false;
                            // balance -= amount;                                              // <-- mutated
                            return true;
                        }
                    }),
            new Mutant("M12", "Condition deletion", "Closed || Suspended || amount <= 0", "Closed || Suspended",
                    "negative withdrawal increases the balance", false,
                    "withdraw(-50), Verified, bal 100", f -> wd(f, 100, "Verified", -50),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean withdraw(double amount) {
                            if (status.equals("Closed") || status.equals("Suspended")) return false; // <-- mutated
                            if (amount > balance) return false;
                            balance -= amount;
                            return true;
                        }
                    }),
            new Mutant("M13", "Relational operator replacement", "amount > transferLimit", "amount >= transferLimit",
                    "transfer of exactly the limit rejected", false,
                    "transfer(1000), limit 1000, bal 2000", f -> tr(f, 2000, 1000),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean transfer(Acct target, double amount, double transferLimit) {
                            if (status.equals("Closed") || status.equals("Suspended")) return false;
                            if (amount <= 0 || amount >= transferLimit || amount > balance) return false; // <-- mutated
                            if (target == null || target.getStatus().equals("Closed")) return false;
                            this.balance -= amount;
                            target.deposit(amount);
                            return true;
                        }
                    }),
            new Mutant("M14", "Statement deletion", "targetAccount.deposit(amount);", "(deleted)",
                    "transferred money disappears", false,
                    "transfer(200), bal 500 -> target 0", f -> tr(f, 500, 200),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean transfer(Acct target, double amount, double transferLimit) {
                            if (status.equals("Closed") || status.equals("Suspended")) return false;
                            if (amount <= 0 || amount > transferLimit || amount > balance) return false;
                            if (target == null || target.getStatus().equals("Closed")) return false;
                            this.balance -= amount;
                            // target.deposit(amount);                                         // <-- mutated
                            return true;
                        }
                    }),
            new Mutant("M15", "EQUIVALENT: operand reorder", "Closed || amount <= 0", "amount <= 0 || Closed",
                    "none (|| is commutative for side-effect-free operands)", true,
                    "deposit(0), Closed, bal 100", f -> dep(f, 100, "Closed", 0),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean deposit(double amount) {
                            if (amount <= 0 || status.equals("Closed")) return false;          // <-- mutated
                            balance += amount;
                            return true;
                        }
                    }),
            new Mutant("M16", "EQUIVALENT: algebraic rewrite", "amount > balance", "balance - amount < 0",
                    "none (same truth value for every double)", true,
                    "withdraw(100), Verified, bal 100", f -> wd(f, 100, "Verified", 100),
                    (b, s) -> new AccountCopy(b, s) {
                        @Override public boolean withdraw(double amount) {
                            if (status.equals("Closed") || status.equals("Suspended") || amount <= 0) return false;
                            if (balance - amount < 0) return false;                            // <-- mutated
                            balance -= amount;
                            return true;
                        }
                    })
    );

    // Probe helpers used to fill the "original result / mutant result" columns of the Task 3 table
    private static String dep(AccountFactory f, double bal, String status, double amount) {
        Acct a = f.create(bal, status);
        return a.deposit(amount) + ", balance " + a.getBalance();
    }

    private static String wd(AccountFactory f, double bal, String status, double amount) {
        Acct a = f.create(bal, status);
        return a.withdraw(amount) + ", balance " + a.getBalance();
    }

    private static String tr(AccountFactory f, double bal, double amount) {
        Acct src = f.create(bal, "Verified");
        Acct dst = f.create(0, "Verified");
        return src.transfer(dst, amount, LIMIT) + ", source " + src.getBalance() + ", target " + dst.getBalance();
    }

    // =====================================================================================
    //  TASK 1: the test suite, written once and run on any AccountFactory
    // =====================================================================================
    @FunctionalInterface
    interface Check {
        void run(AccountFactory f);
    }

    /** One row of the Task 1 table: input, precondition, expected result, and the check itself. */
    record TestCase(String id, String precondition, String input, String expected, boolean boundary, Check check) {
        @Override
        public String toString() { return id + " | " + precondition + " | " + input + " -> " + expected; }
    }

    static final List<TestCase> SUITE = List.of(
            new TestCase("T01", "Verified, balance 100", "deposit(50)", "true, balance 150", false, f -> {
                Acct a = f.create(100, "Verified");
                assertTrue(a.deposit(50));
                assertEquals(150, a.getBalance(), EPS);
            }),
            new TestCase("T02", "Verified, balance 100", "withdraw(30)", "true, balance 70", false, f -> {
                Acct a = f.create(100, "Verified");
                assertTrue(a.withdraw(30));
                assertEquals(70, a.getBalance(), EPS);
            }),
            new TestCase("T03", "Verified, balance 100", "deposit(0)", "false, balance 100", true, f -> {
                Acct a = f.create(100, "Verified");
                assertFalse(a.deposit(0));
                assertEquals(100, a.getBalance(), EPS);
            }),
            new TestCase("T04", "Verified, balance 100", "deposit(-50)", "false, balance 100", false, f -> {
                Acct a = f.create(100, "Verified");
                assertFalse(a.deposit(-50));
                assertEquals(100, a.getBalance(), EPS);
            }),
            new TestCase("T05", "Verified, balance 100", "withdraw(150)", "false, balance 100", false, f -> {
                Acct a = f.create(100, "Verified");
                assertFalse(a.withdraw(150));
                assertEquals(100, a.getBalance(), EPS);
            }),
            new TestCase("T06", "Suspended, balance 100", "withdraw(50)", "false, balance 100", false, f -> {
                Acct a = f.create(100, "Suspended");
                assertFalse(a.withdraw(50));
                assertEquals(100, a.getBalance(), EPS);
            }),
            new TestCase("T07", "Closed, balance 100", "deposit(50)", "false, balance 100", false, f -> {
                Acct a = f.create(100, "Closed");
                assertFalse(a.deposit(50));
                assertEquals(100, a.getBalance(), EPS);
            }),
            new TestCase("T08", "Closed, balance 100", "withdraw(50)", "false, balance 100", false, f -> {
                Acct a = f.create(100, "Closed");
                assertFalse(a.withdraw(50));
                assertEquals(100, a.getBalance(), EPS);
            }),
            new TestCase("T09", "Verified, balance 100", "withdraw(100) (= balance)", "true, balance 0", true, f -> {
                Acct a = f.create(100, "Verified");
                assertTrue(a.withdraw(100));
                assertEquals(0, a.getBalance(), EPS);
            }),
            new TestCase("T10", "Verified 500 -> Verified 0", "transfer(200, limit 1000)", "true, 300 / 200", false, f -> {
                Acct src = f.create(500, "Verified");
                Acct dst = f.create(0, "Verified");
                assertTrue(src.transfer(dst, 200, LIMIT));
                assertEquals(300, src.getBalance(), EPS);
                assertEquals(200, dst.getBalance(), EPS);
            }),
            new TestCase("T11", "Verified 2000 -> Verified 0", "transfer(1000, limit 1000)", "true, 1000 / 1000", true, f -> {
                Acct src = f.create(2000, "Verified");
                Acct dst = f.create(0, "Verified");
                assertTrue(src.transfer(dst, 1000, LIMIT));
                assertEquals(1000, src.getBalance(), EPS);
                assertEquals(1000, dst.getBalance(), EPS);
            }),
            new TestCase("T12", "Verified 2000 -> Verified 0", "transfer(1000.01, limit 1000)", "false, 2000 / 0", false, f -> {
                Acct src = f.create(2000, "Verified");
                Acct dst = f.create(0, "Verified");
                assertFalse(src.transfer(dst, 1000.01, LIMIT));
                assertEquals(2000, src.getBalance(), EPS);
                assertEquals(0, dst.getBalance(), EPS);
            }),
            new TestCase("T13", "Verified, balance 100", "deposit(0.01) (smallest valid)", "true, balance 100.01", true, f -> {
                Acct a = f.create(100, "Verified");
                assertTrue(a.deposit(0.01));
                assertEquals(100.01, a.getBalance(), EPS);
            }),
            new TestCase("T14", "Verified, balance 100", "withdraw(-50)", "false, balance 100", true, f -> {
                Acct a = f.create(100, "Verified");
                assertFalse(a.withdraw(-50));
                assertEquals(100, a.getBalance(), EPS);
            })
    );

    /** The initial suite before mutation analysis: same tests minus the boundary ones. */
    static final List<TestCase> WEAK_SUITE = SUITE.stream().filter(tc -> !tc.boundary()).toList();

    // -------------------------------------------------------------------------------------
    //  Runner
    // -------------------------------------------------------------------------------------
    /** @return the IDs of the tests that FAIL on this factory (empty list = every test passes). */
    static List<String> failingTests(List<TestCase> suite, AccountFactory factory) {
        List<String> failed = new ArrayList<>();
        for (TestCase tc : suite) {
            try {
                tc.check().run(factory);
            } catch (AssertionError | RuntimeException e) {   // a wrong value or a crash both kill
                failed.add(tc.id());
            }
        }
        return failed;
    }

    static double mutationScore(List<TestCase> suite) {
        long killed = MUTANTS.stream().filter(m -> !failingTests(suite, m.factory()).isEmpty()).count();
        long equivalent = MUTANTS.stream().filter(Mutant::equivalent).count();
        return 100.0 * killed / (MUTANTS.size() - equivalent);
    }

    static Stream<TestCase> suite() {
        return SUITE.stream();
    }

    // =====================================================================================
    //  TASK 1: run the suite on the ORIGINAL program; every test must pass
    // =====================================================================================
    @Nested
    @DisplayName("Task 1: original test suite on the original program")
    class Task1 {

        @ParameterizedTest(name = "{0}")
        @MethodSource("banking.MutationTest#suite")
        @DisplayName("passes on banking.Account")
        void passesOnOriginal(TestCase tc) {
            tc.check().run(Original::new);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("banking.MutationTest#suite")
        @DisplayName("passes on the un-mutated copy (sanity check of the mutant base class)")
        void passesOnCopy(TestCase tc) {
            tc.check().run(AccountCopy::new);
        }
    }

    // =====================================================================================
    //  TASK 3: run the suite on every mutant
    // =====================================================================================
    @Nested
    @DisplayName("Task 3: kill the mutants")
    class Task3 {

        @TestFactory
        @DisplayName("each non-equivalent mutant is KILLED, each equivalent one SURVIVES")
        Stream<DynamicTest> everyMutant() {
            return MUTANTS.stream().map(m -> {
                List<String> killers = failingTests(SUITE, m.factory());
                String outcome = m.equivalent() ? "EQUIVALENT (survives)" : "KILLED by " + killers;
                return DynamicTest.dynamicTest(m.id() + " " + m.original() + "  ->  " + m.mutated() + "  : " + outcome, () -> {
                    if (m.equivalent()) {
                        assertTrue(killers.isEmpty(), m.id() + " is equivalent, so no valid test can kill it");
                    } else {
                        assertFalse(killers.isEmpty(), m.id() + " SURVIVED; the suite needs a stronger test");
                    }
                });
            });
        }

        @Test
        @DisplayName("Task 3 table: original result vs mutant result (printed to the console)")
        void killTable() {
            System.out.println();
            System.out.printf("%-4s | %-36s | %-34s | %-34s | %s%n",
                    "ID", "Test input", "Original result", "Mutant result", "Outcome");
            System.out.println("-".repeat(140));
            for (Mutant m : MUTANTS) {
                String orig = m.probe().apply(Original::new);
                String mut = m.probe().apply(m.factory());
                List<String> killers = failingTests(SUITE, m.factory());
                String outcome = m.equivalent() ? "Equivalent" : (killers.isEmpty() ? "Survived" : "Killed " + killers);
                System.out.printf("%-4s | %-36s | %-34s | %-34s | %s%n", m.id(), m.probeInput(), orig, mut, outcome);

                if (m.equivalent()) {
                    assertEquals(orig, mut, m.id() + " should behave exactly like the original");
                } else {
                    assertNotEquals(orig, mut, m.id() + " probe should show the difference");
                }
            }
        }

        @Test
        @DisplayName("Lecture slide 25: the weak suite leaves the boundary mutants alive")
        void weakSuiteSurvivors() {
            List<String> survivors = MUTANTS.stream()
                    .filter(m -> !m.equivalent())
                    .filter(m -> failingTests(WEAK_SUITE, m.factory()).isEmpty())
                    .map(Mutant::id)
                    .toList();
            assertEquals(List.of("M1", "M4", "M9", "M12", "M13"), survivors);
        }
    }

    // =====================================================================================
    //  TASK 4: mutation score
    // =====================================================================================
    @Nested
    @DisplayName("Task 4: mutation score = 100 * killed / (total - equivalent)")
    class Task4 {

        @Test
        @DisplayName("weak suite (no boundary tests): 9 / (16 - 2) = 64.29 %")
        void weakScore() {
            double score = mutationScore(WEAK_SUITE);
            System.out.printf("Weak suite mutation score  = %.2f %%%n", score);
            assertEquals(64.29, score, 0.01);
        }

        @Test
        @DisplayName("final suite (boundary tests added): 14 / (16 - 2) = 100 %")
        void finalScore() {
            double score = mutationScore(SUITE);
            System.out.printf("Final suite mutation score = %.2f %%%n", score);
            assertEquals(100.0, score, 0.001);
        }

        /**
         * Lecture slide 24: "An equivalent mutant behaves exactly like the original program for all possible inputs."
         * We can't try every input, so this compares the original and each equivalent mutant on 20,000
         * random inputs plus the special values (0, -0.0, NaN, +-Infinity, MIN_VALUE, MAX_VALUE).
         */
        @ParameterizedTest(name = "{0} matches the original on 20,000 random + special inputs")
        @MethodSource("banking.MutationTest#equivalentMutants")
        void equivalentMutantsBehaveLikeOriginal(Mutant m) {
            Random rnd = new Random(341);
            String[] statuses = {"Unverified", "Verified", "Suspended", "Closed"};
            double[] special = {0, -0.0, 0.01, -0.01, Double.NaN, Double.POSITIVE_INFINITY,
                    Double.NEGATIVE_INFINITY, Double.MIN_VALUE, Double.MAX_VALUE, 100, 1000};

            List<double[]> inputs = new ArrayList<>();
            for (double b : special) for (double a : special) inputs.add(new double[]{b, a});
            for (int i = 0; i < 20_000; i++) {
                inputs.add(new double[]{rnd.nextDouble() * 2000 - 500, rnd.nextDouble() * 2000 - 500});
            }

            for (double[] in : inputs) {
                for (String st : statuses) {
                    Acct o1 = new Original(in[0], st), m1 = m.factory().create(in[0], st);
                    assertEquals(o1.deposit(in[1]), m1.deposit(in[1]));
                    assertEquals(o1.getBalance(), m1.getBalance());

                    Acct o2 = new Original(in[0], st), m2 = m.factory().create(in[0], st);
                    assertEquals(o2.withdraw(in[1]), m2.withdraw(in[1]));
                    assertEquals(o2.getBalance(), m2.getBalance());
                }
            }
        }
    }

    static Stream<Mutant> equivalentMutants() {
        return MUTANTS.stream().filter(Mutant::equivalent);
    }
}
