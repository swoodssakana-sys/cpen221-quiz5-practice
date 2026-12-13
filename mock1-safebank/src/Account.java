/*
 * Account -- provided. Do not change this file.
 */

/**
 * One bank account. This class is NOT thread-safe on its own: SafeBank must
 * hold this Account's lock (synchronized (account) { ... }) whenever it reads
 * or changes the balance.
 */
public class Account {

    private final int id;
    private int balance;

    Account(int id, int balance) {
        this.id = id;
        this.balance = balance;
    }

    /** @return this account's id */
    public int id() {
        return id;
    }

    /** @return this account's balance (the caller must hold this account's lock) */
    public int balance() {
        return balance;
    }

    /** Sets this account's balance (the caller must hold this account's lock). */
    public void setBalance(int balance) {
        this.balance = balance;
    }
}
