// Copied from browser-app/src/.../StyleExtensions.java by tools/sync-shared.py. Edit the release file, then run the tool.
package np.com.santoshkumaradhikari.browser.gecko;

import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** A deliberately small Manifest V3 subset. No scripts, native bridge, or Web Store privileges. */
final class StyleExtensions {
    static final int PICK = 81;
    private final GeckoBrowserActivity app;
    private final SharedPreferences styles;

    StyleExtensions(GeckoBrowserActivity app) {
        this.app = app;
        styles = app.getSharedPreferences("site_styles", 0);
    }

    void manage() {
        final String[] hosts = styles.getAll().keySet().toArray(new String[0]);
        Arrays.sort(hosts);
        String[] labels = new String[hosts.length + 1];
        labels[0] = "Import CSS extension (.zip)";
        for (int i = 0; i < hosts.length; i++) labels[i+1] = "Remove · " + hosts[i];
        new AlertDialog.Builder(app).setTitle("Site styles · Chrome MV3")
            .setItems(labels, (dialog, index) -> {
                if (index > 0) {
                    String host = hosts[index-1];
                    styles.edit().remove(host).apply();
                    refresh(host);
                    app.toast("Style removed");
                    return;
                }
                Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip");
                try { app.startActivityForResult(intent, PICK); }
                catch (Exception e) { app.toast("No ZIP file picker available"); }
            }).setNegativeButton("Close", null).show();
    }

    void load(Uri uri) {
        if (uri == null || !"content".equals(uri.getScheme())) return;
        app.io.execute(() -> {
            try (InputStream stream = app.getContentResolver().openInputStream(uri)) {
                final Style style = parse(stream);
                app.ui(() -> confirm(style));
            } catch (Exception e) {
                app.ui(() -> app.toast("Use a CSS-only MV3 ZIP for up to 16 exact HTTPS hosts, up to 64 KiB unpacked"));
            }
        });
    }

    private void confirm(Style style) {
        if (app.isFinishing() || app.isDestroyed()) return;
        java.util.Set<String> combined=new java.util.HashSet<>(styles.getAll().keySet());
        combined.addAll(Arrays.asList(style.hosts));
        if (combined.size()>16) {
            app.toast("Remove a style first (16 sites maximum)");
            return;
        }
        new AlertDialog.Builder(app).setTitle("Apply style to these sites?")
            .setMessage(android.text.TextUtils.join("\n",style.hosts)+"\n\nThis replaces the style for each listed host in regular tabs. CSS can hide or change page content. Only install styles you trust.")
            .setPositiveButton("Apply", (dialog, which) -> {
                SharedPreferences.Editor editor=styles.edit();
                for(String host:style.hosts) editor.putString(host,style.css);
                editor.apply();
                for(String host:style.hosts) refresh(host);
            }).setNegativeButton("Cancel",null).show();
    }

    private void refresh(String host) {
        for (GeckoBrowserActivity.Tab tab : app.tabs) {
            if (host.equals(tab.host)) apply(tab, tab.url);
        }
    }

    void apply(GeckoBrowserActivity.Tab tab, String url) {
        if (tab.priv || tab.home || tab.errorPage || url == null) return;
        Uri uri = Uri.parse(url);
        String host = uri.getHost();
        if (!"https".equals(uri.getScheme()) || host == null || !host.equals(tab.host)) return;
        String css = styles.getString(host, "");
        app.siteStyle(tab, host, css, "(function(){if(location.protocol!=='https:'||location.hostname!=="
            + Store.q(host) + ")return;var s=document.querySelector('style[data-nb-site-style]');"
            + "if(s)s.remove();var css=" + Store.q(css) + ";if(!css)return;"
            + "s=document.createElement('style');s.setAttribute('data-nb-site-style','');"
            + "s.textContent=css;(document.head||document.documentElement).appendChild(s)})()",null);
    }

    static final class Style {
        final String host, css;
        final String[] hosts;
        Style(String[] hosts, String css) { this.hosts=hosts; this.host = hosts[0]; this.css = css; }
    }

    private static void only(JSONObject obj, String... keys) throws IOException {
        Iterator<String> it = obj.keys();
        while (it.hasNext()) if (!Arrays.asList(keys).contains(it.next())) throw new IOException();
    }

    static Style parse(InputStream input) throws Exception {
        Map<String,String> files = new HashMap<>();
        try (ZipInputStream zip = new ZipInputStream(input)) {
            byte[] buf = new byte[4096];
            int total = 0, count = 0;
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (++count > 10 || files.containsKey(name) ||
                    !(name.equals("manifest.json") || name.matches("[a-zA-Z0-9_-]+\\.css"))) throw new IOException();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                int n;
                while ((n = zip.read(buf)) != -1) {
                    total += n;
                    if (total > 65536) throw new IOException();
                    out.write(buf,0,n);
                }
                files.put(name,out.toString("UTF-8"));
            }
        }
        JSONObject m = new JSONObject(files.get("manifest.json"));
        only(m,"manifest_version","name","description","version","content_scripts");
        if (m.getInt("manifest_version") != 3 || m.getString("name").isEmpty() ||
            m.getString("version").isEmpty()) throw new IOException();
        JSONArray scripts = m.getJSONArray("content_scripts");
        if (scripts.length() != 1) throw new IOException();
        JSONObject rule = scripts.getJSONObject(0);
        only(rule,"matches","css");
        JSONArray matches = rule.getJSONArray("matches");
        if(matches.length()<1 || matches.length()>16) throw new IOException();
        java.util.LinkedHashSet<String> sites=new java.util.LinkedHashSet<>();
        for(int i=0;i<matches.length();i++){
            String pattern=matches.getString(i);
            if(!pattern.matches("https://[a-z0-9.-]+/\\*")) throw new IOException();
            String site=pattern.substring(8,pattern.length()-2);
            if(site.length()>253 || !site.equals(java.net.URI.create(pattern).getHost()) ||
                !site.contains(".") || site.endsWith(".") || !sites.add(site)) throw new IOException();
        }
        StringBuilder css = new StringBuilder();
        JSONArray sheets = rule.getJSONArray("css");
        if (sheets.length() > 9) throw new IOException();
        for (int i = 0; i < sheets.length(); i++) {
            String path = sheets.getString(i);
            if (!path.endsWith(".css") || !files.containsKey(path)) throw new IOException();
            css.append(files.remove(path)).append('\n');
        }
        String text = css.toString().trim();
        // No imports, escape sequences, comments or resource-loading functions.
        if (text.isEmpty() || text.contains("@") || text.contains("\\") || text.contains("/*")
            || text.contains("(") || text.contains("<")) throw new IOException();
        return new Style(sites.toArray(new String[0]),text);
    }
}
