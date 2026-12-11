# AttendEase Milestone 3 — FULL HANDOFF

Updated: 11 December 2026

## 1. User request and confirmed choices

The user wants the existing AttendEase Java project improved for Milestone 3, not replaced.

Confirmed preferences:
- Spreadsheet import: both CSV and Excel `.xlsx`.
- Camera: ordinary laptop/USB webcam.
- Priority: balanced — improve teacher/student administration and implement a realistic face-recognition prototype.
- User explicitly asked to build as much as possible now and provide this complete handoff if anything remains unfinished.

Project files originally uploaded:
- `AttendEase-main.zip`
- `CN4001_Project.pdf`
- `Team 8.pdf`

## 2. What the original project contained

The uploaded ZIP had a small Java console project:
- `AttendEase/Main.java`
- `AttendEase/README.md`
- `.gitignore`

The original application:
- Java 17+ console app using `Scanner`.
- One teacher account, saved in `data/teacher.txt`.
- Teacher password stored as PBKDF2-HMAC-SHA256 hash with a random salt, 120,000 iterations, 256-bit output.
- Generic login failure and five-attempt / 60-second lockout.
- Students saved to `data/students.txt`.
- Attendance saved to `data/attendance.txt`.
- Add/list students, manual attendance, duplicate attendance prevention by student/date, date filtering, correction, summary.
- A 30-minute minimum is applied to the manually entered attendance duration.
- Text file format: `studentId|studentName`; attendance format `date|studentId|status|checkIn|minutes`.

Milestone 1 Team 8 proposal:
- Face recognition was optional.
- Teacher remains in control; teacher can review/correct results.
- Manual attendance remains the fallback.
- Student/attendance/biometric data must be private.
- Obtain notice and appropriate permission for biometric use; minimize retained biometric data.
- Track presence duration; a face scan by itself is not proof that a student stayed for the required period.

CN4001 project brief:
- Milestone 3 must include the Milestone 1 features and applicable security checks.
- It is a Java application.
- Project should demonstrate variables/types, keyboard input, validation, selection, loops, methods, recursion, secure login, and safe errors.
- Submission should use the same repository as Milestone 2 with updated code.

## 3. Work completed in the generated project

The generated project is at:
`/mnt/data/attendease_milestone3`

Files:
- `src/main/java/Main.java`
- `src/main/java/SpreadsheetImporter.java`
- `src/main/java/FaceRecognition.java`
- `pom.xml`
- `README.md`
- `.gitignore`
- `sample_students.csv`
- `run.bat`
- `run.sh`
- `models/` (empty; user must download ONNX files)
- `data/face-data/` (created empty)

### 3.1 Teacher account improvements

`Main.java` now:
- Generates a random 16-character temporary password during first-time setup.
- Displays it once in the console.
- Stores only salted PBKDF2-HMAC-SHA256 hash, never plaintext.
- Forces a password change after the first successful login.
- Adds a Change Teacher Password menu option.
- Requires the current password for a later password change.
- Uses 10-character minimum for a newly chosen password.
- Keeps five failed attempts / 60-second lockout and generic login error.
- Supports the previous Milestone 2 three-field teacher account format. Existing old account is read without deleting it; a password change writes the new four-field format.

Important: there is still one teacher account, consistent with the existing Milestone 2 code. If the user needs multiple teacher accounts, that is a separate extension and requires a teacher list/account management design.

### 3.2 Bulk spreadsheet import

`Main.java` adds menu item:
`2. Import students from CSV / Excel (.xlsx)`

`SpreadsheetImporter.java`:
- Reads UTF-8 CSV, including quoted commas and escaped quotes.
- Reads the first worksheet of an `.xlsx` workbook using Apache POI.
- Expects column A = Student ID and column B = Full Name.
- Header row optional.
- Skips duplicate IDs (including duplicates within the same import batch).
- Skips malformed rows and reports added/duplicates/invalid counts.
- Saves student data once after the batch rather than once per row.
- Does not overwrite existing students.

Limitations:
- CSV parser treats each physical line as a row; multiline quoted cells are not supported.
- For Excel IDs with leading zeros, set the Excel column to Text before saving.
- It reads only the first worksheet and first two columns.
- `.xls` is not supported; `.xlsx` and `.csv` are supported.

A sample file is included as `sample_students.csv`.

### 3.3 Face-recognition prototype

`FaceRecognition.java` uses:
- OpenCV YuNet for face detection.
- OpenCV SFace for face embeddings / similarity comparison.
- Webcam device index 0.
- 3–10 enrollment samples per student, captured using SPACE.
- ESC closes enrollment; at least three samples required.
- Stores an averaged feature vector in `data/face-data/<studentId>.face`, not raw face images.
- Classroom scan draws boxes and match labels for multiple faces.
- Unknown face labels remain `UNKNOWN`.
- Prototype threshold is 0.363 cosine similarity, based on OpenCV's published reference threshold; it must be calibrated on the real camera/classroom data.

Critical limitation (intentional safety choice):
- Camera preview does NOT write attendance records.
- It does NOT prove liveness, identity, or continuous classroom presence.
- A webcam may not recognise faces across the whole room. Resolution, lens/FOV, distance, lighting, head pose, occlusion, camera placement and motion matter.
- Do not claim long-distance recognition is reliable until tested.
- Teacher confirmation/manual attendance is retained.
- To make attendance automatic later, add session state, repeated recognition windows, calibrated confidence, anti-spoofing/liveness assessment, unknown-match review, verified presence intervals, check-out/session-end duration computation and duplicate-safe record creation.

### 3.4 Build configuration

`pom.xml` uses:
- Java 17 compiler target.
- Apache POI `poi-ooxml` 5.4.1 for `.xlsx`.
- OpenPnP OpenCV `4.9.0-0` for OpenCV Java/native runtime.
- Maven compiler and exec plugins.

Commands:
```bash
mvn clean compile
mvn exec:java
```
or:
```bash
mvn clean compile exec:java
```

`run.bat` and `run.sh` are provided.

## 4. Verification status — be honest

The environment used to prepare the project had Java 21 (`javac 21.0.12.1`) but Maven was NOT installed.

A syntax compile check was run on `Main.java` using temporary stubs for the two external classes (`SpreadsheetImporter` and `FaceRecognition`). That check passed.

The full Maven build was NOT run. Therefore:
- Apache POI integration has not been compiled in this environment.
- OpenCV Java API/native loading has not been compiled or tested here.
- Webcam functionality has not been tested.
- No ONNX model files are included.
- No real webcam/classroom accuracy test has been performed.

First action for the next assistant/user: install Maven 3.8+ and JDK 17+, then run `mvn clean compile`. Fix any OpenCV Java API signature mismatch if the dependency's generated Java API differs. Then test CSV import, XLSX import, old account migration, new first-run account setup, and webcam separately.

## 5. Face model setup

Download the official OpenCV Zoo model files and place them as:
- `models/yunet.onnx`
- `models/sface.onnx`

Official model folders:
- YuNet: https://github.com/opencv/opencv_zoo/tree/main/models/face_detection_yunet
- SFace: https://github.com/opencv/opencv_zoo/tree/main/models/face_recognition_sface

The README includes the same setup. Use model filenames matching the paths above. Model binary files are deliberately not included in the ZIP to avoid bundling large model files and license/redistribution ambiguity.

Official references:
- OpenCV Zoo: https://github.com/opencv/opencv_zoo
- OpenCV YuNet/SFace tutorial: https://docs.opencv.org/4.x/d0/dd4/tutorial_dnn_face.html
- Apache POI: https://poi.apache.org/

## 6. How to continue using this project

1. Extract the delivered ZIP.
2. Install JDK 17+ and Maven 3.8+.
3. Open a terminal in the extracted project folder.
4. Run `mvn clean compile`.
5. Fix any compiler errors before running.
6. Run `mvn exec:java`.
7. On a new install, save the temporary teacher password displayed once.
8. Log in and immediately set a new password.
9. Test CSV import using `sample_students.csv`.
10. Create a two-column `.xlsx` workbook and test XLSX import.
11. For an existing Milestone 2 installation, copy the old `data/` folder into the project before starting. Do not overwrite the new folder without a backup. Old teacher account format is supported.
12. Only after the above works, download models into `models/`, run webcam enrollment with consenting test subjects, then scan preview.
13. Do not turn preview recognition into automatic official attendance until false matches and missed matches are measured and presence duration is correctly implemented.

## 7. Recommended test checklist

### Teacher accounts
- [ ] Fresh run generates a temporary password.
- [ ] Temporary password works once.
- [ ] Forced password change occurs after login.
- [ ] Old temporary password no longer works after change.
- [ ] New password works.
- [ ] Wrong current password cannot change password.
- [ ] Five failed logins trigger 60-second lockout.
- [ ] Existing three-field Milestone 2 account still logs in.

### Spreadsheet import
- [ ] Import sample CSV.
- [ ] Import valid `.xlsx`.
- [ ] Header is ignored.
- [ ] Duplicate existing student is skipped.
- [ ] Duplicate within same file is skipped.
- [ ] Empty ID/name row is skipped.
- [ ] Quoted comma in name is handled.
- [ ] Invalid extension is rejected.
- [ ] Existing student data remains unchanged.

### Attendance regression
- [ ] Existing students load.
- [ ] Existing attendance loads.
- [ ] Duplicate student/date record is blocked.
- [ ] 29 minutes results in ABSENT.
- [ ] 30 minutes results in PRESENT.
- [ ] Correction and summaries still work.

### Face prototype
- [ ] Missing model message is clear.
- [ ] Camera unavailable message is clear.
- [ ] Enrolment requires at least 3 samples.
- [ ] Multi-face preview draws detections.
- [ ] Unknown face is not labelled as a student.
- [ ] No attendance record is created by preview.
- [ ] Templates are stored privately and raw frames are not retained.

## 8. Privacy and deployment cautions

This is an educational prototype, not a production attendance or biometric identity system.
- Inform students and obtain appropriate permission before face enrolment.
- Keep `data/face-data` private; do not commit biometric templates or student records to GitHub.
- `.gitignore` excludes the `data/` folder and ONNX model files.
- Define who can access templates, how long they are retained, how to delete them, and what manual alternative exists.
- Use manual attendance if consent is not provided, the camera fails, or recognition is uncertain.
- A face recognition result is not liveness detection. A printed photo or screen replay may spoof a basic system.
- Never represent a single camera scan as proof of 30 minutes of attendance.

## 9. Suggested Milestone 3 discussion explanation

“We improved AttendEase by reducing repetitive administration. Teachers can import a whole class from CSV or Excel, and first-time teacher accounts receive a generated temporary password that must be changed. We also added an optional webcam face-recognition prototype using OpenCV YuNet for detection and SFace for matching. Recognition is currently a preview and teacher-confirmed aid, not an automatic attendance decision, because we need to test accuracy at classroom distance and verify actual time present. Manual attendance remains available, as stated in our original proposal.”

## 10. Source file locations

- Main app: `src/main/java/Main.java`
- Spreadsheet import: `src/main/java/SpreadsheetImporter.java`
- Webcam prototype: `src/main/java/FaceRecognition.java`
- Maven config: `pom.xml`
- Setup instructions: `README.md`
- Sample CSV: `sample_students.csv`
