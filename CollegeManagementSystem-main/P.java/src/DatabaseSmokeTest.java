import java.sql.ResultSet;

/** Only for a disposable CMS test database created by CI. */
public final class DatabaseSmokeTest {
    public static void main(String[] args) throws Exception {
        String url = System.getenv("CMS_DB_URL");
        if (!"1".equals(System.getenv("CMS_TEST_DB")) || url == null
                || !url.matches("jdbc:mysql://[^/]+/cms_test(?:\\?.*)?")) {
            throw new IllegalStateException("Run only against the disposable cms_test database with CMS_TEST_DB=1.");
        }
        char[] password = "test-fixture-not-production".toCharArray();
        try {
            String hash = Auth.hash(password);
            conn.update("insert into login (username, password) values (?, ?)", "ci-only", hash);
            if (!Auth.authenticate("ci-only", password)) throw new AssertionError("Login failed");
            if (Auth.authenticate("ci-only", "wrong".toCharArray())) throw new AssertionError("Wrong password accepted");
            if (Auth.authenticate("nonexistent", password)) throw new AssertionError("Missing user accepted");
            conn.update("insert into teacher values(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                    "Test Teacher", "Test Parent", "CI-EMP", "2000-01-01", "Synthetic address",
                    "", "", "", "", "", "Test Degree", "Test Department");
            try (ResultSet teacher = conn.query("select * from teacher where empId = ?", "CI-EMP")) {
                if (!teacher.next()) throw new AssertionError("Faculty lookup failed");
            }
            conn.transaction(db -> {
                conn.update(db, "insert into subject values(?, ?, ?, ?, ?, ?, ?)",
                        "CI-STUDENT", "1st Semester", "Math", "Science", "English", "Java", "SQL");
                conn.update(db, "insert into marks values(?, ?, ?, ?, ?, ?, ?)",
                        "CI-STUDENT", "1st Semester", "90", "91", "92", "93", "94");
            });
            try (ResultSet result = conn.query(
                    "select s.subject1, m.marks1 from subject s join marks m on s.rollno = m.rollno and s.semester = m.semester where s.rollno = ?",
                    "CI-STUDENT")) {
                if (!result.next() || !"Math".equals(result.getString(1)) || !"90".equals(result.getString(2)))
                    throw new AssertionError("Joined examination result failed");
            }
            try (ResultSet fees = conn.query("select * from fee")) {
                if (!fees.next()) throw new AssertionError("Schema seed fees missing");
            }
            System.out.println("PASS MySQL schema, account authentication, faculty lookup, atomic marks and fee queries");
        } finally { java.util.Arrays.fill(password, '\0'); }
    }
}
