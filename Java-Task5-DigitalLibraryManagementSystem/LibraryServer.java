import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.*;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class LibraryServer {
    private static final String DB_URL = "jdbc:sqlite:library.db";
    private static final Map<String, String[]> sessions = new HashMap<>(); // token -> [username, role]

    public static void main(String[] args) throws Exception {
        initDatabase();

        HttpServer server = HttpServer.create(new InetSocketAddress(8080), 0);
        server.createContext("/", LibraryServer::handleHome);
        server.createContext("/login", LibraryServer::handleLogin);
        server.createContext("/register", LibraryServer::handleRegister);
        server.createContext("/logout", LibraryServer::handleLogout);

        // user routes
        server.createContext("/user", LibraryServer::handleUserDashboard);
        server.createContext("/issue", LibraryServer::handleIssueBook);
        server.createContext("/return", LibraryServer::handleReturnBook);
        server.createContext("/reserve", LibraryServer::handleReserveBook);
        server.createContext("/query", LibraryServer::handleSendQuery);

        // admin routes
        server.createContext("/admin", LibraryServer::handleAdminDashboard);
        server.createContext("/admin/add-book", LibraryServer::handleAddBook);
        server.createContext("/admin/edit-book", LibraryServer::handleEditBook);
        server.createContext("/admin/delete-book", LibraryServer::handleDeleteBook);
        server.createContext("/admin/delete-member", LibraryServer::handleDeleteMember);
        server.createContext("/admin/pay-fine", LibraryServer::handlePayFine);

        server.setExecutor(null);
        System.out.println("Library Management System running at http://localhost:8080");
        server.start();
    }

    private static void initDatabase() throws SQLException {
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement st = conn.createStatement()) {
            st.execute("CREATE TABLE IF NOT EXISTS users (username TEXT PRIMARY KEY, password TEXT NOT NULL, role TEXT NOT NULL)");
            st.execute("CREATE TABLE IF NOT EXISTS books (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, author TEXT, isbn TEXT, category TEXT, quantity INTEGER)");
            st.execute("CREATE TABLE IF NOT EXISTS issues (id INTEGER PRIMARY KEY AUTOINCREMENT, book_id INTEGER, username TEXT, issue_date TEXT, due_date TEXT, return_date TEXT, fine INTEGER DEFAULT 0, fine_paid INTEGER DEFAULT 0)");
            st.execute("CREATE TABLE IF NOT EXISTS reservations (id INTEGER PRIMARY KEY AUTOINCREMENT, book_id INTEGER, username TEXT, reserved_date TEXT)");
            st.execute("CREATE TABLE IF NOT EXISTS queries (id INTEGER PRIMARY KEY AUTOINCREMENT, username TEXT, message TEXT, created_at TEXT)");

            // default admin and sample user + books
            st.execute("INSERT OR IGNORE INTO users VALUES ('admin', 'admin123', 'ADMIN')");
            st.execute("INSERT OR IGNORE INTO users VALUES ('student', 'student123', 'USER')");

            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM books")) {
                if (rs.next() && rs.getInt(1) == 0) {
                    st.execute("INSERT INTO books (title, author, isbn, category, quantity) VALUES ('Clean Code', 'Robert C. Martin', '9780132350884', 'Programming', 3)");
                    st.execute("INSERT INTO books (title, author, isbn, category, quantity) VALUES ('Effective Java', 'Joshua Bloch', '9780134685991', 'Programming', 2)");
                    st.execute("INSERT INTO books (title, author, isbn, category, quantity) VALUES ('Atomic Habits', 'James Clear', '9780735211292', 'Self-Help', 4)");
                    st.execute("INSERT INTO books (title, author, isbn, category, quantity) VALUES ('The Alchemist', 'Paulo Coelho', '9780062315007', 'Fiction', 1)");
                }
            }
        }
    }

    private static void handleHome(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session != null) {
            redirect(ex, session[1].equals("ADMIN") ? "/admin" : "/user");
            return;
        }
        String body = "<h1>Digital Library Management System</h1>"
                + "<div class='card'><h2>Login</h2>"
                + "<form method='post' action='/login'>"
                + "<input name='username' placeholder='Username' required> "
                + "<input type='password' name='password' placeholder='Password' required> "
                + "<button type='submit'>Login</button></form>"
                + "<p><small>Demo Admin: admin / admin123 | Demo User: student / student123</small></p></div>"
                + "<div class='card'><h2>New User Registration</h2>"
                + "<form method='post' action='/register'>"
                + "<input name='username' placeholder='Choose username' required> "
                + "<input type='password' name='password' placeholder='Choose password' required> "
                + "<button type='submit'>Register</button></form></div>";
        sendHtml(ex, page("Library Login", body));
    }

    private static void handleLogin(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equalsIgnoreCase("POST")) {
            redirect(ex, "/");
            return;
        }
        Map<String, String> form = parseForm(ex);
        String user = form.getOrDefault("username", "").trim();
        String pass = form.getOrDefault("password", "");

        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement("SELECT role FROM users WHERE username=? AND password=?")) {
            ps.setString(1, user);
            ps.setString(2, pass);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    String role = rs.getString("role");
                    String token = UUID.randomUUID().toString();
                    sessions.put(token, new String[]{user, role});
                    ex.getResponseHeaders().add("Set-Cookie", "SID=" + token + "; Path=/");
                    redirect(ex, role.equals("ADMIN") ? "/admin" : "/user");
                    return;
                }
            }
        } catch (SQLException ignored) {}

        sendHtml(ex, page("Login Failed", "<p>Invalid credentials.</p><a href='/'>Back to Login</a>"));
    }

    private static void handleRegister(HttpExchange ex) throws IOException {
        if (!ex.getRequestMethod().equalsIgnoreCase("POST")) {
            redirect(ex, "/");
            return;
        }
        Map<String, String> form = parseForm(ex);
        String user = form.getOrDefault("username", "").trim();
        String pass = form.getOrDefault("password", "");

        if (user.isEmpty() || pass.isEmpty()) {
            sendHtml(ex, page("Error", "<p>Fields cannot be empty.</p><a href='/'>Back</a>"));
            return;
        }

        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement("INSERT INTO users (username, password, role) VALUES (?, ?, 'USER')")) {
            ps.setString(1, user);
            ps.setString(2, pass);
            ps.executeUpdate();
            sendHtml(ex, page("Registered", "<p>Account created! You can now log in.</p><a href='/'>Go to Login</a>"));
        } catch (SQLException e) {
            sendHtml(ex, page("Error", "<p>Username already exists.</p><a href='/'>Back</a>"));
        }
    }

    private static void handleLogout(HttpExchange ex) throws IOException {
        String sid = getCookie(ex, "SID");
        if (sid != null) sessions.remove(sid);
        ex.getResponseHeaders().add("Set-Cookie", "SID=; Path=/; Max-Age=0");
        redirect(ex, "/");
    }

    private static void handleUserDashboard(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session == null) { redirect(ex, "/"); return; }
        String username = session[0];

        Map<String, String> queryParams = parseQuery(ex.getRequestURI().getRawQuery());
        String search = queryParams.getOrDefault("q", "").trim();
        String category = queryParams.getOrDefault("cat", "").trim();

        StringBuilder sb = new StringBuilder();
        sb.append("<div class='topbar'><span>Logged in as <b>").append(esc(username)).append("</b></span>")
          .append("<a href='/logout'>Logout</a></div>");

        // Search & category filter
        sb.append("<div class='card'><h2>Browse & Search Books</h2>")
          .append("<form method='get' action='/user'>")
          .append("<input name='q' placeholder='Search title or author' value='").append(esc(search)).append("'> ")
          .append("<input name='cat' placeholder='Category' value='").append(esc(category)).append("'> ")
          .append("<button type='submit'>Filter</button> <a href='/user'>Reset</a></form><br>");

        sb.append("<table><tr><th>Title</th><th>Author</th><th>ISBN</th><th>Category</th><th>Available</th><th>Action</th></tr>");
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT * FROM books WHERE (title LIKE ? OR author LIKE ?) AND category LIKE ?")) {
            ps.setString(1, "%" + search + "%");
            ps.setString(2, "%" + search + "%");
            ps.setString(3, "%" + category + "%");
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int id = rs.getInt("id");
                    int qty = rs.getInt("quantity");
                    sb.append("<tr><td>").append(esc(rs.getString("title"))).append("</td>")
                      .append("<td>").append(esc(rs.getString("author"))).append("</td>")
                      .append("<td>").append(esc(rs.getString("isbn"))).append("</td>")
                      .append("<td>").append(esc(rs.getString("category"))).append("</td>")
                      .append("<td>").append(qty).append("</td><td>");
                    if (qty > 0) {
                        sb.append("<form class='inline' method='post' action='/issue'><input type='hidden' name='bookId' value='")
                          .append(id).append("'><button type='submit'>Issue</button></form>");
                    } else {
                        sb.append("<form class='inline' method='post' action='/reserve'><input type='hidden' name='bookId' value='")
                          .append(id).append("'><button type='submit'>Reserve</button></form>");
                    }
                    sb.append("</td></tr>");
                }
            }
        } catch (SQLException e) {
            sb.append("<tr><td colspan='6'>Error loading books</td></tr>");
        }
        sb.append("</table></div>");

        // User's issued books
        sb.append("<div class='card'><h2>My Issued Books</h2>")
          .append("<table><tr><th>Book</th><th>Issue Date</th><th>Due Date</th><th>Status / Fine</th><th>Action</th></tr>");
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT i.*, b.title FROM issues i JOIN books b ON i.book_id = b.id WHERE i.username=? ORDER BY i.id DESC")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int issueId = rs.getInt("id");
                    String retDate = rs.getString("return_date");
                    int fine = rs.getInt("fine");
                    boolean paid = rs.getInt("fine_paid") == 1;
                    sb.append("<tr><td>").append(esc(rs.getString("title"))).append("</td>")
                      .append("<td>").append(rs.getString("issue_date")).append("</td>")
                      .append("<td>").append(rs.getString("due_date")).append("</td>");
                    if (retDate == null) {
                        sb.append("<td>Active</td><td><form class='inline' method='post' action='/return'><input type='hidden' name='issueId' value='")
                          .append(issueId).append("'><button type='submit'>Return</button></form></td>");
                    } else {
                        sb.append("<td>Returned on ").append(retDate)
                          .append(fine > 0 ? " | Fine: Rs." + fine + (paid ? " (Paid)" : " (Unpaid)") : "")
                          .append("</td><td>-</td>");
                    }
                    sb.append("</tr>");
                }
            }
        } catch (SQLException ignored) {}
        sb.append("</table></div>");

        // Advance bookings
        sb.append("<div class='card'><h2>My Advance Bookings</h2><ul>");
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement(
                     "SELECT r.reserved_date, b.title FROM reservations r JOIN books b ON r.book_id = b.id WHERE r.username=?")) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    sb.append("<li>").append(esc(rs.getString("title"))).append(" (Reserved on ").append(rs.getString("reserved_date")).append(")</li>");
                }
            }
        } catch (SQLException ignored) {}
        sb.append("</ul></div>");

        // Contact / Query form
        sb.append("<div class='card'><h2>Contact Librarian / Query</h2>")
          .append("<form method='post' action='/query'>")
          .append("<textarea name='message' rows='3' cols='50' placeholder='Write your query...' required></textarea><br><br>")
          .append("<button type='submit'>Send Query</button></form></div>");

        sendHtml(ex, page("User Dashboard", sb.toString()));
    }

    private static void handleIssueBook(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session == null || !ex.getRequestMethod().equalsIgnoreCase("POST")) { redirect(ex, "/"); return; }
        int bookId = Integer.parseInt(parseForm(ex).get("bookId"));

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            conn.setAutoCommit(false);
            try (PreparedStatement upd = conn.prepareStatement("UPDATE books SET quantity = quantity - 1 WHERE id=? AND quantity > 0")) {
                upd.setInt(1, bookId);
                if (upd.executeUpdate() > 0) {
                    try (PreparedStatement ins = conn.prepareStatement(
                            "INSERT INTO issues (book_id, username, issue_date, due_date) VALUES (?, ?, ?, ?)")) {
                        LocalDate today = LocalDate.now();
                        ins.setInt(1, bookId);
                        ins.setString(2, session[0]);
                        ins.setString(3, today.toString());
                        ins.setString(4, today.plusDays(14).toString());
                        ins.executeUpdate();
                    }
                }
            }
            conn.commit();
        } catch (SQLException ignored) {}
        redirect(ex, "/user");
    }

    private static void handleReturnBook(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session == null || !ex.getRequestMethod().equalsIgnoreCase("POST")) { redirect(ex, "/"); return; }
        int issueId = Integer.parseInt(parseForm(ex).get("issueId"));

        try (Connection conn = DriverManager.getConnection(DB_URL)) {
            conn.setAutoCommit(false);
            try (PreparedStatement ps = conn.prepareStatement("SELECT book_id, due_date FROM issues WHERE id=? AND username=? AND return_date IS NULL")) {
                ps.setInt(1, issueId);
                ps.setString(2, session[0]);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        int bookId = rs.getInt("book_id");
                        LocalDate due = LocalDate.parse(rs.getString("due_date"));
                        LocalDate today = LocalDate.now();
                        long overdueDays = ChronoUnit.DAYS.between(due, today);
                        int fine = overdueDays > 0 ? (int) overdueDays * 5 : 0; // Rs. 5 per day

                        try (PreparedStatement updIssue = conn.prepareStatement("UPDATE issues SET return_date=?, fine=? WHERE id=?")) {
                            updIssue.setString(1, today.toString());
                            updIssue.setInt(2, fine);
                            updIssue.setInt(3, issueId);
                            updIssue.executeUpdate();
                        }
                        try (PreparedStatement updBook = conn.prepareStatement("UPDATE books SET quantity = quantity + 1 WHERE id=?")) {
                            updBook.setInt(1, bookId);
                            updBook.executeUpdate();
                        }
                    }
                }
            }
            conn.commit();
        } catch (SQLException ignored) {}
        redirect(ex, "/user");
    }

    private static void handleReserveBook(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session == null || !ex.getRequestMethod().equalsIgnoreCase("POST")) { redirect(ex, "/"); return; }
        int bookId = Integer.parseInt(parseForm(ex).get("bookId"));

        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement("INSERT INTO reservations (book_id, username, reserved_date) VALUES (?, ?, ?)")) {
            ps.setInt(1, bookId);
            ps.setString(2, session[0]);
            ps.setString(3, LocalDate.now().toString());
            ps.executeUpdate();
        } catch (SQLException ignored) {}
        redirect(ex, "/user");
    }

    private static void handleSendQuery(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session == null || !ex.getRequestMethod().equalsIgnoreCase("POST")) { redirect(ex, "/"); return; }
        String msg = parseForm(ex).getOrDefault("message", "").trim();
        if (!msg.isEmpty()) {
            try (Connection conn = DriverManager.getConnection(DB_URL);
                 PreparedStatement ps = conn.prepareStatement("INSERT INTO queries (username, message, created_at) VALUES (?, ?, ?)")) {
                ps.setString(1, session[0]);
                ps.setString(2, msg);
                ps.setString(3, LocalDate.now().toString());
                ps.executeUpdate();
            } catch (SQLException ignored) {}
        }
        redirect(ex, "/user");
    }

    private static void handleAdminDashboard(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session == null || !session[1].equals("ADMIN")) { redirect(ex, "/"); return; }

        StringBuilder sb = new StringBuilder();
        sb.append("<div class='topbar'><span>Admin Panel (<b>").append(esc(session[0])).append("</b>)</span>")
          .append("<a href='/logout'>Logout</a></div>");

        // Add Book
        sb.append("<div class='card'><h2>Add New Book</h2>")
          .append("<form method='post' action='/admin/add-book'>")
          .append("<input name='title' placeholder='Title' required> ")
          .append("<input name='author' placeholder='Author' required> ")
          .append("<input name='isbn' placeholder='ISBN' required> ")
          .append("<input name='category' placeholder='Category' required> ")
          .append("<input type='number' name='quantity' placeholder='Qty' min='1' value='1' required> ")
          .append("<button type='submit'>Add Book</button></form></div>");

        // Manage Books
        sb.append("<div class='card'><h2>Book Catalogue</h2>")
          .append("<table><tr><th>ID</th><th>Title</th><th>Author</th><th>ISBN</th><th>Category</th><th>Qty</th><th>Actions</th></tr>");
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM books")) {
            while (rs.next()) {
                int id = rs.getInt("id");
                sb.append("<tr><form method='post' action='/admin/edit-book'>")
                  .append("<td>").append(id).append("<input type='hidden' name='id' value='").append(id).append("'></td>")
                  .append("<td><input name='title' value='").append(esc(rs.getString("title"))).append("'></td>")
                  .append("<td><input name='author' value='").append(esc(rs.getString("author"))).append("'></td>")
                  .append("<td><input name='isbn' value='").append(esc(rs.getString("isbn"))).append("'></td>")
                  .append("<td><input name='category' value='").append(esc(rs.getString("category"))).append("'></td>")
                  .append("<td><input type='number' name='quantity' min='0' value='").append(rs.getInt("quantity")).append("' style='width:60px'></td>")
                  .append("<td><button type='submit'>Save</button></form> ")
                  .append("<form class='inline' method='post' action='/admin/delete-book'><input type='hidden' name='id' value='").append(id)
                  .append("'><button type='submit'>Delete</button></form></td></tr>");
            }
        } catch (SQLException ignored) {}
        sb.append("</table></div>");

        // Issued Books & Fines
        sb.append("<div class='card'><h2>Issued Books & Fines</h2>")
          .append("<table><tr><th>User</th><th>Book</th><th>Issue Date</th><th>Due Date</th><th>Return Date</th><th>Fine</th><th>Action</th></tr>");
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT i.*, b.title FROM issues i JOIN books b ON i.book_id=b.id ORDER BY i.id DESC")) {
            while (rs.next()) {
                int issueId = rs.getInt("id");
                int fine = rs.getInt("fine");
                boolean paid = rs.getInt("fine_paid") == 1;
                sb.append("<tr><td>").append(esc(rs.getString("username"))).append("</td>")
                  .append("<td>").append(esc(rs.getString("title"))).append("</td>")
                  .append("<td>").append(rs.getString("issue_date")).append("</td>")
                  .append("<td>").append(rs.getString("due_date")).append("</td>")
                  .append("<td>").append(rs.getString("return_date") == null ? "Not returned" : rs.getString("return_date")).append("</td>")
                  .append("<td>Rs. ").append(fine).append(fine > 0 ? (paid ? " (Paid)" : " (Unpaid)") : "").append("</td><td>");
                if (fine > 0 && !paid) {
                    sb.append("<form class='inline' method='post' action='/admin/pay-fine'><input type='hidden' name='issueId' value='")
                      .append(issueId).append("'><button type='submit'>Mark Paid</button></form>");
                } else {
                    sb.append("-");
                }
                sb.append("</td></tr>");
            }
        } catch (SQLException ignored) {}
        sb.append("</table></div>");

        // Members
        sb.append("<div class='card'><h2>Registered Members</h2>")
          .append("<table><tr><th>Username</th><th>Role</th><th>Action</th></tr>");
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT username, role FROM users")) {
            while (rs.next()) {
                String u = rs.getString("username");
                String r = rs.getString("role");
                sb.append("<tr><td>").append(esc(u)).append("</td><td>").append(r).append("</td><td>");
                if (!r.equals("ADMIN")) {
                    sb.append("<form class='inline' method='post' action='/admin/delete-member'><input type='hidden' name='username' value='")
                      .append(esc(u)).append("'><button type='submit'>Remove</button></form>");
                } else {
                    sb.append("-");
                }
                sb.append("</td></tr>");
            }
        } catch (SQLException ignored) {}
        sb.append("</table></div>");

        // Queries
        sb.append("<div class='card'><h2>User Queries</h2><ul>");
        try (Connection conn = DriverManager.getConnection(DB_URL);
             Statement st = conn.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM queries ORDER BY id DESC")) {
            while (rs.next()) {
                sb.append("<li><b>").append(esc(rs.getString("username"))).append("</b> (")
                  .append(rs.getString("created_at")).append("): ")
                  .append(esc(rs.getString("message"))).append("</li>");
            }
        } catch (SQLException ignored) {}
        sb.append("</ul></div>");

        sendHtml(ex, page("Admin Dashboard", sb.toString()));
    }

    private static void handleAddBook(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session == null || !session[1].equals("ADMIN")) { redirect(ex, "/"); return; }
        Map<String, String> f = parseForm(ex);
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement("INSERT INTO books (title, author, isbn, category, quantity) VALUES (?, ?, ?, ?, ?)")) {
            ps.setString(1, f.get("title"));
            ps.setString(2, f.get("author"));
            ps.setString(3, f.get("isbn"));
            ps.setString(4, f.get("category"));
            ps.setInt(5, Integer.parseInt(f.get("quantity")));
            ps.executeUpdate();
        } catch (Exception ignored) {}
        redirect(ex, "/admin");
    }

    private static void handleEditBook(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session == null || !session[1].equals("ADMIN")) { redirect(ex, "/"); return; }
        Map<String, String> f = parseForm(ex);
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement("UPDATE books SET title=?, author=?, isbn=?, category=?, quantity=? WHERE id=?")) {
            ps.setString(1, f.get("title"));
            ps.setString(2, f.get("author"));
            ps.setString(3, f.get("isbn"));
            ps.setString(4, f.get("category"));
            ps.setInt(5, Integer.parseInt(f.get("quantity")));
            ps.setInt(6, Integer.parseInt(f.get("id")));
            ps.executeUpdate();
        } catch (Exception ignored) {}
        redirect(ex, "/admin");
    }

    private static void handleDeleteBook(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session == null || !session[1].equals("ADMIN")) { redirect(ex, "/"); return; }
        Map<String, String> f = parseForm(ex);
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement("DELETE FROM books WHERE id=?")) {
            ps.setInt(1, Integer.parseInt(f.get("id")));
            ps.executeUpdate();
        } catch (Exception ignored) {}
        redirect(ex, "/admin");
    }

    private static void handleDeleteMember(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session == null || !session[1].equals("ADMIN")) { redirect(ex, "/"); return; }
        Map<String, String> f = parseForm(ex);
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement("DELETE FROM users WHERE username=? AND role='USER'")) {
            ps.setString(1, f.get("username"));
            ps.executeUpdate();
        } catch (Exception ignored) {}
        redirect(ex, "/admin");
    }

    private static void handlePayFine(HttpExchange ex) throws IOException {
        String[] session = getSession(ex);
        if (session == null || !session[1].equals("ADMIN")) { redirect(ex, "/"); return; }
        Map<String, String> f = parseForm(ex);
        try (Connection conn = DriverManager.getConnection(DB_URL);
             PreparedStatement ps = conn.prepareStatement("UPDATE issues SET fine_paid=1 WHERE id=?")) {
            ps.setInt(1, Integer.parseInt(f.get("issueId")));
            ps.executeUpdate();
        } catch (Exception ignored) {}
        redirect(ex, "/admin");
    }

    // --- helpers ---

    private static String[] getSession(HttpExchange ex) {
        String sid = getCookie(ex, "SID");
        return sid != null ? sessions.get(sid) : null;
    }

    private static String getCookie(HttpExchange ex, String name) {
        String header = ex.getRequestHeaders().getFirst("Cookie");
        if (header == null) return null;
        for (String part : header.split(";")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length == 2 && kv[0].equals(name)) {
                return kv[1];
            }
        }
        return null;
    }

    private static Map<String, String> parseForm(HttpExchange ex) throws IOException {
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        return parseQuery(body);
    }

    private static Map<String, String> parseQuery(String raw) {
        Map<String, String> map = new HashMap<>();
        if (raw == null || raw.isEmpty()) return map;
        for (String pair : raw.split("&")) {
            String[] kv = pair.split("=", 2);
            String k = URLDecoder.decode(kv[0], StandardCharsets.UTF_8);
            String v = kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "";
            map.put(k, v);
        }
        return map;
    }

    private static void redirect(HttpExchange ex, String location) throws IOException {
        ex.getResponseHeaders().set("Location", location);
        ex.sendResponseHeaders(302, -1);
        ex.close();
    }

    private static void sendHtml(HttpExchange ex, String html) throws IOException {
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", "text/html; charset=UTF-8");
        ex.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("'", "&#39;");
    }

    private static String page(String title, String content) {
        return "<!DOCTYPE html><html><head><meta charset='UTF-8'><title>" + esc(title) + "</title>"
                + "<style>"
                + "body{font-family:sans-serif;max-width:960px;margin:24px auto;padding:0 16px;background:#f7f7f7;color:#222;}"
                + ".card{background:#fff;padding:16px;margin-bottom:16px;border:1px solid #ddd;border-radius:4px;}"
                + ".topbar{display:flex;justify-content:space-between;margin-bottom:16px;}"
                + "table{width:100%;border-collapse:collapse;}th,td{border:1px solid #ddd;padding:6px;text-align:left;}"
                + "th{background:#eee;}form.inline{display:inline;}input,button{padding:5px 8px;}"
                + "</style></head><body>" + content + "</body></html>";
    }
}
