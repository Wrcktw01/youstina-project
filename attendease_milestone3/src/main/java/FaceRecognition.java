import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.opencv.core.*;
import org.opencv.highgui.HighGui;
import org.opencv.imgproc.Imgproc;
import org.opencv.objdetect.FaceDetectorYN;
import org.opencv.objdetect.FaceRecognizerSF;
import org.opencv.videoio.VideoCapture;

/**
 * Experimental local webcam enrolment and multi-face recognition preview.
 * YuNet detects faces; SFace generates embeddings. No attendance is written here.
 */
public final class FaceRecognition {
    private static final double COSINE_THRESHOLD = 0.363; // OpenCV reference threshold; calibrate locally.
    private FaceRecognition() {}

    private static void loadNative() {
        nu.pattern.OpenCV.loadLocally();
    }

    private static FaceDetectorYN detector(Path model) {
        if (!Files.isRegularFile(model)) throw new IllegalStateException("Missing YuNet model: " + model);
        return FaceDetectorYN.create(model.toAbsolutePath().toString(), "", new Size(640, 480), 0.85f, 0.3f, 5000);
    }
    private static FaceRecognizerSF recognizer(Path model) {
        if (!Files.isRegularFile(model)) throw new IllegalStateException("Missing SFace model: " + model);
        return FaceRecognizerSF.create(model.toAbsolutePath().toString(), "");
    }

    public static void enrol(String studentId, Path yunet, Path sface, Path store) throws Exception {
        loadNative();
        FaceDetectorYN detector = detector(yunet);
        FaceRecognizerSF recognizer = recognizer(sface);
        Files.createDirectories(store);
        VideoCapture camera = new VideoCapture(0);
        if (!camera.isOpened()) throw new IllegalStateException("Could not open webcam. Check camera permissions and connection.");
        System.out.println("Look at the camera and move your head slightly. Press SPACE to capture a sample; ESC to finish.");
        List<float[]> samples = new ArrayList<>();
        Mat frame = new Mat();
        try {
            while (camera.read(frame)) {
                detector.setInputSize(new Size(frame.cols(), frame.rows()));
                Mat faces = new Mat(); detector.detect(frame, faces);
                Mat display = frame.clone();
                for (int i = 0; i < faces.rows(); i++) {
                    int x = (int) faces.get(i, 0)[0], y = (int) faces.get(i, 1)[0];
                    int w = (int) faces.get(i, 2)[0], h = (int) faces.get(i, 3)[0];
                    Imgproc.rectangle(display, new Point(x, y), new Point(x + w, y + h), new Scalar(0, 255, 0), 2);
                }
                Imgproc.putText(display, "Samples: " + samples.size() + "/10 | SPACE capture | ESC save/exit", new Point(10, 25), Imgproc.FONT_HERSHEY_SIMPLEX, 0.6, new Scalar(0,255,0), 2);
                HighGui.imshow("AttendEase - Enrol face", display);
                int key = HighGui.waitKey(30) & 0xff;
                if (key == 27) break;
                if (key == 32 && faces.rows() == 1) {
                    Mat aligned = new Mat(); recognizer.alignCrop(frame, faces.row(0), aligned);
                    Mat feature = new Mat(); recognizer.feature(aligned, feature);
                    samples.add(toVector(feature));
                    System.out.println("Captured face sample " + samples.size());
                    if (samples.size() >= 10) break;
                } else if (key == 32) System.out.println("Capture requires exactly one clearly visible face.");
            }
        } finally { camera.release(); HighGui.destroyAllWindows(); }
        if (samples.size() < 3) throw new IllegalStateException("At least 3 face samples are required. No template saved.");
        float[] average = average(samples);
        Path target = store.resolve(safeFileName(studentId) + ".face");
        StringBuilder line = new StringBuilder(studentId);
        for (float v : average) line.append(',').append(v);
        Files.write(target, Collections.singletonList(line.toString()), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
        System.out.println("Saved an averaged face template for student " + studentId + ". Raw camera frames were not saved.");
    }

    public static void scan(Map<String, ?> students, Path yunet, Path sface, Path store) throws Exception {
        loadNative();
        FaceDetectorYN detector = detector(yunet);
        FaceRecognizerSF recognizer = recognizer(sface);
        Map<String, float[]> known = loadTemplates(store);
        if (known.isEmpty()) throw new IllegalStateException("No enrolled face templates. Enrol students first.");
        VideoCapture camera = new VideoCapture(0);
        if (!camera.isOpened()) throw new IllegalStateException("Could not open webcam.");
        System.out.println("Scanning preview. Press ESC to close. Matches are suggestions only.");
        Mat frame = new Mat();
        Set<String> seen = new HashSet<>();
        try {
            while (camera.read(frame)) {
                detector.setInputSize(new Size(frame.cols(), frame.rows()));
                Mat faces = new Mat(); detector.detect(frame, faces);
                Mat display = frame.clone();
                for (int i = 0; i < faces.rows(); i++) {
                    Mat aligned = new Mat(); recognizer.alignCrop(frame, faces.row(i), aligned);
                    Mat feature = new Mat(); recognizer.feature(aligned, feature);
                    float[] query = toVector(feature);
                    String bestId = null; double bestScore = -1;
                    for (Map.Entry<String, float[]> entry : known.entrySet()) {
                        double score = cosine(query, entry.getValue());
                        if (score > bestScore) { bestScore = score; bestId = entry.getKey(); }
                    }
                    String label = bestScore >= COSINE_THRESHOLD ? bestId + " (" + String.format(Locale.US, "%.2f", bestScore) + ")" : "UNKNOWN";
                    if (bestScore >= COSINE_THRESHOLD) seen.add(bestId);
                    int x = (int) faces.get(i, 0)[0], y = (int) faces.get(i, 1)[0];
                    int w = (int) faces.get(i, 2)[0], h = (int) faces.get(i, 3)[0];
                    Imgproc.rectangle(display, new Point(x, y), new Point(x+w, y+h), new Scalar(0,255,0), 2);
                    Imgproc.putText(display, label, new Point(x, Math.max(20, y-8)), Imgproc.FONT_HERSHEY_SIMPLEX, 0.6, new Scalar(0,255,0), 2);
                }
                Imgproc.putText(display, "Unique matches this scan: " + seen.size() + " | ESC to close", new Point(10,25), Imgproc.FONT_HERSHEY_SIMPLEX, 0.6, new Scalar(0,255,0), 2);
                HighGui.imshow("AttendEase - Classroom recognition preview", display);
                if ((HighGui.waitKey(1) & 0xff) == 27) break;
            }
        } finally { camera.release(); HighGui.destroyAllWindows(); }
        System.out.println("Recognised student IDs during preview: " + (seen.isEmpty() ? "none" : seen));
        System.out.println("Do not treat a preview match as proof of attendance or session duration.");
    }

    private static Map<String, float[]> loadTemplates(Path store) throws IOException {
        Map<String, float[]> result = new LinkedHashMap<>();
        if (!Files.isDirectory(store)) return result;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(store, "*.face")) {
            for (Path p : files) {
                List<String> lines = Files.readAllLines(p, StandardCharsets.UTF_8);
                if (lines.isEmpty()) continue;
                String[] fields = lines.get(0).split(",");
                if (fields.length < 2) continue;
                float[] vector = new float[fields.length - 1];
                for (int i=1; i<fields.length; i++) vector[i-1] = Float.parseFloat(fields[i]);
                result.put(fields[0], vector);
            }
        }
        return result;
    }
    private static float[] toVector(Mat feature) {
        float[] values = new float[(int)(feature.total() * feature.channels())];
        feature.get(0, 0, values); return values;
    }
    private static float[] average(List<float[]> samples) {
        int n = samples.get(0).length; float[] avg = new float[n];
        for (float[] sample : samples) for (int i=0; i<n; i++) avg[i] += sample[i] / samples.size();
        double norm = 0; for (float v : avg) norm += v*v; norm = Math.sqrt(norm);
        if (norm > 0) for (int i=0; i<n; i++) avg[i] /= (float)norm;
        return avg;
    }
    private static double cosine(float[] a, float[] b) {
        if (a.length != b.length) return -1;
        double dot=0, na=0, nb=0;
        for (int i=0; i<a.length; i++) { dot += a[i]*b[i]; na += a[i]*a[i]; nb += b[i]*b[i]; }
        return na == 0 || nb == 0 ? -1 : dot / (Math.sqrt(na)*Math.sqrt(nb));
    }
    private static String safeFileName(String id) { return id.replaceAll("[^A-Za-z0-9_-]", "_"); }
}
