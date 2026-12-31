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
 * The on-phone AI model (MediaPipe LLM Inference). The app downloads a model once (ModelFetcher), or the user
 * imports one; after that answers are made on the phone, with no internet.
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
            + "Never invent facts, names, numbers or sources.\n";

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

    /** The installed model file, or null. Imported models live in app storage; downloaded ones in the app's external folder. */
    static File checkedModelPath(Context c,String path){
        if(path==null||path.isEmpty())return null;
        try{
            File f=new File(path).getCanonicalFile();
            for(File dir:new File[]{modelDir(c),ModelFetcher.externalModelDir(c)})
                if(dir!=null&&f.getParentFile().equals(dir.getCanonicalFile())&&f.isFile()
                   &&(f.getName().endsWith(".task")||f.getName().endsWith(".litertlm")||f.getName().endsWith(".bin")))return f;
        }catch(Exception ignored){}
        return null;
    }
    static File model(Context c) {
        android.content.SharedPreferences prefs=ModelFetcher.prefs(c);
        if(prefs.contains("activePath"))return checkedModelPath(c,prefs.getString("activePath",""));
        for (File d : new File[]{modelDir(c), ModelFetcher.externalModelDir(c)}) {
            if (d == null) continue;
            File[] fs = d.listFiles((dir, n) -> n.endsWith(".task") || n.endsWith(".litertlm") || n.endsWith(".bin"));
            if (fs != null && fs.length > 0) return fs[0];
        }
        return null;
    }

    /** Deletes every installed model (before a new one is put in place). */
    static void removeAll(Context c) {
        for (File d : new File[]{modelDir(c), ModelFetcher.externalModelDir(c)}) {
            File[] fs = d == null ? null : d.listFiles();
            if (fs != null) for (File f : fs) if (!f.getName().endsWith(".part")) f.delete();
        }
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

    void ask(String question, java.util.List<OnlineAi.Turn> context, String today, boolean gpu, Listener l) {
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
                StringBuilder prompt = new StringBuilder(INSTRUCTIONS);
                if (today != null && !today.isEmpty()) prompt.append("Today: ").append(today.replace('\n', ' ')).append("\n");
                if (context != null && !context.isEmpty()) {
                    prompt.append("\nEarlier in this chat (for follow-up questions):\n");
                    for (OnlineAi.Turn t : context) prompt.append("Q: ").append(clip(t.q, 300)).append("\nA: ").append(clip(t.a, 500)).append("\n");
                }
                prompt.append("\nQuestion: ").append(question.trim());
                session.addQueryChunk(prompt.toString());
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

    private static String clip(String s, int n) { return s.length() <= n ? s : s.substring(0, n) + "…"; }

    void stop() {
        worker.execute(() -> { try { if (session != null) session.cancelGenerateResponseAsync(); } catch (Exception ignored) {} busy = false; });
    }
}
