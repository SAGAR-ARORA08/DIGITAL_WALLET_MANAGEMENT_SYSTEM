import java.sql.*;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

public class Main {

    static Scanner sc = new Scanner(System.in);
    static int loggedInUserId = -1;
    static String loggedInUserName = "";

    public static void main(String[] args) {

        while (true) {

            if (loggedInUserId == -1) {
                System.out.println("\n===== DIGITAL WALLET =====");
                System.out.println("1. Register");
                System.out.println("2. Login");
                System.out.println("0. Exit");
                System.out.print("Enter choice: ");

                int choice = sc.nextInt();
                sc.nextLine();

                switch (choice) {
                    case 1:
                        register();
                        break;

                    case 2:
                        login();
                        break;

                    case 0:
                        System.out.println("Thank you for using Digital Wallet!");
                        return;

                    default:
                        System.out.println("Invalid choice!");
                }

            } else {

                System.out.println("\n===== DIGITAL WALLET MENU =====");
                System.out.println("Welcome, " + loggedInUserName);
                System.out.println("1. Add Money");
                System.out.println("2. Withdraw Money");
                System.out.println("3. Transfer Money");
                System.out.println("4. Check Balance");
                System.out.println("5. Transaction History");
                System.out.println("6. Change Password");
                System.out.println("7. Logout");
                System.out.println("9. Multithreading Race Condition Demo");

                System.out.print("Enter choice: ");

                int choice = sc.nextInt();
                sc.nextLine();

                switch (choice) {
                    case 1:
                        addMoney();
                        break;

                    case 2:
                        withdrawMoney();
                        break;

                    case 3:
                        transferMoney();
                        break;

                    case 4:
                        checkBalance();
                        break;

                    case 5:
                        transactionHistory();
                        break;

                    case 6:
                        changePassword();
                        break;

                    case 7:
                        loggedInUserId = -1;
                        loggedInUserName = "";
                        System.out.println("Logged out successfully!");
                        break;

                    case 9:
                        testRaceCondition();
                        break;

                    default:
                        System.out.println("Invalid choice!");
                }
            }
        }
    }

    // REGISTER
    public static void register() {

        try {
            System.out.print("Enter full name: ");
            String name = sc.nextLine();

            System.out.print("Enter Gmail: ");
            String email = sc.nextLine();

            if (!email.matches("^[A-Za-z0-9._%+-]+@gmail\\.com$")) {
                System.out.println("Please enter a valid Gmail address!");
                return;
            }

            System.out.print("Enter password: ");
            String password = sc.nextLine();

            if (!password.matches("^(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$")) {
                System.out.println(
                    "Password must contain 8 characters, "
                    + "one uppercase, one digit and one special character!"
                );
                return;
            }

            String hashedPassword = PasswordUtil.hashPassword(password);

            Connection con = DatabaseConnection.getConnection();

            try {
                con.setAutoCommit(false);

                String sql = "INSERT INTO users(full_name,email,password_hash) VALUES(?,?,?)";

                PreparedStatement ps = con.prepareStatement(
                    sql, Statement.RETURN_GENERATED_KEYS
                );

                ps.setString(1, name);
                ps.setString(2, email);
                ps.setString(3, hashedPassword);

                ps.executeUpdate();

                ResultSet rs = ps.getGeneratedKeys();
                rs.next();

                int userId = rs.getInt(1);

                String walletSql =
                    "INSERT INTO wallets(user_id,balance) VALUES(?,0)";

                PreparedStatement walletPs = con.prepareStatement(walletSql);
                walletPs.setInt(1, userId);
                walletPs.executeUpdate();

                con.commit();

                System.out.println("Registration successful!");

            } catch (SQLException e) {
                con.rollback();

                if (e.getErrorCode() == 1062) {
                    System.out.println("Email already registered!");
                } else {
                    System.out.println("Registration error: " + e.getMessage());
                }

            } finally {
                con.setAutoCommit(true);
                con.close();
            }

        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // LOGIN
    public static void login() {

        try {
            System.out.print("Enter email: ");
            String email = sc.nextLine();

            System.out.print("Enter password: ");
            String password = sc.nextLine();

            Connection con = DatabaseConnection.getConnection();

            String sql =
                "SELECT user_id, full_name, password_hash FROM users WHERE email=?";

            PreparedStatement ps = con.prepareStatement(sql);
            ps.setString(1, email);

            ResultSet rs = ps.executeQuery();

            if (rs.next()) {

                String storedHash = rs.getString("password_hash");

                if (PasswordUtil.verifyPassword(password, storedHash)) {

                    loggedInUserId = rs.getInt("user_id");
                    loggedInUserName = rs.getString("full_name");

                    System.out.println("Login successful!");
                } else {
                    System.out.println("Incorrect password!");
                }

            } else {
                System.out.println("User not found!");
            }

            con.close();

        } catch (Exception e) {
            System.out.println("Login error: " + e.getMessage());
        }
    }

    // ADD MONEY
    public static void addMoney() {

        try {
            System.out.print("Enter amount to add: ");
            double amount = sc.nextDouble();
            sc.nextLine();

            if (amount <= 0) {
                System.out.println("Amount must be greater than zero!");
                return;
            }

            Connection con = DatabaseConnection.getConnection();

            try {
                con.setAutoCommit(false);

                String sql =
                    "UPDATE wallets SET balance=balance+? WHERE user_id=?";

                PreparedStatement ps = con.prepareStatement(sql);
                ps.setDouble(1, amount);
                ps.setInt(2, loggedInUserId);

                ps.executeUpdate();

                int walletId = getWalletId(con, loggedInUserId);

                recordTransaction(
                    con, null, walletId, "DEPOSIT", amount
                );

                con.commit();

                System.out.println("Money added successfully!");

            } catch (Exception e) {
                con.rollback();
                System.out.println("Deposit error: " + e.getMessage());

            } finally {
                con.setAutoCommit(true);
                con.close();
            }

        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // WITHDRAW MONEY
    public static void withdrawMoney() {

        try {
            System.out.print("Enter amount to withdraw: ");
            double amount = sc.nextDouble();
            sc.nextLine();

            if (amount <= 0) {
                System.out.println("Invalid amount!");
                return;
            }

            Connection con = DatabaseConnection.getConnection();

            try {
                con.setAutoCommit(false);

                int walletId = getWalletId(con, loggedInUserId);

                String sql =
                    "UPDATE wallets SET balance=balance-? "
                    + "WHERE user_id=? AND balance>=?";

                PreparedStatement ps = con.prepareStatement(sql);
                ps.setDouble(1, amount);
                ps.setInt(2, loggedInUserId);
                ps.setDouble(3, amount);

                int rows = ps.executeUpdate();

                if (rows > 0) {

                    recordTransaction(
                        con, walletId, null, "WITHDRAWAL", amount
                    );

                    con.commit();
                    System.out.println("Withdrawal successful!");

                } else {
                    con.rollback();
                    System.out.println("Insufficient balance!");
                }

            } catch (Exception e) {
                con.rollback();
                System.out.println("Withdrawal error: " + e.getMessage());

            } finally {
                con.setAutoCommit(true);
                con.close();
            }

        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // TRANSFER MONEY
    public static void transferMoney() {

        try {
            System.out.print("Enter receiver's Gmail: ");
            String email = sc.nextLine();

            System.out.print("Enter amount to transfer: ");
            double amount = sc.nextDouble();
            sc.nextLine();

            if (amount <= 0) {
                System.out.println("Invalid amount!");
                return;
            }

            Connection con = DatabaseConnection.getConnection();

            try {
                con.setAutoCommit(false);

                String receiverSql =
                    "SELECT u.user_id,w.wallet_id FROM users u "
                    + "JOIN wallets w ON u.user_id=w.user_id "
                    + "WHERE u.email=?";

                PreparedStatement receiverPs =
                    con.prepareStatement(receiverSql);

                receiverPs.setString(1, email);

                ResultSet rs = receiverPs.executeQuery();

                if (!rs.next()) {
                    System.out.println("Receiver not found!");
                    con.rollback();
                    return;
                }

                int receiverId = rs.getInt("user_id");
                int receiverWallet = rs.getInt("wallet_id");

                if (receiverId == loggedInUserId) {
                    System.out.println("Cannot transfer to yourself!");
                    con.rollback();
                    return;
                }

                int senderWallet = getWalletId(con, loggedInUserId);

                String debitSql =
                    "UPDATE wallets SET balance=balance-? "
                    + "WHERE user_id=? AND balance>=?";

                PreparedStatement debitPs =
                    con.prepareStatement(debitSql);

                debitPs.setDouble(1, amount);
                debitPs.setInt(2, loggedInUserId);
                debitPs.setDouble(3, amount);

                if (debitPs.executeUpdate() == 0) {
                    System.out.println("Insufficient balance!");
                    con.rollback();
                    return;
                }

                String creditSql =
                    "UPDATE wallets SET balance=balance+? WHERE user_id=?";

                PreparedStatement creditPs =
                    con.prepareStatement(creditSql);

                creditPs.setDouble(1, amount);
                creditPs.setInt(2, receiverId);
                creditPs.executeUpdate();

                recordTransaction(
                    con, senderWallet, receiverWallet,
                    "TRANSFER", amount
                );

                con.commit();

                System.out.println("Transfer successful!");

            } catch (Exception e) {
                con.rollback();
                System.out.println("Transfer error: " + e.getMessage());

            } finally {
                con.setAutoCommit(true);
                con.close();
            }

        } catch (Exception e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    // CHECK BALANCE
    public static void checkBalance() {

        try {
            Connection con = DatabaseConnection.getConnection();

            String sql =
                "SELECT balance FROM wallets WHERE user_id=?";

            PreparedStatement ps = con.prepareStatement(sql);
            ps.setInt(1, loggedInUserId);

            ResultSet rs = ps.executeQuery();

            if (rs.next()) {
                System.out.println(
                    "Your Wallet Balance: Rs. " + rs.getBigDecimal("balance")
                );
            }

            con.close();

        } catch (Exception e) {
            System.out.println("Balance error: " + e.getMessage());
        }
    }

    // TRANSACTION HISTORY
    public static void transactionHistory() {

        try {
            Connection con = DatabaseConnection.getConnection();

            String sql =
                "SELECT t.transaction_type,t.amount,t.created_at "
                + "FROM transactions t "
                + "JOIN wallets w ON "
                + "(t.from_wallet_id=w.wallet_id OR t.to_wallet_id=w.wallet_id) "
                + "WHERE w.user_id=? "
                + "ORDER BY t.created_at DESC";

            PreparedStatement ps = con.prepareStatement(sql);
            ps.setInt(1, loggedInUserId);

            ResultSet rs = ps.executeQuery();

            System.out.println("\n===== TRANSACTION HISTORY =====");

            boolean found = false;

            while (rs.next()) {
                found = true;

                System.out.println(
                    rs.getString("transaction_type")
                    + " | Rs. " + rs.getBigDecimal("amount")
                    + " | " + rs.getTimestamp("created_at")
                );
            }

            if (!found) {
                System.out.println("No transactions found!");
            }

            con.close();

        } catch (Exception e) {
            System.out.println("History error: " + e.getMessage());
        }
    }

    // CHANGE PASSWORD
    public static void changePassword() {

        try {
            System.out.print("Enter old password: ");
            String oldPassword = sc.nextLine();

            System.out.print("Enter new password: ");
            String newPassword = sc.nextLine();

            if (!newPassword.matches(
                "^(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{8,}$"
            )) {
                System.out.println("New password does not meet requirements!");
                return;
            }

            Connection con = DatabaseConnection.getConnection();

            String checkSql =
                "SELECT password_hash FROM users WHERE user_id=?";

            PreparedStatement checkPs = con.prepareStatement(checkSql);
            checkPs.setInt(1, loggedInUserId);

            ResultSet rs = checkPs.executeQuery();

            if (rs.next() && PasswordUtil.verifyPassword(
                oldPassword, rs.getString("password_hash")
            )) {

                String updateSql =
                    "UPDATE users SET password_hash=? WHERE user_id=?";

                PreparedStatement updatePs =
                    con.prepareStatement(updateSql);

                updatePs.setString(
                    1, PasswordUtil.hashPassword(newPassword)
                );

                updatePs.setInt(2, loggedInUserId);
                updatePs.executeUpdate();

                System.out.println("Password changed successfully!");

            } else {
                System.out.println("Incorrect old password!");
            }

            con.close();

        } catch (Exception e) {
            System.out.println("Password change error: " + e.getMessage());
        }
    }

    // GET WALLET ID
    private static int getWalletId(Connection con, int userId)
            throws SQLException {

        String sql = "SELECT wallet_id FROM wallets WHERE user_id=?";

        PreparedStatement ps = con.prepareStatement(sql);
        ps.setInt(1, userId);

        ResultSet rs = ps.executeQuery();

        if (rs.next()) {
            return rs.getInt("wallet_id");
        }

        throw new SQLException("Wallet not found!");
    }

    // RECORD TRANSACTION
    private static void recordTransaction(
            Connection con,
            Integer fromWallet,
            Integer toWallet,
            String type,
            double amount) throws SQLException {

        String sql =
            "INSERT INTO transactions "
            + "(from_wallet_id,to_wallet_id,transaction_type,amount) "
            + "VALUES(?,?,?,?)";

        PreparedStatement ps = con.prepareStatement(sql);

        if (fromWallet == null) {
            ps.setNull(1, Types.INTEGER);
        } else {
            ps.setInt(1, fromWallet);
        }

        if (toWallet == null) {
            ps.setNull(2, Types.INTEGER);
        } else {
            ps.setInt(2, toWallet);
        }

        ps.setString(3, type);
        ps.setDouble(4, amount);

        ps.executeUpdate();
    }

    // MULTITHREADING RACE CONDITION DEMO
    public static void testRaceCondition() {

        final int withdrawAmount = 80;

        System.out.println("\n===== RACE CONDITION TEST =====");

        // WITHOUT SYNCHRONIZATION
        final int[] unsafeBalance = {100};

        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);

        AtomicInteger unsafeSuccess = new AtomicInteger(0);

        Runnable unsafeTask = () -> {

            int currentBalance = unsafeBalance[0];

            ready.countDown();

            try {
                start.await();

                if (currentBalance >= withdrawAmount) {

                    unsafeBalance[0] -= withdrawAmount;
                    unsafeSuccess.incrementAndGet();

                    System.out.println(
                        Thread.currentThread().getName()
                        + " withdrawal successful!"
                    );

                } else {
                    System.out.println(
                        Thread.currentThread().getName()
                        + " insufficient balance!"
                    );
                }

            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        };

        Thread t1 = new Thread(unsafeTask, "Thread-1");
        Thread t2 = new Thread(unsafeTask, "Thread-2");

        t1.start();
        t2.start();

        try {
            ready.await();
            start.countDown();

            t1.join();
            t2.join();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }

        System.out.println("\n--- WITHOUT SYNCHRONIZATION ---");
        System.out.println("Initial Balance: Rs. 100");
        System.out.println("Successful Withdrawals: " + unsafeSuccess.get());
        System.out.println("Actual Balance: Rs. " + unsafeBalance[0]);
        System.out.println(
            "Expected Balance: Rs. "
            + (100 - unsafeSuccess.get() * withdrawAmount)
        );

        // WITH SYNCHRONIZATION
        final int[] safeBalance = {100};

        AtomicInteger safeSuccess = new AtomicInteger(0);

        Runnable safeTask = () -> {

            synchronized (safeBalance) {

                if (safeBalance[0] >= withdrawAmount) {

                    safeBalance[0] -= withdrawAmount;
                    safeSuccess.incrementAndGet();

                    System.out.println(
                        Thread.currentThread().getName()
                        + " withdrawal successful!"
                    );

                } else {
                    System.out.println(
                        Thread.currentThread().getName()
                        + " insufficient balance!"
                    );
                }
            }
        };

        Thread t3 = new Thread(safeTask, "Thread-3");
        Thread t4 = new Thread(safeTask, "Thread-4");

        t3.start();
        t4.start();

        try {
            t3.join();
            t4.join();

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }

        System.out.println("\n--- WITH SYNCHRONIZATION ---");
        System.out.println("Initial Balance: Rs. 100");
        System.out.println("Successful Withdrawals: " + safeSuccess.get());
        System.out.println("Final Balance: Rs. " + safeBalance[0]);

        System.out.println("\n===== TEST COMPLETED =====");
    }
}