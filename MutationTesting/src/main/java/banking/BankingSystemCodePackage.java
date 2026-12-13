/**
 * Complete Java source code package for the Software Testing Term Project (CSE341, CSE338, CSE225).
 * Designed for students to perform black-box, white-box, mutation, state-based, and integration testing.
 */

package banking;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents a Bank Account with balance, status, and transaction capabilities.
 */
class Account {
    private String accountNumber;
    private double balance;
    private String status; // "Verified", "Suspended", "Closed"

    public Account(String accountNumber, double initialBalance, String initialStatus) {
        this.accountNumber = accountNumber;
        this.balance = initialBalance;
        this.status = initialStatus;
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

    public boolean transfer(Account targetAccount, double amount, double transferLimit) {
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

    public void updateStatus(String trigger) {
        switch (trigger) {
            case "Verify":
                if (this.status.equals("Unverified")) this.status = "Verified";
                break;
            case "Violation":
                if (this.status.equals("Verified")) this.status = "Suspended";
                break;
            case "AdminAction":
                this.status = "Closed";
                break;
            case "Appeal":
                if (this.status.equals("Suspended")) this.status = "Verified";
                break;
            default:
                // No change for invalid triggers
                break;
        }
    }

    public double getBalance() {
        return balance;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getAccountNumber() {
        return accountNumber;
    }
}

/**
 * Service layer handling account business rules and validations.
 */
class AccountService {
    private List<Account> accounts = new ArrayList<>();

    public void addAccount(Account account) {
        accounts.add(account);
    }

    public Account findAccount(String accountNumber) {
        for (Account acc : accounts) {
            if (acc.getAccountNumber().equals(accountNumber)) {
                return acc;
            }
        }
        return null;
    }

    public boolean processDeposit(String accountNumber, double amount) {
        Account acc = findAccount(accountNumber);
        if (acc == null) return false;
        return acc.deposit(amount);
    }

    public boolean processWithdrawal(String accountNumber, double amount) {
        Account acc = findAccount(accountNumber);
        if (acc == null) return false;
        return acc.withdraw(amount);
    }
}

/**
 * Controller class coordinating user actions (GUI requests) with services.
 */
class ClientController {
    private AccountService accountService;
    private double dailyTransferLimit = 1000.0; // Defined limit rule

    public ClientController(AccountService accountService) {
        this.accountService = accountService;
    }

    public String handleDeposit(String accountNumber, double amount) {
        boolean success = accountService.processDeposit(accountNumber, amount);
        if (success) {
            return "Deposit successful";
        } else {
            return "Deposit failed: Invalid amount or account closed";
        }
    }

    public String handleWithdrawal(String accountNumber, double amount) {
        boolean success = accountService.processWithdrawal(accountNumber, amount);
        if (success) {
            return "Withdrawal successful";
        } else {
            return "Withdrawal failed: Insufficient funds, suspended/closed account, or invalid amount";
        }
    }

    public String handleTransfer(String sourceAccNo, String targetAccNo, double amount) {
        Account source = accountService.findAccount(sourceAccNo);
        Account target = accountService.findAccount(targetAccNo);
        
        if (source == null || target == null) {
            return "Transfer failed: Account not found";
        }
        
        boolean success = source.transfer(target, amount, dailyTransferLimit);
        if (success) {
            return "Transfer successful";
        } else {
            return "Transfer failed: Check status, balance, or transfer limit ($" + dailyTransferLimit + ")";
        }
    }
}

/**
 * Component for transaction verification and metrics logging (White-box testing target).
 */
class TransactionProcessor {
    public static boolean validateTransactionMetrics(double amount, double balance, String status, int creditScore) {
        // Complex decision path for white-box testing and control flow graphs
        if (status.equals("Closed")) {
            return false;
        }
        if (amount <= 0) {
            return false;
        }
        if (status.equals("Suspended") && amount > 100.0) {
            return false;
        }
        if (creditScore < 600 && amount > 500.0) {
            return false;
        }
        return true;
    }
}
