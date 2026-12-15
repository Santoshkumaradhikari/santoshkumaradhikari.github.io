package np.com.santoshkumaradhikari.battery;

import android.app.StatusBarManager;
import android.content.ComponentName;
import android.content.Context;
import android.graphics.drawable.Icon;
import android.os.Build;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.widget.Toast;

/** Quick Settings tile: one-tap on/off for the lock-screen charging screen. */
public final class ChargeTile extends TileService {
    @Override public void onStartListening() { update(); }

    @Override public void onClick() {
        Prefs p = new Prefs(this);
        p.put(Prefs.CHARGE_SCREEN, !p.b(Prefs.CHARGE_SCREEN, false));
        update();
    }

    private void update() {
        Tile t = getQsTile();
        if (t == null) return;
        boolean on = new Prefs(this).b(Prefs.CHARGE_SCREEN, false);
        t.setState(on ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        t.setLabel("Charging screen");
        if (Build.VERSION.SDK_INT >= 29) t.setSubtitle(on ? "On" : "Off");
        t.updateTile();
    }

    static void refresh(Context c) {
        try { requestListeningState(c, new ComponentName(c, ChargeTile.class)); } catch (RuntimeException ignored) { }
    }

    static void requestAdd(Context c) {
        if (Build.VERSION.SDK_INT < 33) return;
        StatusBarManager sb = c.getSystemService(StatusBarManager.class);
        sb.requestAddTileService(new ComponentName(c, ChargeTile.class), "Charging screen",
                Icon.createWithResource(c, R.drawable.ic_stat_battery), c.getMainExecutor(), r -> {
                    if (r == StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED)
                        Toast.makeText(c, "Already in Quick Settings", Toast.LENGTH_SHORT).show();
                });
    }
}
