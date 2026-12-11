import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.SecureRandom;
import java.security.spec.KeySpec;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * AttendEase - milestone 3 enhanced prototype.
 * Teacher credentials and attendance remain local text files.
 */
public class Main {
    private static final Scanner INPUT = new Scanner(System.in);
    private static final Path DATA_DIR = Paths.get("data");
    private static final Path USERS_FILE = DATA_DIR.resolve("teacher.txt");
    private static final Path STUDENTS_FILE = DATA_DIR.resolve("students.txt");
    private static final Path ATTENDANCE_FILE = DATA_DIR.resolve("attendance.txt");
    private static final int MINIMUM_ATTENDANCE_MINUTES = 30;
    private static final int MAX_LOGIN_ATTEMPTS = 5;
    private static final long LOCKOUT_MILLIS = 60_000L;
    private static final Map<String, Student> students = new LinkedHashMap<>();
    private static final List<AttendanceRecord> records = new ArrayList<>();
    private static String loggedInUsername = "";

    public static void main(String[] args) {
        try {
            Files.createDirectories(DATA_DIR);
            loadStudents();
            loadAttendance();
            System.out.println("==================================");
            System.out.println("          ATTENDEASE");
            System.out.println("   Teacher Attendance Manager");
            System.out.println("==================================");
            if (!Files.exists(USERS_FILE)) createTeacherAccount();
            if (login()) mainMenu();
            else System.out.println("Unable to sign in. Goodbye.");
        } catch (IOException e) {
            System.out.println("The application could not access its data files. Check folder permissions.");
        } finally {
            INPUT.close();
        }
    }

    private static void createTeacherAccount() throws IOException {
        System.out.println("\nFIRST-TIME SETUP");
        String username = readNonEmpty("Choose teacher username: ");
        if (username.contains("|")) throw new IOException("Invalid username.");
        String temporaryPassword = generateTemporaryPassword();
        saveTeacherAccount(username, temporaryPassword, true);
        System.out.println("\nTeacher account created.");
        System.out.println("TEMPORARY PASSWORD (shown once): " + temporaryPassword);
        System.out.println("Keep this password private. You will be required to change it after login.\n");
    }

    private static String generateTemporaryPassword() {
        final String alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789!@#$%";
        SecureRandom random = new SecureRandom();
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < 16; i++) result.append(alphabet.charAt(random.nextInt(alphabet.length())));
        return result.toString();
    }

    private static void saveTeacherAccount(String username, String password, boolean mustChange) throws IOException {
        byte[] salt = new byte[16];
        new SecureRandom().nextBytes(salt);
        String line = username + "|" + Base64.getEncoder().encodeToString(salt) + "|"
                + hashPassword(password, salt) + "|" + mustChange;
        Files.write(USERS_FILE, Collections.singletonList(line), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    }

    private static String[] readTeacherAccount() throws IOException {
        String line = Files.readAllLines(USERS_FILE, StandardCharsets.UTF_8).stream()
                .filter(s -> !s.trim().isEmpty()).findFirst().orElse("");
        String[] fields = line.split("\\|", -1);
        // Backward-compatible migration: old Milestone 2 account had three fields.
        if (fields.length == 3) fields = new String[]{fields[0], fields[1], fields[2], "false"};
        if (fields.length != 4) throw new IOException("Teacher account data is invalid.");
        return fields;
    }

    private static boolean login() throws IOException {
        String[] account = readTeacherAccount();
        int failedAttempts = 0;
        long lockedUntil = 0L;
        while (true) {
            long remaining = lockedUntil - System.currentTimeMillis();
            if (remaining > 0) {
                System.out.println("Account temporarily locked. Please wait " + ((remaining + 999) / 1000)
                        + " seconds before trying again.");
                try { Thread.sleep(Math.min(remaining, 1000L)); }
                catch (InterruptedException e) { Thread.currentThread().interrupt(); return false; }
                continue;
            }
            System.out.println("\nTEACHER LOGIN");
            String username = readNonEmpty("Username: ");
            String password = readNonEmpty("Password: ");
            boolean valid = username.equals(account[0]);
            try {
                byte[] salt = Base64.getDecoder().decode(account[1]);
                String enteredHash = hashPassword(password, salt);
                valid = valid && constantTimeEquals(enteredHash, account[2]);
            } catch (IllegalArgumentException e) {
                System.out.println("Login failed."); return false;
            }
            if (valid) {
                loggedInUsername = username;
                System.out.println("\nLogin successful. Welcome, " + username + "!");
                if (Boolean.parseBoolean(account[3])) {
                    System.out.println("You must change your temporary password before continuing.");
                    changePassword(true);
                }
                return true;
            }
            failedAttempts++;
            System.out.println("Login failed.");
            if (failedAttempts >= MAX_LOGIN_ATTEMPTS) {
                failedAttempts = 0;
                lockedUntil = System.currentTimeMillis() + LOCKOUT_MILLIS;
                System.out.println("Too many failed attempts. The account is locked for 60 seconds.");
            }
        }
    }

    private static boolean constantTimeEquals(String a, String b) {
        return java.security.MessageDigest.isEqual(a.getBytes(StandardCharsets.UTF_8),
                b.getBytes(StandardCharsets.UTF_8));
    }

    private static String hashPassword(String password, byte[] salt) {
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");
            KeySpec spec = new PBEKeySpec(password.toCharArray(), salt, 120_000, 256);
            return Base64.getEncoder().encodeToString(factory.generateSecret(spec).getEncoded());
        } catch (Exception e) { throw new IllegalStateException("Password protection is unavailable.", e); }
    }

    private static void changePassword(boolean forced) {
        if (!forced) {
            String current = readNonEmpty("Current password: ");
            try {
                String[] account = readTeacherAccount();
                byte[] salt = Base64.getDecoder().decode(account[1]);
                if (!constantTimeEquals(hashPassword(current, salt), account[2])) {
                    System.out.println("Current password is incorrect."); return;
                }
            } catch (Exception e) { System.out.println("Could not verify current password."); return; }
        }
        while (true) {
            String next = readNonEmpty("New password (at least 10 characters): ");
            if (next.length() < 10) { System.out.println("Use at least 10 characters."); continue; }
            String confirm = readNonEmpty("Confirm new password: ");
            if (!next.equals(confirm)) { System.out.println("Passwords do not match."); continue; }
            try {
                saveTeacherAccount(loggedInUsername, next, false);
                System.out.println("Password changed successfully.");
            } catch (IOException e) { System.out.println("Could not save the new password."); }
            return;
        }
    }

    private static void mainMenu() {
        boolean active = true;
        while (active) {
            System.out.println("\n========== MAIN MENU ==========");
            System.out.println("1. Manage students");
            System.out.println("2. Import students from CSV / Excel (.xlsx)");
            System.out.println("3. Record attendance");
            System.out.println("4. View attendance");
            System.out.println("5. Attendance summary");
            System.out.println("6. Change teacher password");
            System.out.println("7. Face recognition (experimental)");
            System.out.println("8. Logout");
            System.out.println("9. Exit");
            int choice = readMenuChoice("Choose an option (1-9): ", 1, 9);
            switch (choice) {
                case 1: manageStudents(); break;
                case 2: importStudents(); break;
                case 3: recordAttendance(); break;
                case 4: viewAttendance(); break;
                case 5: attendanceSummary(); break;
                case 6: changePassword(false); break;
                case 7: faceRecognitionMenu(); break;
                case 8: active = false; System.out.println("You have been logged out."); break;
                case 9: active = false; System.out.println("Thank you for using AttendEase."); break;
            }
        }
    }

    private static void manageStudents() {
        System.out.println("\n--- MANAGE STUDENTS ---");
        System.out.println("1. Add student\n2. List students\n3. Return");
        int choice = readMenuChoice("Choose an option (1-3): ", 1, 3);
        if (choice == 1) addStudent();
        else if (choice == 2) listStudents();
    }

    private static void addStudent() {
        System.out.println("\nADD STUDENT");
        String id = readNonEmpty("Student ID: ");
        String name = readNonEmpty("Student full name: ");
        if (!validStudentFields(id, name)) return;
        if (students.containsKey(id)) { System.out.println("A student with that ID already exists."); return; }
        students.put(id, new Student(id, name));
        saveStudents();
        System.out.println("Student added successfully.");
    }

    private static boolean validStudentFields(String id, String name) {
        if (id.contains("|") || id.contains(",") || name.contains("|") || id.length() > 40 || name.length() > 120) {
            System.out.println("Invalid student ID or name. Check length and avoid | or commas in IDs.");
            return false;
        }
        return true;
    }

    private static void listStudents() {
        System.out.println("\nSTUDENT LIST");
        if (students.isEmpty()) { System.out.println("No students have been added yet."); return; }
        for (Student s : students.values()) System.out.println("ID: " + s.id + " | Name: " + s.name);
        System.out.println("Total students: " + students.size());
    }

    private static void importStudents() {
        System.out.println("\n--- BULK STUDENT IMPORT ---");
        System.out.println("Prepare a file with two columns: Student ID, Full Name.");
        System.out.println("CSV: save as .csv from Excel. XLSX: choose the original Excel workbook.");
        String filename = readNonEmpty("File path: ").replace("\"", "").trim();
        Path file = Paths.get(filename);
        if (!Files.isRegularFile(file)) { System.out.println("File not found."); return; }
        String lower = filename.toLowerCase(Locale.ROOT);
        List<String[]> rows;
        try {
            if (lower.endsWith(".csv")) rows = SpreadsheetImporter.readCsv(file);
            else if (lower.endsWith(".xlsx")) rows = SpreadsheetImporter.readXlsx(file);
            else { System.out.println("Unsupported file. Use .csv or .xlsx."); return; }
        } catch (Exception e) {
            System.out.println("Import failed: " + safeMessage(e)); return;
        }
        int added = 0, duplicates = 0, invalid = 0;
        Set<String> batchIds = new HashSet<>();
        for (String[] row : rows) {
            if (row.length < 2) { invalid++; continue; }
            String id = row[0].trim(), name = row[1].trim();
            if (id.equalsIgnoreCase("student id") || id.equalsIgnoreCase("id")) continue;
            if (id.isEmpty() || name.isEmpty() || id.contains("|") || id.contains(",")
                    || name.contains("|") || id.length() > 40 || name.length() > 120) { invalid++; continue; }
            if (students.containsKey(id) || !batchIds.add(id)) { duplicates++; continue; }
            students.put(id, new Student(id, name)); added++;
        }
        if (added > 0) saveStudents();
        System.out.println("\nIMPORT SUMMARY");
        System.out.println("Added: " + added + "\nDuplicates skipped: " + duplicates + "\nInvalid rows skipped: " + invalid);
        System.out.println("Students currently registered: " + students.size());
    }

    private static String safeMessage(Exception e) {
        String message = e.getMessage();
        return message == null ? "Please check the file format and try again." : message;
    }

    private static void recordAttendance() {
        System.out.println("\n--- RECORD ATTENDANCE ---");
        if (students.isEmpty()) { System.out.println("Add at least one student before recording attendance."); return; }
        listStudents();
        String id = readNonEmpty("\nEnter student ID: ");
        if (!students.containsKey(id)) { System.out.println("Student ID was not found."); return; }
        LocalDate date = readDate("Session date (YYYY-MM-DD): ");
        if (findRecord(id, date) != null) { System.out.println("An attendance record already exists for this student on that date."); return; }
        System.out.println("1. Present\n2. Absent");
        int statusChoice = readMenuChoice("Choose status (1-2): ", 1, 2);
        int minutes = 0; String status = "ABSENT";
        if (statusChoice == 1) {
            minutes = readInt("Minutes present in the session: ", 0, 1000);
            status = minutes >= MINIMUM_ATTENDANCE_MINUTES ? "PRESENT" : "ABSENT";
            if (minutes < MINIMUM_ATTENDANCE_MINUTES) System.out.println("Below the " + MINIMUM_ATTENDANCE_MINUTES + "-minute minimum. Final status is ABSENT.");
        }
        records.add(new AttendanceRecord(date, id, status, LocalTime.now().withSecond(0).withNano(0), minutes));
        saveAttendance(); System.out.println("Attendance saved: " + status + ".");
    }

    private static void viewAttendance() {
        System.out.println("\n--- VIEW ATTENDANCE ---");
        if (records.isEmpty()) { System.out.println("No attendance records are available."); return; }
        String id = readLine("Student ID filter, or Enter for all: ").trim();
        String dateFilter = readLine("Date filter YYYY-MM-DD, or Enter for all: ").trim();
        LocalDate date = null;
        if (!dateFilter.isEmpty()) try { date = LocalDate.parse(dateFilter); }
        catch (DateTimeParseException e) { System.out.println("Invalid date. Showing records without date filter."); }
        int shown = 0;
        for (AttendanceRecord r : records) {
            if ((!id.isEmpty() && !r.studentId.equals(id)) || (date != null && !r.date.equals(date))) continue;
            printRecord(r); shown++;
        }
        if (shown == 0) System.out.println("No matching attendance records found.");
        System.out.println("\n1. Correct a record\n2. Return");
        if (readMenuChoice("Choose an option (1-2): ", 1, 2) == 1) correctAttendance();
    }

    private static void correctAttendance() {
        String id = readNonEmpty("Student ID: ");
        LocalDate date = readDate("Record date (YYYY-MM-DD): ");
        AttendanceRecord r = findRecord(id, date);
        if (r == null) { System.out.println("Record not found."); return; }
        System.out.println("1. Present\n2. Absent");
        if (readMenuChoice("Correct status (1-2): ", 1, 2) == 1) {
            r.minutesPresent = readInt("Correct minutes present: ", 0, 1000);
            r.status = r.minutesPresent >= MINIMUM_ATTENDANCE_MINUTES ? "PRESENT" : "ABSENT";
        } else { r.minutesPresent = 0; r.status = "ABSENT"; }
        saveAttendance(); System.out.println("Attendance record corrected.");
    }

    private static void attendanceSummary() {
        System.out.println("\n--- ATTENDANCE SUMMARY ---");
        LocalDate start = readDate("Start date (YYYY-MM-DD): ");
        LocalDate end = readDate("End date (YYYY-MM-DD): ");
        if (end.isBefore(start)) { System.out.println("End date cannot be earlier than start date."); return; }
        int present = 0, absent = 0;
        for (AttendanceRecord r : records) if (!r.date.isBefore(start) && !r.date.isAfter(end)) {
            if (r.status.equals("PRESENT")) present++; else absent++;
        }
        int total = present + absent;
        System.out.println("Period: " + start + " to " + end + "\nPresent: " + present + "\nAbsent: " + absent + "\nTotal records: " + total);
        System.out.printf(Locale.US, "Attendance percentage: %.2f%%%n", total == 0 ? 0.0 : present * 100.0 / total);
    }

    private static void faceRecognitionMenu() {
        System.out.println("\n--- FACE RECOGNITION (EXPERIMENTAL) ---");
        System.out.println("This is a prototype, not a reliable unattended attendance decision.");
        System.out.println("Students must be informed and appropriate permission obtained before enrolment.");
        System.out.println("1. Enrol a student's face\n2. Scan classroom (preview matches only)\n3. Return");
        int choice = readMenuChoice("Choose an option (1-3): ", 1, 3);
        if (choice == 3) return;
        if (students.isEmpty()) { System.out.println("Import or add students first."); return; }
        if (choice == 1) {
            listStudents();
            String id = readNonEmpty("Student ID to enrol: ");
            if (!students.containsKey(id)) { System.out.println("Student not found."); return; }
            try { FaceRecognition.enrol(id, Paths.get("models/yunet.onnx"), Paths.get("models/sface.onnx"), Paths.get("data/face-data")); }
            catch (Exception e) { System.out.println("Face enrolment unavailable: " + safeMessage(e)); }
        } else {
            try { FaceRecognition.scan(students, Paths.get("models/yunet.onnx"), Paths.get("models/sface.onnx"), Paths.get("data/face-data")); }
            catch (Exception e) { System.out.println("Camera scan unavailable: " + safeMessage(e)); }
        }
        System.out.println("Camera results are previews only. Teacher must verify attendance manually.");
    }

    private static void printRecord(AttendanceRecord r) {
        Student s = students.get(r.studentId);
        System.out.println("Date: " + r.date + " | ID: " + r.studentId + " | Name: "
                + (s == null ? "Unknown student" : s.name) + " | Status: " + r.status
                + " | Check-in: " + r.checkIn + " | Minutes present: " + r.minutesPresent);
    }

    private static AttendanceRecord findRecord(String id, LocalDate date) {
        for (AttendanceRecord r : records) if (r.studentId.equals(id) && r.date.equals(date)) return r;
        return null;
    }

    private static int readMenuChoice(String prompt, int min, int max) {
        System.out.print(prompt);
        try { int n = Integer.parseInt(INPUT.nextLine().trim()); if (n >= min && n <= max) return n; }
        catch (NumberFormatException ignored) {}
        System.out.println("Invalid input. Enter a number from " + min + " to " + max + ".");
        return readMenuChoice(prompt, min, max);
    }
    private static int readInt(String prompt, int min, int max) {
        while (true) {
            System.out.print(prompt);
            try { int n = Integer.parseInt(INPUT.nextLine().trim()); if (n >= min && n <= max) return n; }
            catch (NumberFormatException ignored) {}
            System.out.println("Please enter a whole number between " + min + " and " + max + ".");
        }
    }
    private static LocalDate readDate(String prompt) {
        while (true) try { System.out.print(prompt); return LocalDate.parse(INPUT.nextLine().trim()); }
        catch (DateTimeParseException e) { System.out.println("Invalid date. Use YYYY-MM-DD."); }
    }
    private static String readNonEmpty(String prompt) {
        while (true) { String s = readLine(prompt).trim(); if (!s.isEmpty()) return s; System.out.println("This field cannot be blank."); }
    }
    private static String readLine(String prompt) { System.out.print(prompt); return INPUT.nextLine(); }

    private static void loadStudents() throws IOException {
        if (!Files.exists(STUDENTS_FILE)) return;
        for (String line : Files.readAllLines(STUDENTS_FILE, StandardCharsets.UTF_8)) {
            String[] p = line.split("\\|", 2);
            if (p.length == 2 && !p[0].isEmpty()) students.put(p[0], new Student(p[0], p[1]));
        }
    }
    private static void saveStudents() {
        List<String> lines = new ArrayList<>();
        for (Student s : students.values()) lines.add(s.id + "|" + s.name);
        try { Files.write(STUDENTS_FILE, lines, StandardCharsets.UTF_8); }
        catch (IOException e) { System.out.println("Could not save student data. Check folder permissions."); }
    }
    private static void loadAttendance() throws IOException {
        if (!Files.exists(ATTENDANCE_FILE)) return;
        for (String line : Files.readAllLines(ATTENDANCE_FILE, StandardCharsets.UTF_8)) {
            String[] p = line.split("\\|", -1);
            if (p.length != 5) continue;
            try { records.add(new AttendanceRecord(LocalDate.parse(p[0]), p[1], p[2], LocalTime.parse(p[3]), Integer.parseInt(p[4]))); }
            catch (RuntimeException ignored) {}
        }
    }
    private static void saveAttendance() {
        List<String> lines = new ArrayList<>();
        for (AttendanceRecord r : records) lines.add(r.date + "|" + r.studentId + "|" + r.status + "|" + r.checkIn + "|" + r.minutesPresent);
        try { Files.write(ATTENDANCE_FILE, lines, StandardCharsets.UTF_8); }
        catch (IOException e) { System.out.println("Could not save attendance data. Check folder permissions."); }
    }
    private static class Student {
        private final String id, name;
        private Student(String id, String name) { this.id = id; this.name = name; }
    }
    private static class AttendanceRecord {
        private final LocalDate date; private final String studentId; private String status;
        private final LocalTime checkIn; private int minutesPresent;
        private AttendanceRecord(LocalDate date, String studentId, String status, LocalTime checkIn, int minutesPresent) {
            this.date = date; this.studentId = studentId; this.status = status; this.checkIn = checkIn; this.minutesPresent = minutesPresent;
        }
    }
}
