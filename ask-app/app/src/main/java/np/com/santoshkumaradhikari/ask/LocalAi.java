package np.com.santoshkumaradhikari.ask;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.google.mediapipe.tasks.genai.llminference.LlmInference;
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession;

import java.io.File;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * The on-phone AI model (MediaPipe LLM Inference). The user adds a model file (.task or .litertlm)
 * once; after that every answer is made on the phone, with no internet.
 */
final class LocalAi {
    interface Listener {
        void onText(String soFar);
        void onDone(String full, boolean unsure);
        void onError(String message);
    }

    /** The model replies with this exact marker when it should not answer from memory. */
    static final String UNSURE = "[ONLINE]";

    private static final String INSTRUCTIONS =
            "You are Nepal Ask, a helpful and careful assistant on a phone in Nepal, with no internet access.\n"
            + "Answer the question clearly and correctly. Use simple English, or Nepali if the question is in Nepali.\n"
            + "Keep answers short unless the question needs detail. Show steps for maths and reasoning.\n"
            + "If the question needs live or recent information (news, prices, share prices, weather, results, "
            + "events after your training), or you do not know the answer for sure, reply with only " + UNSURE + " and nothing else.\n"
            + "Never invent facts, names, numbers or sources.\n\nQuestion: ";

    private static LocalAi instance;
    private final Context app;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final Handler main = new Handler(Looper.getMainLooper());
    private LlmInference engine;
    private String loadedPath;
    private LlmInferenceSession session;
    private volatile boolean busy;

    static synchronized LocalAi get(Context c) {
        if (instance == null) instance = new LocalAi(c.getApplicationContext());
        return instance;
    }

    private LocalAi(Context c) { app = c; }

    static File modelDir(Context c) { File d = new File(c.getFilesDir(), "model"); d.mkdirs(); return d; }

    /** The installed model file, or null. */
    static File model(Context c) {
        File[] fs = modelDir(c).listFiles((dir, n) -> n.endsWith(".task") || n.endsWith(".litertlm") || n.endsWith(".bin"));
        return fs != null && fs.length > 0 ? fs[0] : null;
    }

    boolean installed() { return model(app) != null; }
    boolean busy() { return busy; }

    /** Frees the model from memory, e.g. before replacing the file. */
    void unload() {
        worker.execute(() -> {
            try { if (session != null) session.close(); } catch (Exception ignored) {}
            try { if (engine != null) engine.close(); } catch (Exception ignored) {}
            session = null; engine = null; loadedPath = null;
        });
    }

    void ask(String question, boolean gpu, Listener l) {
        File f = model(app);
        if (f == null) { l.onError("No offline AI model yet."); return; }
        busy = true;
        worker.execute(() -> {
            try {
                if (engine == null || !f.getAbsolutePath().equals(loadedPath)) {
                    if (engine != null) engine.close();
                    LlmInference.LlmInferenceOptions o = LlmInference.LlmInferenceOptions.builder()
                            .setModelPath(f.getAbsolutePath())
                            .setMaxTokens(1536)
                            .setMaxTopK(64)
                            .setPreferredBackend(gpu ? LlmInference.Backend.GPU : LlmInference.Backend.CPU)
                            .build();
                    engine = LlmInference.createFromOptions(app, o);
                    loadedPath = f.getAbsolutePath();
                }
                // A fresh session for each question keeps answers independent and memory small.
                if (session != null) session.close();
                session = LlmInferenceSession.createFromOptions(engine,
                        LlmInferenceSession.LlmInferenceSessionOptions.builder().setTopK(40).setTopP(0.95f).setTemperature(0.3f).build());
                session.addQueryChunk(INSTRUCTIONS + question.trim());
                StringBuilder out = new StringBuilder();
                session.generateResponseAsync((partial, done) -> {
                    if (partial != null) out.append(partial);
                    String now = out.toString().trim();
                    boolean unsure = now.startsWith("[ONLINE") || now.startsWith("[Online") || now.startsWith("ONLINE");
                    if (!done) {
                        if (!unsure && !now.isEmpty() && !now.startsWith("[")) main.post(() -> l.onText(now));
                        return;
                    }
                    busy = false;
                    String text = now.replace(UNSURE, "").trim();
                    main.post(() -> l.onDone(text, unsure || text.isEmpty()));
                });
            } catch (Throwable e) {
                busy = false;
                String m = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                main.post(() -> l.onError(m));
            }
        });
    }

    void stop() {
        worker.execute(() -> { try { if (session != null) session.cancelGenerateResponseAsync(); } catch (Exception ignored) {} busy = false; });
    }
}
