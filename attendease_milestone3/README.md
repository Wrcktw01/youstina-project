# AttendEase — Milestone 3 enhanced prototype

Java 17+ console attendance manager. This keeps the original text-file data format for teacher, student and attendance records and adds faster roster import, generated teacher credentials, and an optional webcam recognition preview.

## Features
- Existing manual attendance, date filtering, correction, summaries and 30-minute rule.
- Teacher's first-run account gets a random 16-character temporary password, shown once. Password change is forced after first login. Later password changes require the current password.
- Backward compatibility with the old Milestone 2 `teacher.txt` three-field format.
- Bulk import of UTF-8 `.csv` and Excel `.xlsx` student rosters. First worksheet, columns A and B: Student ID and Full Name. Header row is optional. Duplicate IDs are skipped; malformed rows are reported.
- Optional YuNet + SFace webcam enrolment and multi-face preview. Preview does **not** create attendance records.

## Build and run
Install JDK 17+ and Apache Maven 3.8+.

```bash
mvn clean compile
mvn exec:java
```

On Windows PowerShell, use the same commands in the project root. Maven downloads Apache POI and OpenCV Java dependencies.

## Spreadsheet template
Create an Excel sheet with these two columns:

| Student ID | Full Name |
|---|---|
| 1001 | Ahmed Ali |
| 1002 | Sara Mohamed |

Save as `.xlsx` or `CSV UTF-8 (.csv)`. Keep IDs formatted as Text in Excel if they contain leading zeros. When importing, enter the full path, e.g. `C:\Users\You\Desktop\class.xlsx`.

## Face recognition setup (optional prototype)
Download the official ONNX model files from OpenCV Zoo and place them in `models/` using these names:
- `models/yunet.onnx` — YuNet face detection model from https://github.com/opencv/opencv_zoo/tree/main/models/face_detection_yunet
- `models/sface.onnx` — SFace face recognition model from https://github.com/opencv/opencv_zoo/tree/main/models/face_recognition_sface

The program uses webcam device 0. Enrol a student with at least 3 and up to 10 clear samples; use SPACE to capture and ESC to finish. For classroom preview, choose the scan option and press ESC to close. The first run may need permission to access the webcam. A desktop display is required for OpenCV preview windows.

**Important:** YuNet/SFace recognition is a prototype. Face recognition at classroom distance is sensitive to resolution, camera optics, face angle, lighting and occlusion. Tune the similarity threshold against a representative test set; the reference threshold in this prototype is not a guarantee. A match in one frame does not establish identity with certainty, liveness, or continuous presence. The preview deliberately does not mark students present. Teacher confirmation and the existing manual attendance route remain necessary. Do not use biometric enrolment without notice, appropriate consent/permission, access controls and a retention/deletion policy. Keep `data/face-data/` private and out of source control.

## Existing data and migration
Copy the existing Milestone 2 `data/` folder into this project before running if you want to keep existing records. `students.txt` and `attendance.txt` retain their existing pipe-separated format. Old three-field `teacher.txt` accounts still work; the next password change writes the new four-field format.

## Known limitations / next steps
- Face recognition is a camera demonstration and identity suggestion, not unattended attendance automation. To automate attendance safely, implement session-based repeated observations, confidence calibration, unknown-face review, anti-spoofing/liveness assessment, verified presence intervals and duration calculation.
- CSV parsing supports quoted fields and escaped quotes but assumes one roster record per physical line (multi-line quoted cells are not supported).
- Data is stored locally in text files; use OS account permissions and backups. For real deployment, move to a transactional database and encrypt/secure biometric templates.
