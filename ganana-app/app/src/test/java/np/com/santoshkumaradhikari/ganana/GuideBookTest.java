package np.com.santoshkumaradhikari.ganana;

import static org.junit.Assert.*;
import java.io.IOException;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.junit.Test;

public class GuideBookTest {
    private static final Path ASSETS = Paths.get("src/main/assets");

    @Test public void guidesMatchActualCalculatorScreensAndShortcuts() throws IOException {
        Map<String, GuideBook.Guide> guides = new LinkedHashMap<>();
        for (String group : GuideBook.GROUPS) {
            Path file = ASSETS.resolve("ganana_guides_" + group + ".tsv");
            try (java.io.Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                GuideBook.read(r, group, guides);
            }
        }
        Set<String> known = new HashSet<>(), actual = new HashSet<>(), missing = new java.util.TreeSet<>();
        for (Tool.Entry core : Tool.ALL) {
            assertTrue(known.add(core.id));
            actual.add(core.id);
        }
        for (Calc calc : Catalog.all()) {
            assertTrue("Duplicate calculator id: " + calc.id, known.add("calc:" + calc.id));
            if (calc.link == null) actual.add("calc:" + calc.id);
            else assertTrue("Shortcut should resolve to a core tool: " + calc.id, known.contains(calc.link));
        }
        for (String id : guides.keySet()) assertTrue("Orphan guide: " + id, known.contains(id));
        for (String id : actual) if (!guides.containsKey(id)) missing.add(id);
        assertTrue("Missing guides: " + missing, missing.isEmpty());
    }

    @Test public void malformedOrDuplicateFilesDoNotPartiallyChangeGuides() throws IOException {
        Map<String, GuideBook.Guide> guides = new LinkedHashMap<>();
        GuideBook.read(new StringReader("a\tDefinition\tMethod\tExample"), "core", guides);
        assertThrows(IOException.class, () -> GuideBook.read(new StringReader("b\tDef\tMethod\tExample\na\tDuplicate\tMethod\tExample"), "core", guides));
        assertThrows(IOException.class, () -> GuideBook.read(new StringReader("b\tDef\t\tExample"), "core", guides));
        assertEquals(java.util.Collections.singleton("a"), guides.keySet());
    }
}
