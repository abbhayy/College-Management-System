import java.lang.reflect.Proxy;
import java.sql.*;
import java.util.*;
import javax.sql.rowset.*;
import javax.swing.table.TableModel;

/** Dependency-free regression tests. Run with java -ea AuditTests. */
public final class AuditTests {
    private static int passed;
    @FunctionalInterface interface Check { void run() throws Exception; }

    private static void check(String name, Check test) throws Exception {
        test.run();
        passed++;
        System.out.println("PASS " + name);
    }
    private static void require(boolean condition) {
        if (!condition) throw new AssertionError("Regression check failed");
    }

    private static Object defaultValue(Class<?> type) {
        if (type == boolean.class) return false;
        if (type == int.class) return 0;
        if (type == long.class) return 0L;
        return null;
    }

    private static Connection fakeDb(List<String> trace, Map<Integer,Object> values, boolean fail) {
        PreparedStatement statement = (PreparedStatement) Proxy.newProxyInstance(
            AuditTests.class.getClassLoader(), new Class<?>[]{PreparedStatement.class},
            (proxy, method, args) -> {
                switch(method.getName()) {
                    case "setObject": values.put((Integer) args[0], args[1]); return null;
                    case "executeUpdate": trace.add("execute"); if (fail) throw new SQLException("test exception"); return 1;
                    case "close": trace.add("statement closed"); return null;
                    default: return defaultValue(method.getReturnType());
                }
            });
        return (Connection) Proxy.newProxyInstance(AuditTests.class.getClassLoader(),
            new Class<?>[]{Connection.class}, (proxy, method, args) -> {
                switch(method.getName()) {
                    case "prepareStatement": trace.add((String)args[0]); return statement;
                    case "setAutoCommit": trace.add("autoCommit=" + args[0]); return null;
                    case "commit": trace.add("commit"); return null;
                    case "rollback": trace.add("rollback"); return null;
                    case "close": trace.add("connection closed"); return null;
                    default: return defaultValue(method.getReturnType());
                }
            });
    }
    public static void main(String[] args) throws Exception {
        char[] sample = "sample-test-password".toCharArray();
        String hash = Auth.hash(sample);
        check("salted SHA-256 PBKDF2 password format", () -> {
            require(hash.startsWith("pbkdf2-sha256$600000$"));
            require(!hash.contains(new String(sample)));
        });
        check("correct password verifies", () -> require(Auth.verify(sample, hash)));
        check("wrong password rejected", () -> require(!Auth.verify("incorrect".toCharArray(), hash)));
        check("unique random salts", () -> require(!hash.equals(Auth.hash(sample))));
        check("plaintext legacy credentials rejected", () -> require(!Auth.verify(sample, new String(sample))));
        check("malformed password hashes rejected", () -> require(!Auth.verify(sample, "pbkdf2-sha256$invalid")));
        check("untrusted iteration count capped", () -> require(!Auth.verify(sample, hash.replace("$600000$", "$99999999$"))));
        check("blank login rejected without database", () -> require(!Auth.authenticate("", sample)));
        check("parameter binding preserves literal input", () -> {
            List<String> trace = new ArrayList<>();
            Map<Integer,Object> params = new HashMap<>();
            String quotedName = "O'Connor";
            Connection db = fakeDb(trace, params, false);
            require(conn.update(db, "UPDATE student1 SET name = ? WHERE rollno = ?", quotedName, "S-1") == 1);
            require(params.get(1).equals(quotedName) && params.get(2).equals("S-1"));
            require(trace.contains("UPDATE student1 SET name = ? WHERE rollno = ?"));
            require(trace.contains("statement closed"));
        });
        check("statement closed after failed update", () -> {
            List<String> trace = new ArrayList<>();
            try { conn.update(fakeDb(trace, new HashMap<>(), true), "UPDATE test SET name = ?", "a");
                throw new AssertionError("Expected SQLException");
            } catch (SQLException expected) { require(trace.contains("statement closed")); }
        });
        check("transaction commits both operations", () -> {
            List<String> trace = new ArrayList<>();
            conn.transaction(fakeDb(trace, new HashMap<>(), false), db -> {
                conn.update(db, "INSERT INTO subject VALUES (?)", "x");
                conn.update(db, "INSERT INTO marks VALUES (?)", "y");
            });
            require(Collections.frequency(trace, "execute") == 2);
            require(trace.contains("commit") && !trace.contains("rollback"));
        });
        check("failed transaction rolls back", () -> {
            List<String> trace = new ArrayList<>();
            try { conn.transaction(fakeDb(trace, new HashMap<>(), true), db -> conn.update(db, "INSERT INTO marks VALUES (?)", "x"));
                throw new AssertionError("Expected SQLException");
            } catch (SQLException expected) { require(trace.contains("rollback") && !trace.contains("commit")); }
        });
        check("bundled MySQL connector loads", () -> require(
                DriverManager.getDriver("jdbc:mysql://localhost:3306/collegemanagementsystem") != null));
        check("bundled table model handles disconnected rows", () -> {
            RowSetMetaDataImpl md = new RowSetMetaDataImpl();
            md.setColumnCount(1); md.setColumnName(1, "name"); md.setColumnType(1, Types.VARCHAR);
            CachedRowSet rs = RowSetProvider.newFactory().createCachedRowSet();
            rs.setMetaData(md); rs.moveToInsertRow(); rs.updateString(1, "Demo"); rs.insertRow();
            rs.moveToCurrentRow(); rs.beforeFirst();
            TableModel model = net.proteanit.sql.DbUtils.resultSetToTableModel(rs);
            require(model.getRowCount() == 1 && "Demo".equals(model.getValueAt(0, 0)));
        });
        check("Swing image resources available", () -> {
            for (String path : List.of("icons/BU.jpg", "icons/loginBU.jpg", "icons/college.jpg", "icons/test.jpg", "icons/fee.jpg"))
                require(AuditTests.class.getClassLoader().getResource(path) != null);
        });
        Arrays.fill(sample, '\0');
        System.out.println("PASS " + passed + " regression checks");
    }
}
