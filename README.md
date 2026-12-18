# College Management System

A Java Swing desktop application for managing student and faculty records, attendance/leave, examinations and fee information using a MySQL relational database.

## Features

- Password-protected sign-in
- Add, view, search and update student/faculty records
- Student leave records
- Subject and mark entry; latest semester result
- Course fee lookup and fee records

## Architecture

```mermaid
flowchart LR
  U[Java Swing screens] --> A[Authentication and CRUD]
  A --> C[JDBC prepared statements]
  C --> D[(MySQL database)]
  C --> R[Disconnected result rows]
  R --> U
```

## Prerequisites

- JDK 17 or 21 with a desktop environment.
- MySQL 8 and a local database user. Do not use a production database.
- The repository includes the original MySQL Connector/J, JCalendar and rs2xml JARs. No IDE is required.

## First setup

Open the `CollegeManagementSystem-main` directory in a terminal. Import the schema using your local MySQL administrator:

```sh
mysql -u root -p < P.java/cmsdatabase.sql
```

The script creates a new database and tables, preserves the original fee schedule, and does not create a default password. Create a dedicated application database user with SELECT, INSERT and UPDATE permissions on this database. Configure the application in your own terminal (do not commit the values):

### Windows PowerShell

```powershell
$env:CMS_DB_URL = "jdbc:mysql://localhost:3306/collegemanagementsystem"
$env:CMS_DB_USER = "your_local_database_username"
$env:CMS_DB_PASSWORD = "your_local_database_password"
$cp = "mysql-connector-java-8.0.28.jar;jcalendar-tz-1.3.3-4.jar;rs2xml.jar"
New-Item -ItemType Directory -Force build | Out-Null
javac -encoding UTF-8 -cp $cp -d build (Get-ChildItem P.java/src/*.java | ForEach-Object FullName)
Copy-Item -Recurse -Force P.java/src/icons build/
java -cp "build;$cp" CreateAdmin
java -cp "build;$cp" Login
```

### Linux/macOS

```sh
export CMS_DB_URL="jdbc:mysql://localhost:3306/collegemanagementsystem"
export CMS_DB_USER="your_local_database_username"
# Set CMS_DB_PASSWORD through your shell's secure input or environment manager.
CP="mysql-connector-java-8.0.28.jar:jcalendar-tz-1.3.3-4.jar:rs2xml.jar"
mkdir -p build
javac -encoding UTF-8 -cp "$CP" -d build P.java/src/*.java
cp -r P.java/src/icons build/
java -cp "build:$CP" CreateAdmin
java -cp "build:$CP" Login
```

`CreateAdmin` prompts for a username and a new password without placing the password in the command line. Launch `splash` instead of `Login` if you want the original splash screen.

### Existing database upgrade

If you have an existing database, back it up. Do **not** import the fresh schema over it. The new authentication code accepts salted PBKDF2 hashes and intentionally refuses legacy plaintext credentials. Use your database administrator to widen the existing password column:

```sql
ALTER TABLE login MODIFY password VARCHAR(255) NOT NULL;
```

Then run `CreateAdmin` with your existing username to set a new credential (or create a new account). Duplicate usernames need to be resolved manually. This process does not automatically reset any other account. Rotate any original database password that was previously committed to Git, since deleting it from the current source does not remove it from history.

## Tests

After compiling with the commands above:

- Windows: `java -Djava.awt.headless=true -ea -cp "build;$cp" AuditTests`
- Linux/macOS: `java -Djava.awt.headless=true -ea -cp "build:$CP" AuditTests`

The local regression suite exercises password hashing, parameter binding, JDBC resource cleanup, transaction rollback, the MySQL driver, disconnected table models and image resources. The isolated integration smoke test requires a fresh `cms_test` database and `CMS_TEST_DB=1`. The GUI smoke test requires a display. Never run the integration suite on a real college database.

## Audit and limitations

This is an educational desktop application, not a production student-information system. The original application was successfully compiled on Java 21 before changes. Improvements include prepared SQL queries, environment-based database configuration, hashed passwords, correct faculty search, matching semester marks, transactional mark entry, and recalculated fee submissions. Password storage changes require the database migration described above.

Remaining modernization work: dependency upgrades, richer validation, database keys/constraints for records, role-based permissions, accessibility, non-blocking UI database calls and full interactive testing. Never enter real government identifiers, student records or confidential information into a public demo.

See `CollegeManagementSystem-main/P.java/src` for the source and `CollegeManagementSystem-main/P.java/cmsdatabase.sql` for the schema.
