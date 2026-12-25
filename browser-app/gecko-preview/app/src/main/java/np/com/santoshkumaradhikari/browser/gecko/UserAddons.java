package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.TextView;
import android.text.TextWatcher;
import android.text.Editable;
import org.json.JSONObject;
import java.net.HttpURLConnection;
import java.net.URL;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.BooleanSupplier;
import android.widget.Toast;

import org.mozilla.geckoview.AllowOrDeny;
import org.mozilla.geckoview.GeckoResult;
import org.mozilla.geckoview.WebExtension;
import org.mozilla.geckoview.WebExtensionController;

import java.util.ArrayList;
import java.util.Arrays;

/** User-initiated AMO installs only; Gecko validates manifest and Mozilla signature. */
final class UserAddons implements WebExtensionController.PromptDelegate {
    private final Activity activity;
    private final WebExtensionController controller;
    private boolean installing;
    private String expectedGuid;
    private final BooleanSupplier torEnabled;
    private final java.util.function.Consumer<String> openOptions;
    private boolean closed;
    private AlertDialog catalogueDialog;
    private AlertDialog permissionDialog;
    private GeckoResult<WebExtension.PermissionPromptResponse> pendingPrompt;

    private boolean optedIn() {
        return activity.getSharedPreferences("experimental_addons", Activity.MODE_PRIVATE)
                .getBoolean("install_enabled", false);
    }

    private void setOptIn(boolean enabled) {
        activity.getSharedPreferences("experimental_addons", Activity.MODE_PRIVATE)
                .edit().putBoolean("install_enabled", enabled).apply();
    }

    void close() {
        closed = true;
        if (catalogueDialog != null) catalogueDialog.dismiss();
        resolvePrompt(false);
        if (permissionDialog != null) permissionDialog.dismiss();
        permissionDialog = null;
    }

    private void resolvePrompt(boolean allow) {
        if (pendingPrompt == null) return;
        GeckoResult<WebExtension.PermissionPromptResponse> p = pendingPrompt;
        pendingPrompt = null;
        p.complete(answer(allow && installing && active() && optedIn() && !torEnabled.getAsBoolean()));
    }

    UserAddons(Activity activity, WebExtensionController controller, BooleanSupplier torEnabled, java.util.function.Consumer<String> openOptions) {
        this.activity = activity;
        this.controller = controller;
        this.torEnabled = torEnabled;
        this.openOptions = openOptions;
        controller.setPromptDelegate(this);
    }

    static boolean amoPackage(String url) { return FirefoxCatalogue.packageUrl(url); }

    private boolean active() { return !closed && !activity.isFinishing() && !activity.isDestroyed(); }
    private void tell(String line) {
        if (active()) Toast.makeText(activity, line, Toast.LENGTH_LONG).show();
    }

    void show(Runnable styles, java.util.function.Consumer<String> open) {
        if (installing) { tell("Finish the current add-on installation first."); return; }
        boolean enabled = optedIn();
        ArrayList<String> actions = new ArrayList<>(Arrays.asList("Manage CSS site styles", "Manage installed Firefox add-ons",
                enabled ? "Disable experimental installs" : "Enable experimental installs"));
        actions.add("Browse Firefox extensions · 21 curated");
        actions.add("Find more on Mozilla Add-ons");
        if (enabled) actions.add("Install signed Firefox add-on");
        new AlertDialog.Builder(activity).setTitle("Site styles and add-ons")
                .setItems(actions.toArray(new String[0]), (d, i) -> {
                    if (i == 0) styles.run();
                    else if (i == 1) list();
                    else if (i == 3) recommended(open);
                    else if (i == 4) open.accept("https://addons.mozilla.org/en-US/android/");
                    else if (i == 5 && optedIn()) choosePackage();
                    else if (i == 2 && enabled) { setOptIn(false); show(styles, open); }
                    else if (i == 2) new AlertDialog.Builder(activity).setTitle("Enable experimental add-on installs?")
                            .setMessage("Add-ons can read or change pages and privacy settings according to permissions. Install only one full ad blocker at a time; built-in Shields may overlap. Disable add-ons before using Tor or sensitive sites. Proxy extensions are not supported in Lab. Not all extension features work. Turning installs off does not disable installed add-ons.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Enable", (x, y) -> { setOptIn(true); show(styles, open); }).show();
                }).setNegativeButton("Close", null).show();
    }

    private void recommended(java.util.function.Consumer<String> open) {
        if (!active()) return;
        LinearLayout box=new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int padding=(int)(16*activity.getResources().getDisplayMetrics().density);
        box.setPadding(padding,0,padding,0);
        TextView intro=new TextView(activity);
        intro.setText("Official Mozilla listings · 21 optional extensions. Installation and permissions are reviewed separately. Choose one full ad blocker; not every Firefox feature is supported.");
        box.addView(intro);
        EditText query=new EditText(activity); query.setSingleLine(true); query.setHint("Search extensions");
        box.addView(query);
        ListView list=new ListView(activity);
        ArrayAdapter<String> adapter=new ArrayAdapter<>(activity,android.R.layout.simple_list_item_1,new ArrayList<>());
        list.setAdapter(adapter);
        List<FirefoxCatalogue.Entry> visible=new ArrayList<>();
        Runnable refresh=()->{
            visible.clear(); visible.addAll(FirefoxCatalogue.search(query.getText().toString()));
            adapter.clear(); for(FirefoxCatalogue.Entry e:visible) adapter.add(e.label());
            adapter.notifyDataSetChanged();
        };
        query.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void onTextChanged(CharSequence s,int start,int before,int count){refresh.run();}
            public void afterTextChanged(Editable e){}
        });
        box.addView(list,new LinearLayout.LayoutParams(-1,(int)(activity.getResources().getDisplayMetrics().heightPixels*0.40)));
        refresh.run();
        catalogueDialog=new AlertDialog.Builder(activity).setTitle("Firefox extension catalogue").setView(box)
            .setNegativeButton("Close",null).setNeutralButton("More extensions",(d,i)->open.accept("https://addons.mozilla.org/en-US/android/")).create();
        list.setOnItemClickListener((parent,view,pos,id)->{
            if(pos<0 || pos>=visible.size()) return;
            FirefoxCatalogue.Entry e=visible.get(pos);
            catalogueDialog.dismiss();
            AlertDialog.Builder detail=new AlertDialog.Builder(activity).setTitle(e.name)
                .setMessage(e.description+"\n\nListed for Firefox for Android. Nepal Browser compatibility is experimental. Mozilla receives the request when you check its package. No private tab access. Extensions may conflict with built-in controls.")
                .setNegativeButton("Back",(d,i)->recommended(open))
                .setNeutralButton("Official listing",(d,i)->open.accept(e.listing()));
            if(e.installable) detail.setPositiveButton("Review & install",(d,i)->{
                if(torEnabled.getAsBoolean()){tell("Turn off Tor mode before managing extension installs.");return;}
                if(!optedIn()){
                    new AlertDialog.Builder(activity).setTitle("Enable experimental extension installs?")
                        .setMessage("Add-ons may read or alter websites and security settings. Install only trusted add-ons. You will review actual permissions next.")
                        .setNegativeButton("Cancel",null).setPositiveButton("Enable & check",(x,y)->{setOptIn(true);resolve(e);}).show();
                }else resolve(e);
            });
            detail.show();
        });
        catalogueDialog.show();

    }

    /** No background catalogue fetch. Resolve the current public Android package only after the user's tap. */
    private void resolve(FirefoxCatalogue.Entry e) {
        if(!active() || installing || !optedIn() || !e.installable || torEnabled.getAsBoolean()) return;
        installing=true; tell("Checking official Mozilla package…");
        new Thread(()->{
            String link=null;
            HttpURLConnection c=null;
            try {
                c=(HttpURLConnection)new URL(e.api()).openConnection();
                c.setInstanceFollowRedirects(false); c.setConnectTimeout(12000); c.setReadTimeout(12000);
                c.setRequestProperty("Accept","application/json");
                if(c.getResponseCode()!=200) throw new java.io.IOException("AMO unavailable");
                ByteArrayOutputStream buf=new ByteArrayOutputStream();
                try(InputStream in=c.getInputStream()){
                    byte[] chunk=new byte[8192]; int n;
                    while((n=in.read(chunk))!=-1){if(buf.size()+n>2*1024*1024)throw new java.io.IOException("Response too large");buf.write(chunk,0,n);}
                }
                JSONObject data=new JSONObject(new String(buf.toByteArray(),StandardCharsets.UTF_8));
                JSONObject version=data.getJSONObject("current_version"), file=version.getJSONObject("file"),
                    android=version.getJSONObject("compatibility").getJSONObject("android");
                if(!e.guid.equals(data.optString("guid")) || !e.slug.equals(data.optString("slug")) ||
                    !"public".equals(file.optString("status")) ||
                    !FirefoxCatalogue.supports162(android.optString("min"),android.optString("max")) ||
                    !amoPackage(file.optString("url"))) throw new java.io.IOException("Incompatible metadata");
                org.json.JSONArray permissions=file.optJSONArray("permissions");
                if(permissions!=null)for(int i=0;i<permissions.length();i++)if("proxy".equals(permissions.optString(i)))throw new java.io.IOException("Proxy not supported");
                link=file.getString("url");
            } catch(Exception ignored) { } finally {if(c!=null)c.disconnect();}
            final String selected=link;
            activity.runOnUiThread(()->{
                installing=false;
                if(!active() || !optedIn() || torEnabled.getAsBoolean())return;
                if(selected==null){tell("No compatible public Android package verified. Open its official listing.");return;}
                install(selected,e.guid);
            });
        },"Firefox add-on lookup").start();
    }

    private void choosePackage() {
        EditText field = new EditText(activity);
        field.setSingleLine();
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        field.setHint("https://addons.mozilla.org/…/name.xpi");
        new AlertDialog.Builder(activity).setTitle("Install signed add-on")
                .setMessage("Paste the direct .xpi download link from addons.mozilla.org. Only compatible Mozilla-signed add-ons work. Add-ons can read or change sites you approve; browser toolbar buttons may not work.")
                .setView(field).setNegativeButton("Cancel", null)
                .setPositiveButton("Review permissions", (d, i) -> install(field.getText().toString().trim())).show();
    }

    private void install(String link) { install(link,null); }

    private void install(String link,String guid) {
        if (!amoPackage(link)) { tell("Use a direct .xpi file link from addons.mozilla.org."); return; }
        if (installing || !optedIn() || !active() || torEnabled.getAsBoolean()) { tell("Extension installation unavailable during Tor mode."); return; }
        expectedGuid=guid;
        installing = true;
        try {
            controller.install(link).accept(addon -> {
                installing = false; expectedGuid=null;
                tell("Add-on installed. Manage it under Site styles and add-ons.");
            }, e -> { installing = false; expectedGuid=null; tell("Add-on not installed. It may be incompatible, unsigned or cancelled."); });
        } catch (RuntimeException e) {
            installing = false; expectedGuid=null;
            tell("Could not start add-on installation.");
        }
    }

    @Override public GeckoResult<WebExtension.PermissionPromptResponse> onInstallPromptRequest(
            WebExtension addon, String[] permissions, String[] origins, String[] dataPermissions) {
        GeckoResult<WebExtension.PermissionPromptResponse> result = new GeckoResult<>();
        activity.runOnUiThread(() -> {
            if (!active() || !optedIn() || !installing || pendingPrompt != null || addon == null || addon.isBuiltIn || torEnabled.getAsBoolean() ||
                    (expectedGuid!=null && !expectedGuid.equals(addon.id)) || FirefoxCatalogue.proxyPermission(permissions)) {
                result.complete(answer(false));
                return;
            }
            pendingPrompt = result;
            permissionDialog = new AlertDialog.Builder(activity).setTitle("Allow " + name(addon) + "?")
                    .setMessage("Required permissions: " + values(permissions) + "\n\nSite access: " + values(origins)
                            + "\n\nDeclared data access: " + values(dataPermissions)
                            + "\n\nPrivate tab access is not granted. Extensions may change browser settings or contact their own services. Disable add-ons before Tor use.")
                    .setPositiveButton("Allow and install", (d, i) -> resolvePrompt(true))
                    .setNegativeButton("Deny", (d, i) -> resolvePrompt(false))
                    .setOnDismissListener(d -> { resolvePrompt(false); permissionDialog = null; }).show();
        });
        return result;
    }

    @Override public GeckoResult<AllowOrDeny> onUpdatePrompt(WebExtension e, String[] p, String[] o, String[] d) {
        // Do not silently accept new permissions on background updates.
        return GeckoResult.fromValue(AllowOrDeny.DENY);
    }

    @Override public GeckoResult<AllowOrDeny> onOptionalPrompt(WebExtension e, String[] p, String[] o, String[] d) {
        return GeckoResult.fromValue(AllowOrDeny.DENY);
    }

    private static WebExtension.PermissionPromptResponse answer(boolean allow) {
        return new WebExtension.PermissionPromptResponse(allow, false, false);
    }

    private static String values(String[] v) { return v == null || v.length == 0 ? "None" : Arrays.toString(v); }
    private static String name(WebExtension e) {
        return e.metaData == null || e.metaData.name == null ? e.id : e.metaData.name;
    }

    private void list() {
        controller.list().accept(results -> {
            if (!active()) return;
            ArrayList<WebExtension> entries = new ArrayList<>();
            ArrayList<String> labels = new ArrayList<>();
            if (results != null) for (WebExtension addon : results) {
                if (addon.isBuiltIn || addon.metaData == null) continue;
                entries.add(addon);
                labels.add(name(addon) + (addon.metaData.enabled ? " (On)" : " (Off)"));
            }
            if (entries.isEmpty()) { tell("No user-installed Firefox add-ons."); return; }
            new AlertDialog.Builder(activity).setTitle("Installed Firefox add-ons")
                    .setItems(labels.toArray(new String[0]), (d, i) -> manage(entries.get(i)))
                    .setNegativeButton("Close", null).show();
        }, e -> tell("Could not list add-ons."));
    }

    private void manage(WebExtension addon) {
        if (!active() || addon.isBuiltIn || addon.metaData == null) return;
        boolean wasEnabled = addon.metaData.enabled;
        ArrayList<String> actions=new ArrayList<>();
        actions.add(wasEnabled ? "Disable" : "Enable");
        boolean hasOptions=wasEnabled && FirefoxCatalogue.optionsUrl(addon.metaData.baseUrl,addon.metaData.optionsPageUrl);
        if(hasOptions) actions.add("Open extension settings");
        actions.add("Remove…");
        new AlertDialog.Builder(activity).setTitle(name(addon)+" · "+addon.metaData.version)
                .setItems(actions.toArray(new String[0]),(d,i)->{
            if(i==0) {
                if (!wasEnabled && torEnabled.getAsBoolean()) { tell("Disable Tor mode before enabling an extension."); return; }
                if (!wasEnabled && FirefoxCatalogue.proxyPermission(addon.metaData.requiredPermissions)) {tell("Proxy extensions are not supported.");return;}
                GeckoResult<WebExtension> task=wasEnabled ? controller.disable(addon,WebExtensionController.EnableSource.USER) :
                    controller.enable(addon,WebExtensionController.EnableSource.USER);
                task.accept(x->list(),e->tell("Could not change the add-on."));
            }else if(hasOptions && i==1){
                if(torEnabled.getAsBoolean()){tell("Extension settings unavailable with Tor mode.");return;}
                openOptions.accept(addon.metaData.optionsPageUrl);
            }else{
                new AlertDialog.Builder(activity).setTitle("Remove "+name(addon)+"?")
                    .setMessage("Removes the add-on and its local data.")
                    .setNegativeButton("Cancel",null).setPositiveButton("Remove",(x,y)->controller.uninstall(addon).accept(ignored->list(),e->tell("Could not remove the add-on."))).show();
            }
        }).setNegativeButton("Close",null).show();
    }
}
