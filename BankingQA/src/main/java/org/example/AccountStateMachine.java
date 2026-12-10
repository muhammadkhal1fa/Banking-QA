
package org.example;


public class AccountStateMachine {

    public enum State {
        UNVERIFIED,
        SUSPENDED,
        CLOSED
    }

    private State currentState;

    // Initial state
    public AccountStateMachine() {
        this.currentState = State.UNVERIFIED;
    }

    public State getCurrentState() {
        return currentState;
    }

    // Unverified -> Suspended
    public boolean reportViolation(
            boolean violationDetected,
            boolean evidenceConfirmed) {

        if (currentState != State.UNVERIFIED)
            return false;

        if (!violationDetected || !evidenceConfirmed)
            return false;

        currentState = State.SUSPENDED;
        return true;
    }

    // Suspended -> Closed
    public boolean adminClose(
            boolean adminAuthenticated,
            boolean closureApproved) {

        if (currentState != State.SUSPENDED)
            return false;

        if (!adminAuthenticated || !closureApproved)
            return false;

        currentState = State.CLOSED;
        return true;
    }

    // Closed -> Suspended
    public boolean appeal(
            boolean appealSubmitted,
            boolean appealApproved) {

        if (currentState != State.CLOSED)
            return false;

        if (!appealSubmitted || !appealApproved)
            return false;

        currentState = State.SUSPENDED;
        return true;
    }

    // Dummy main method
    public static void main(String[] args) {

        AccountStateMachine account = new AccountStateMachine();

        System.out.println("Initial State: "
                + account.getCurrentState());

        account.reportViolation(true, true);

        System.out.println("After Violation: "
                + account.getCurrentState());

        account.adminClose(true, true);

        System.out.println("After Admin Action: "
                + account.getCurrentState());

        account.appeal(true, true);

        System.out.println("After Appeal: "
                + account.getCurrentState());
    }
}
