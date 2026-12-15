package np.com.santoshkumaradhikari.ember;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Bundle;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.ScrollView;

import java.util.List;

/** Icon picker for launchers: returns the chosen Ember icon as a bitmap and as a resource. */
public class PickActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        float dp = getResources().getDisplayMetrics().density;
        GridLayout grid = new GridLayout(this);
        grid.setColumnCount(4);
        int pad = (int) (12 * dp);
        grid.setPadding(pad, pad, pad, pad);
        int size = (getResources().getDisplayMetrics().widthPixels - 2 * pad) / 4;
        List<String> names = Pack.drawables(this);
        for (String n : names) {
            int id = Pack.id(this, n);
            if (id == 0) continue;
            ImageView iv = new ImageView(this);
            iv.setImageResource(id);
            int p = (int) (10 * dp);
            iv.setPadding(p, p, p, p);
            iv.setContentDescription(n.replace("ember_", "").replace('_', ' '));
            iv.setOnClickListener(v -> pick(n, id));
            grid.addView(iv, new GridLayout.LayoutParams(new android.view.ViewGroup.LayoutParams(size, size)));
        }
        ScrollView sv = new ScrollView(this);
        sv.addView(grid);
        setContentView(sv);
    }

    private void pick(String name, int id) {
        Intent r = new Intent();
        Bitmap bm = BitmapFactory.decodeResource(getResources(), id);
        if (bm != null) r.putExtra("icon", bm);
        r.putExtra(Intent.EXTRA_SHORTCUT_ICON_RESOURCE, Intent.ShortcutIconResource.fromContext(this, id));
        r.setData(android.net.Uri.parse("android.resource://" + getPackageName() + "/" + id));
        setResult(RESULT_OK, r);
        finish();
    }
}
