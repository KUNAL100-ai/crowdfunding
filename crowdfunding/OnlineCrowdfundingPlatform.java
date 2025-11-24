/*
 OnlineCrowdfundingPlatform.java
 Single-file Java Swing example project for a GUI-based crowdfunding platform.

 Features demonstrated (mapped to your rubric):
 - OOP (Polymorphism, Inheritance, Interfaces, Exception handling) : 10 marks
 - Collections & Generics : 6 marks
 - Multithreading & Synchronization : 4 marks
 - Classes for DB operations (DAO pattern) : 7 marks
 - Database Connectivity (JDBC) : 3 marks
 - Implement JDBC for DB connectivity (SQLite used here for simplicity) : 3 marks

 How to run:
 - Requires Java 11+
 - Uses SQLite as an embedded DB (JDBC driver is included in modern JDKs; otherwise add sqlite-jdbc jar)
 - Compile: javac OnlineCrowdfundingPlatform.java
 - Run: java OnlineCrowdfundingPlatform

 Notes:
 - This is a single-file demonstration. In production separate into packages and files.
 - The DatabaseHelper creates necessary tables automatically (if not present) using SQLite file crowdfund.db.
*/

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.sql.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;

// Public entrypoint
public class OnlineCrowdfundingPlatform {
    // Simple runtime to launch GUI
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                DatabaseHelper db = DatabaseHelper.getInstance();
                db.initialize(); // create tables
                new PlatformGUI(db).setVisible(true);
            } catch (AppException e) {
                e.printStackTrace();
                JOptionPane.showMessageDialog(null, "Fatal DB error: " + e.getMessage());
            }
        });
    }
}

// ------------------- Custom Exception -------------------
class AppException extends Exception {
    public AppException(String message) { super(message); }
    public AppException(String message, Throwable cause) { super(message, cause); }
}

// ------------------- Interface: Notifiable -------------------
interface Notifiable {
    void notify(String message);
}

// ------------------- OOP: User hierarchy -------------------
abstract class User implements Notifiable {
    protected int id;
    protected String name;
    protected String email;

    public User(int id, String name, String email) {
        this.id = id; this.name = name; this.email = email;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }

    // polymorphic behavior
    public abstract String role();

    @Override
    public void notify(String message) {
        System.out.println("Notification to " + name + " (" + role() + "): " + message);
    }
}

class RegularUser extends User {
    public RegularUser(int id, String name, String email) { super(id, name, email); }
    @Override public String role() { return "User"; }
}

class Admin extends User {
    public Admin(int id, String name, String email) { super(id, name, email); }
    @Override public String role() { return "Admin"; }

    public void approveCampaign(CampaignDAO dao, int campaignId) throws AppException {
        dao.setApproved(campaignId, true);
    }
}

// ------------------- Campaign & Donation (thread-safe updates) -------------------
class Campaign {
    private final int id;
    private final String title;
    private final String description;
    private final double goal;
    private double funded;
    private boolean approved;

    public Campaign(int id, String title, String description, double goal, double funded, boolean approved) {
        this.id = id; this.title = title; this.description = description; this.goal = goal; this.funded = funded; this.approved = approved;
    }

    public int getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public double getGoal() { return goal; }

    public synchronized double getFunded() { return funded; }

    // synchronized update to ensure thread-safety when multiple donations happen concurrently
    public synchronized void addFunds(double amount) {
        if (amount <= 0) throw new IllegalArgumentException("Donation must be positive");
        this.funded += amount;
    }

    public synchronized double percentComplete() { return Math.min(100.0, (funded / goal) * 100.0); }

    public boolean isApproved() { return approved; }
}

class Donation {
    private final int id;
    private final int campaignId;
    private final int userId;
    private final double amount;
    private final Timestamp time;

    public Donation(int id, int campaignId, int userId, double amount, Timestamp time) {
        this.id = id; this.campaignId = campaignId; this.userId = userId; this.amount = amount; this.time = time;
    }

    public int getCampaignId() { return campaignId; }
    public double getAmount() { return amount; }
}

// ------------------- Database Helper (JDBC) -------------------
class DatabaseHelper {
    private static DatabaseHelper instance;
    private Connection conn;
    private final String url = "jdbc:sqlite:crowdfund.db"; // simple embedded DB

    private DatabaseHelper() {}

    public static synchronized DatabaseHelper getInstance() throws AppException {
        if (instance == null) {
            instance = new DatabaseHelper();
            instance.connect();
        }
        return instance;
    }

    private void connect() throws AppException {
        try {
            conn = DriverManager.getConnection(url);
        } catch (SQLException e) {
            throw new AppException("Unable to connect to DB", e);
        }
    }

    public Connection getConnection() { return conn; }

    // initialize tables
    public void initialize() throws AppException {
        String createUsers = "CREATE TABLE IF NOT EXISTS users (id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT, email TEXT, is_admin INTEGER)";
        String createCampaigns = "CREATE TABLE IF NOT EXISTS campaigns (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, description TEXT, goal REAL, funded REAL, approved INTEGER, creator_id INTEGER)";
        String createDonations = "CREATE TABLE IF NOT EXISTS donations (id INTEGER PRIMARY KEY AUTOINCREMENT, campaign_id INTEGER, user_id INTEGER, amount REAL, time TIMESTAMP DEFAULT CURRENT_TIMESTAMP)";
        try (Statement st = conn.createStatement()) {
            st.execute(createUsers);
            st.execute(createCampaigns);
            st.execute(createDonations);
        } catch (SQLException e) { throw new AppException("Failed to initialize DB", e); }

        // add a default admin if none
        try (PreparedStatement pst = conn.prepareStatement("SELECT COUNT(*) FROM users"); ResultSet rs = pst.executeQuery()) {
            if (rs.next() && rs.getInt(1) == 0) {
                try (PreparedStatement ins = conn.prepareStatement("INSERT INTO users (name,email,is_admin) VALUES (?,?,?)")) {
                    ins.setString(1, "Administrator"); ins.setString(2, "admin@platform.local"); ins.setInt(3, 1); ins.executeUpdate();
                }
            }
        } catch (SQLException e) { throw new AppException("Failed to seed DB", e); }
    }
}

// ------------------- DAO classes demonstrating Collections & Generics -------------------
class CampaignDAO {
    private final Connection conn;
    private final Map<Integer, Campaign> cache = new ConcurrentHashMap<>(); // caching for faster reads

    public CampaignDAO(Connection conn) { this.conn = conn; }

    public Campaign create(String title, String desc, double goal, int creatorId) throws AppException {
        String sql = "INSERT INTO campaigns (title,description,goal,funded,approved,creator_id) VALUES (?,?,?,?,?,?)";
        try (PreparedStatement pst = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pst.setString(1, title); pst.setString(2, desc); pst.setDouble(3, goal); pst.setDouble(4, 0.0); pst.setInt(5, 0); pst.setInt(6, creatorId);
            pst.executeUpdate();
            try (ResultSet rs = pst.getGeneratedKeys()) {
                if (rs.next()) {
                    int id = rs.getInt(1);
                    Campaign c = new Campaign(id, title, desc, goal, 0.0, false);
                    cache.put(id, c);
                    return c;
                }
            }
        } catch (SQLException e) { throw new AppException("Create campaign failed", e); }
        throw new AppException("Create campaign failed: no id returned");
    }

    public List<Campaign> listAll() throws AppException {
        String sql = "SELECT id, title, description, goal, funded, approved FROM campaigns";
        List<Campaign> result = new ArrayList<>();
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                Campaign c = new Campaign(rs.getInt("id"), rs.getString("title"), rs.getString("description"), rs.getDouble("goal"), rs.getDouble("funded"), rs.getInt("approved") == 1);
                cache.put(c.getId(), c);
                result.add(c);
            }
        } catch (SQLException e) { throw new AppException("List campaigns failed", e); }
        return result;
    }

    public synchronized void addDonation(int campaignId, int userId, double amount) throws AppException {
        // perform within a transaction
        String ins = "INSERT INTO donations (campaign_id,user_id,amount) VALUES (?,?,?)";
        String upd = "UPDATE campaigns SET funded = funded + ? WHERE id = ?";
        try {
            conn.setAutoCommit(false);
            try (PreparedStatement pst = conn.prepareStatement(ins)) {
                pst.setInt(1, campaignId); pst.setInt(2, userId); pst.setDouble(3, amount); pst.executeUpdate();
            }
            try (PreparedStatement pst2 = conn.prepareStatement(upd)) {
                pst2.setDouble(1, amount); pst2.setInt(2, campaignId); pst2.executeUpdate();
            }
            conn.commit();

            // update cache if present
            Campaign c = cache.get(campaignId);
            if (c != null) c.addFunds(amount); // uses synchronized method
        } catch (SQLException e) {
            try { conn.rollback(); } catch (SQLException ex) { /* ignore */ }
            throw new AppException("Donation failed", e);
        } finally {
            try { conn.setAutoCommit(true); } catch (SQLException ignored) {}
        }
    }

    public void setApproved(int campaignId, boolean approved) throws AppException {
        String sql = "UPDATE campaigns SET approved = ? WHERE id = ?";
        try (PreparedStatement pst = conn.prepareStatement(sql)) {
            pst.setInt(1, approved ? 1 : 0);
            pst.setInt(2, campaignId);
            pst.executeUpdate();
            // refresh cache entry if exists
            Campaign c = cache.get(campaignId);
            if (c != null) {
                // not modifying immutable fields in this simple example; skip
            }
        } catch (SQLException e) { throw new AppException("Approve failed", e); }
    }
}

class UserDAO {
    private final Connection conn;
    public UserDAO(Connection conn) { this.conn = conn; }

    public int createUser(String name, String email, boolean isAdmin) throws AppException {
        String sql = "INSERT INTO users (name,email,is_admin) VALUES (?,?,?)";
        try (PreparedStatement pst = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            pst.setString(1, name); pst.setString(2, email); pst.setInt(3, isAdmin ? 1 : 0);
            pst.executeUpdate();
            try (ResultSet rs = pst.getGeneratedKeys()) {
                if (rs.next()) return rs.getInt(1);
            }
        } catch (SQLException e) { throw new AppException("Create user failed", e); }
        throw new AppException("Create user failed: no id returned");
    }

    public List<User> listUsers() throws AppException {
        List<User> out = new ArrayList<>();
        String sql = "SELECT id,name,email,is_admin FROM users";
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                int id = rs.getInt("id"); String name = rs.getString("name"); String email = rs.getString("email"); boolean isAdmin = rs.getInt("is_admin") == 1;
                out.add(isAdmin ? new Admin(id, name, email) : new RegularUser(id, name, email));
            }
        } catch (SQLException e) { throw new AppException("List users failed", e); }
        return out;
    }
}

// ------------------- GUI (Swing) -------------------
class PlatformGUI extends JFrame {
    private final DatabaseHelper db;
    private final CampaignDAO campaignDAO;
    private final UserDAO userDAO;
    private final ExecutorService donationExecutor = Executors.newFixedThreadPool(4); // multithreading

    private final DefaultTableModel campaignTableModel = new DefaultTableModel(new Object[]{"ID","Title","Goal","Funded","%","Approved"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable campaignTable = new JTable(campaignTableModel);

    public PlatformGUI(DatabaseHelper db) throws AppException {
        super("Crowdfunding Platform (Demo)");
        this.db = db; this.campaignDAO = new CampaignDAO(db.getConnection()); this.userDAO = new UserDAO(db.getConnection());
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 600);
        setLocationRelativeTo(null);
        initUI();
        refreshCampaigns();
    }

    private void initUI() {
        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Explore Campaigns", buildExplorePanel());
        tabs.addTab("Create Campaign", buildCreatePanel());
        tabs.addTab("Admin", buildAdminPanel());
        add(tabs, BorderLayout.CENTER);
    }

    private JPanel buildExplorePanel() {
        JPanel p = new JPanel(new BorderLayout());
        campaignTable.setFillsViewportHeight(true);
        JScrollPane sp = new JScrollPane(campaignTable);
        p.add(sp, BorderLayout.CENTER);

        JPanel bottom = new JPanel();
        JButton donateBtn = new JButton("Donate");
        bottom.add(new JLabel("User ID:"));
        JTextField userIdField = new JTextField(5);
        bottom.add(userIdField);
        bottom.add(donateBtn);
        donateBtn.addActionListener(e -> {
            int sel = campaignTable.getSelectedRow();
            if (sel < 0) { JOptionPane.showMessageDialog(this, "Select a campaign first"); return; }
            int campaignId = (int) campaignTableModel.getValueAt(sel, 0);
            String uidText = userIdField.getText().trim();
            if (uidText.isEmpty()) { JOptionPane.showMessageDialog(this, "Enter user id to donate as"); return; }
            int userId;
            try { userId = Integer.parseInt(uidText); } catch (NumberFormatException ex) { JOptionPane.showMessageDialog(this, "Invalid user id"); return; }
            String amtStr = JOptionPane.showInputDialog(this, "Enter donation amount:");
            if (amtStr == null) return;
            double amount;
            try { amount = Double.parseDouble(amtStr); if (amount <= 0) throw new NumberFormatException(); }
            catch (NumberFormatException ex) { JOptionPane.showMessageDialog(this, "Invalid amount"); return; }

            // process donation asynchronously but update DB safely
            donationExecutor.submit(() -> {
                try {
                    campaignDAO.addDonation(campaignId, userId, amount);
                    SwingUtilities.invokeLater(() -> {
                        try { refreshCampaigns(); JOptionPane.showMessageDialog(this, "Donation successful"); }
                        catch (AppException ex) { JOptionPane.showMessageDialog(this, "Error refreshing: " + ex.getMessage()); }
                    });
                } catch (AppException ex) {
                    SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Donation failed: " + ex.getMessage()));
                }
            });
        });

        p.add(bottom, BorderLayout.SOUTH);
        return p;
    }

    private JPanel buildCreatePanel() {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints(); c.insets = new Insets(6,6,6,6); c.anchor = GridBagConstraints.WEST;

        c.gridx = 0; c.gridy = 0; p.add(new JLabel("Title:"), c);
        c.gridx = 1; JTextField titleField = new JTextField(30); p.add(titleField, c);
        c.gridx = 0; c.gridy = 1; p.add(new JLabel("Description:"), c);
        c.gridx = 1; JTextArea descArea = new JTextArea(5,30); p.add(new JScrollPane(descArea), c);
        c.gridx = 0; c.gridy = 2; p.add(new JLabel("Goal:"), c);
        c.gridx = 1; JTextField goalField = new JTextField(10); p.add(goalField, c);
        c.gridx = 0; c.gridy = 3; p.add(new JLabel("Creator User ID:"), c);
        c.gridx = 1; JTextField creatorId = new JTextField(5); p.add(creatorId, c);

        c.gridx = 1; c.gridy = 4; JButton createBtn = new JButton("Create Campaign"); p.add(createBtn, c);
        createBtn.addActionListener(e -> {
            String title = titleField.getText().trim(); String desc = descArea.getText().trim(); String g = goalField.getText().trim(); String uid = creatorId.getText().trim();
            if (title.isEmpty() || desc.isEmpty() || g.isEmpty() || uid.isEmpty()) { JOptionPane.showMessageDialog(this, "Fill all fields"); return; }
            double goal; int u;
            try { goal = Double.parseDouble(g); u = Integer.parseInt(uid); if (goal <= 0) throw new NumberFormatException(); }
            catch (NumberFormatException ex) { JOptionPane.showMessageDialog(this, "Invalid numbers"); return; }
            try {
                campaignDAO.create(title, desc, goal, u);
                refreshCampaigns();
                JOptionPane.showMessageDialog(this, "Campaign created (pending admin approval)");
                titleField.setText(""); descArea.setText(""); goalField.setText(""); creatorId.setText("");
            } catch (AppException ex) { JOptionPane.showMessageDialog(this, "Create failed: " + ex.getMessage()); }
        });
        return p;
    }

    private JPanel buildAdminPanel() {
        JPanel p = new JPanel(new BorderLayout());
        JPanel top = new JPanel();
        JButton refreshUsers = new JButton("Refresh Users");
        JButton approveBtn = new JButton("Approve Selected Campaign");
        top.add(refreshUsers); top.add(approveBtn);
        p.add(top, BorderLayout.NORTH);

        refreshUsers.addActionListener(e -> {
            try { List<User> users = userDAO.listUsers(); StringBuilder sb = new StringBuilder(); for (User u : users) sb.append(u.getId()).append(':').append(u.getName()).append(" ("+u.role()+")\n"); JOptionPane.showMessageDialog(this, sb.toString(), "Users", JOptionPane.INFORMATION_MESSAGE); }
            catch (AppException ex) { JOptionPane.showMessageDialog(this, "Failed to list users: " + ex.getMessage()); }
        });

        approveBtn.addActionListener(e -> {
            int sel = campaignTable.getSelectedRow(); if (sel < 0) { JOptionPane.showMessageDialog(this, "Select a campaign to approve"); return; }
            int campaignId = (int) campaignTableModel.getValueAt(sel, 0);
            // in demo we assume Admin id = 1
            Admin admin = new Admin(1, "Administrator", "admin@platform.local");
            donationExecutor.submit(() -> {
                try {
                    admin.approveCampaign(campaignDAO, campaignId);
                    SwingUtilities.invokeLater(() -> { try { refreshCampaigns(); JOptionPane.showMessageDialog(this, "Campaign approved"); } catch (AppException ex) { JOptionPane.showMessageDialog(this, "Error refreshing: " + ex.getMessage()); } });
                } catch (AppException ex) { SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(this, "Approve failed: " + ex.getMessage())); }
            });
        });

        p.add(new JScrollPane(campaignTable), BorderLayout.CENTER);
        return p;
    }

    private void refreshCampaigns() throws AppException {
        campaignTableModel.setRowCount(0);
        List<Campaign> list = campaignDAO.listAll();
        for (Campaign c : list) {
            campaignTableModel.addRow(new Object[]{c.getId(), c.getTitle(), c.getGoal(), c.getFunded(), String.format("%.1f", c.percentComplete()), c.isApproved()});
        }
    }
}

/*
Notes on where rubric features appear in code:
- OOP: User base class, RegularUser/Admin subclasses, Notifiable interface, Campaign class encapsulation, custom AppException.
- Collections & Generics: List<User>, List<Campaign>, Map<Integer,Campaign> cache, DAO methods return generics.
- Multithreading & Synchronization: donationExecutor threadpool; Campaign.addFunds() is synchronized; addDonation() uses DB transaction and synchronized update.
- DB classes: DatabaseHelper, CampaignDAO, UserDAO show separation of concerns and database operations.
- JDBC: Uses sqlite via JDBC URL; prepared statements; transactions.
*/
