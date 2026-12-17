package np.com.santoshkumaradhikari.browser.gecko;

import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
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
        resolvePrompt(false);
        if (permissionDialog != null) permissionDialog.dismiss();
        permissionDialog = null;
    }

    private void resolvePrompt(boolean allow) {
        if (pendingPrompt == null) return;
        GeckoResult<WebExtension.PermissionPromptResponse> p = pendingPrompt;
        pendingPrompt = null;
        p.complete(answer(allow && installing && active() && optedIn()));
    }

    UserAddons(Activity activity, WebExtensionController controller) {
        this.activity = activity;
        this.controller = controller;
        controller.setPromptDelegate(this);
    }

    static boolean amoPackage(String url) {
        return url != null && url.length() <= 2048 && url.matches(
                "https://addons\\.mozilla\\.org/firefox/downloads/file/[0-9]+/[A-Za-z0-9._~+-]+\\.xpi");
    }

    private boolean active() { return !activity.isFinishing() && !activity.isDestroyed(); }
    private void tell(String line) {
        if (active()) Toast.makeText(activity, line, Toast.LENGTH_LONG).show();
    }

    void show(Runnable styles, java.util.function.Consumer<String> open) {
        if (installing) { tell("Finish the current add-on installation first."); return; }
        boolean enabled = optedIn();
        ArrayList<String> actions = new ArrayList<>(Arrays.asList("Manage CSS site styles", "Manage installed Firefox add-ons",
                enabled ? "Disable experimental installs" : "Enable experimental installs"));
        actions.add("Browse official ad and video add-ons");
        if (enabled) actions.add("Install signed Firefox add-on");
        new AlertDialog.Builder(activity).setTitle("Site styles and add-ons")
                .setItems(actions.toArray(new String[0]), (d, i) -> {
                    if (i == 0) styles.run();
                    else if (i == 1) list();
                    else if (i == 3) recommended(open);
                    else if (i == 4 && optedIn()) choosePackage();
                    else if (i == 2 && enabled) { setOptIn(false); show(styles, open); }
                    else if (i == 2) new AlertDialog.Builder(activity).setTitle("Enable experimental add-on installs?")
                            .setMessage("Add-ons can read or change pages according to the permissions you grant. Not all Firefox add-ons work in this preview. Turning installs off later does not disable installed add-ons; you can manage them separately.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Enable", (x, y) -> { setOptIn(true); show(styles, open); }).show();
                }).setNegativeButton("Close", null).show();
    }

    private void recommended(java.util.function.Consumer<String> open) {
        String[] labels={"uBlock Origin · ad and tracker filtering",
                "DeArrow · YouTube titles and thumbnails",
                "SponsorBlock · official alternative to built-in skipping"};
        String[] paths={"ublock-origin","dearrow","sponsorblock"};
        new AlertDialog.Builder(activity).setTitle("Official Mozilla Add-ons listings")
                .setItems(labels, (d,i) -> open.accept("https://addons.mozilla.org/en-US/android/addon/"+paths[i]+"/"))
                .setNegativeButton("Close", null).show();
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

    private void install(String link) {
        if (!amoPackage(link)) { tell("Use a direct .xpi file link from addons.mozilla.org."); return; }
        if (installing || !optedIn() || !active()) return;
        installing = true;
        try {
            controller.install(link).accept(addon -> {
                installing = false;
                tell("Add-on installed. Manage it under Site styles and add-ons.");
            }, e -> { installing = false; tell("Add-on not installed. It may be incompatible, unsigned or cancelled."); });
        } catch (RuntimeException e) {
            installing = false;
            tell("Could not start add-on installation.");
        }
    }

    @Override public GeckoResult<WebExtension.PermissionPromptResponse> onInstallPromptRequest(
            WebExtension addon, String[] permissions, String[] origins, String[] dataPermissions) {
        GeckoResult<WebExtension.PermissionPromptResponse> result = new GeckoResult<>();
        activity.runOnUiThread(() -> {
            if (!active() || !optedIn() || !installing || pendingPrompt != null || addon == null || addon.isBuiltIn) {
                result.complete(answer(false));
                return;
            }
            pendingPrompt = result;
            permissionDialog = new AlertDialog.Builder(activity).setTitle("Allow " + name(addon) + "?")
                    .setMessage("Required permissions: " + values(permissions) + "\n\nSite access: " + values(origins)
                            + "\n\nDeclared data access: " + values(dataPermissions)
                            + "\n\nPrivate tab access is not granted.")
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
        new AlertDialog.Builder(activity).setTitle(name(addon))
                .setPositiveButton(wasEnabled ? "Disable" : "Enable", (d, i) -> {
                    GeckoResult<WebExtension> task = wasEnabled
                            ? controller.disable(addon, WebExtensionController.EnableSource.USER)
                            : controller.enable(addon, WebExtensionController.EnableSource.USER);
                    task.accept(x -> list(), e -> tell("Could not change the add-on."));
                }).setNeutralButton("Remove…", (d, i) -> {
                    if (!active()) return;
                    new AlertDialog.Builder(activity).setTitle("Remove " + name(addon) + "?")
                            .setMessage("This removes the add-on and its local add-on data.")
                            .setNegativeButton("Cancel", null)
                            .setPositiveButton("Remove", (x, y) -> controller.uninstall(addon).accept(
                                    ignored -> list(), e -> tell("Could not remove the add-on."))).show();
                }).setNegativeButton("Close", null).show();
    }
}
