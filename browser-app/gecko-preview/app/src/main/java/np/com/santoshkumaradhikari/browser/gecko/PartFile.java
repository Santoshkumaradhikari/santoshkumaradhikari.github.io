package np.com.santoshkumaradhikari.browser.gecko;

import java.io.File;
import java.io.IOException;

/** Android 8 and 9 save downloads as ordinary files: "film.mp4.part" until it is whole, then "film.mp4". No Android code here. */
final class PartFile {
    static final String END = ".part";
    private PartFile() { }

    /** A new, empty part whose finished name is still free. */
    static File begin(File dir, String name) throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs() && !dir.isDirectory()) throw new IOException("Storage unavailable");
        for (int i = 0; i < 1000; i++) {
            String free = numbered(name, i);
            if (new File(dir, free).exists()) continue;
            File part = new File(dir, free + END);
            if (part.createNewFile()) return part;
        }
        throw new IOException("No unused file name available");
    }

    /** Gives the whole file its own name, never that of another file. */
    static File finish(File part) throws IOException {
        String name = part.getName();
        if (!name.endsWith(END)) throw new IOException("Not a part of a download");
        name = name.substring(0, name.length() - END.length());
        for (int i = 0; i < 1000; i++) {
            File whole = new File(part.getParentFile(), numbered(name, i));
            if (!whole.createNewFile()) continue;
            if (part.renameTo(whole)) return whole;
            whole.delete();
            throw new IOException("Could not name the finished file");
        }
        throw new IOException("No unused file name available");
    }

    /** Only ever deletes a part, never a finished file. */
    static void drop(String path) {
        if (path != null && path.endsWith(END)) new File(path).delete();
    }

    private static String numbered(String name, int i) {
        if (i == 0) return name;
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) + " (" + i + ")" + name.substring(dot) : name + " (" + i + ")";
    }
}
