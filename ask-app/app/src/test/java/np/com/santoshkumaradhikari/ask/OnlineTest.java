package np.com.santoshkumaradhikari.ask;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import java.io.File;
import java.nio.file.Files;

public class OnlineTest {
    private static JSONObject model(String name) throws Exception {
        return new JSONObject().put("name", name).put("supportedGenerationMethods", new JSONArray().put("generateContent").put("countTokens"));
    }

    @Test public void picksNewestStableFlash() throws Exception {
        JSONArray a = new JSONArray()
                .put(model("models/gemini-2.0-flash"))
                .put(model("models/gemini-2.5-flash"))
                .put(model("models/gemini-2.5-flash-lite"))
                .put(model("models/gemini-2.5-pro"))
                .put(model("models/gemini-3.0-flash-preview-05-20"))
                .put(model("models/gemini-2.5-flash-image"))
                .put(new JSONObject().put("name", "models/text-embedding-004").put("supportedGenerationMethods", new JSONArray().put("embedContent")));
        // Stable models win over a preview, which may change or disappear.
        assertEquals("models/gemini-2.5-flash", OnlineAi.pickModel(a));
        a.put(model("models/gemini-3.0-flash"));
        assertEquals("models/gemini-3.0-flash", OnlineAi.pickModel(a));
        assertNull(OnlineAi.pickModel(new JSONArray().put(model("models/gemini-2.5-pro"))));
    }

    @Test public void prefersStableOverPreviewOfSameVersion() throws Exception {
        JSONArray a = new JSONArray().put(model("models/gemini-3-flash-preview")).put(model("models/gemini-3-flash"));
        assertEquals("models/gemini-3-flash", OnlineAi.pickModel(a));
    }

    @Test public void wikipediaSearchTerms() {
        assertEquals("capital of Japan", OnlineAi.searchTerm("What is the capital of Japan?"));
        assertEquals("Gautam Buddha", OnlineAi.searchTerm("who was Gautam Buddha"));
        assertEquals("photosynthesis", OnlineAi.searchTerm("Explain photosynthesis"));
        assertEquals("Mount Everest", OnlineAi.searchTerm("tell me about Mount Everest"));
        assertEquals("लुम्बिनी", OnlineAi.searchTerm("लुम्बिनी कहाँ छ?"));
    }

    @Test public void picksPhoneModelFile() throws Exception {
        JSONArray s = new JSONArray()
                .put(new JSONObject().put("rfilename", "README.md").put("size", 1000))
                .put(new JSONObject().put("rfilename", "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv1280.task").put("size", 1_600_000_000L))
                .put(new JSONObject().put("rfilename", "Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.task").put("size", 1_620_000_000L))
                .put(new JSONObject().put("rfilename", "Qwen2.5-1.5B-Instruct_seq128_q8_ekv1280.web.task").put("size", 1_500_000_000L))
                .put(new JSONObject().put("rfilename", "Qwen2.5-1.5B-Instruct_f32_ekv1280.task").put("size", 1_000_000_000L))
                .put(new JSONObject().put("rfilename", "Qwen2.5-1.5B-Instruct_q8_ekv1280.tflite").put("size", 1_500_000_000L));
        String[] best = ModelFetcher.pickFile(s);
        assertNotNull(best);
        assertEquals("Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.task", best[0]);
        assertEquals("1620000000", best[1]);
        assertNull(ModelFetcher.pickFile(new JSONArray().put(new JSONObject().put("rfilename", "big.task").put("size", 4_000_000_000L))));
    }

    @Test public void savedAnswersComeBackOffline() throws Exception {
        File dir = Files.createTempDirectory("mem").toFile();
        Memory m = new Memory(dir);
        m.put("What is the capital of Japan?", "Tokyo is the capital of Japan.", "Wikipedia");
        m.put("how to make momo", "Steps…", "Google Gemini");
        assertEquals("Tokyo is the capital of Japan.", new Memory(dir).find("What is the capital of Japan?").text);
        assertNull(m.find("capital of Japan?"));
        assertEquals("Tokyo is the capital of Japan.", m.find("what is the capital of japan").text);
        m.put("Is 50 mg safe?", "old answer", "Example");
        assertNull(m.find("Is 500 mg safe?"));
        assertNull(m.find("Is 50 mg not safe?"));
        assertEquals("old answer",m.find("Is 50 mg safe?").text);
        assertNull(m.find("capital of Nepal"));
        assertEquals(3, new Memory(dir).size());
        m.put("how to make momo", "Better steps", "Google Gemini");
        assertEquals(3, m.size());
        assertEquals("Better steps", m.find("how to make momo").text);
        assertEquals("Better steps", m.find("How to make momo?").text);
        m.clear();assertEquals(0,new Memory(dir).size());
    }
}
