"""Check the native cleanup sequence with Java fakes. No Android or Gecko runtime."""
import re
import subprocess
import tempfile
from pathlib import Path

ROOT=Path(__file__).resolve().parents[1]
source=next(ROOT.rglob("GeckoBrowserActivity.java")).read_text()
methods=source[source.index("    private void exitBrowser("):source.index("    private void addToHome(")]
panel=(ROOT/"app/src/main/assets/ui/panel.html").read_text()
assert len(re.findall('data-act="cleanup_exit"',panel))==1
assert "if (prefs == null || exiting) return;" in source
incoming=source[source.index("    @Override protected void onNewIntent("):source.index("    private void dismissSharedText(")]
assert incoming.index("if (exiting) return;") < incoming.index("confirmSharedText(intent)")
assert incoming.index("if (exiting) return;") < incoming.index("newTab(data, false);")
head=r"""
import java.util.*;
import java.util.function.Function;
class CleanExitChecks {
    boolean exiting, fullscreen, fsClosed, stats, finished, stopped, destroyed, thrown, prefFail;
    int saved;
    Object mediaTab;
    List<Tab> tabs = new ArrayList<>(List.of(new Tab())), closed = new ArrayList<>(), pendingWindows = new ArrayList<>();
    Tab cur = tabs.get(0);
    final List<String> keys = new ArrayList<>();
    Runnable delayed;
    static final class Tab {}
    final class Handler {
      void post(Runnable r) { r.run(); }
      void postDelayed(Runnable r,long ms) { check(ms==15000L); delayed=r; }
    }
    final Handler ui = new Handler();
    final java.util.concurrent.Executor io = Runnable::run;
    final class SharedPreferences {
      Editor edit(){return new Editor();}
      final class Editor {
        Editor remove(String k){ keys.add(k); return this; }
        boolean commit(){return !prefFail;}
      }
    }
    final SharedPreferences prefs = new SharedPreferences();
    final class StorageController {
      static class ClearFlags { static final long COOKIES=1,AUTH_SESSIONS=2,DOM_STORAGES=4,ALL_CACHES=8; }
      final class Result {
        Function<Void,Void> done; Function<Exception,Void> failed;
        void then(Function<Void,Void> d,Function<Exception,Void> f){done=d;failed=f;}
      }
      final Result r=new Result();
      Result clearData(long flag){check(tabs.isEmpty()&&flag==15);if(thrown)throw new IllegalStateException();return r;}
    }
    final StorageController st = new StorageController();
    final class Runtime { StorageController getStorageController(){return st;} }
    final Runtime runtime=new Runtime();
    static class View {
      static final int GONE=8,VISIBLE=0; int visibility=-1;
      void setVisibility(int x){visibility=x;} void setOnClickListener(java.util.function.Consumer<View> l){}
    }
    static class AlertDialog {
      static int BUTTON_NEGATIVE=-2; final View button=new View();String title, message;
      void show(){} void dismiss(){} void setMessage(String m){message=m;}
      View getButton(int v){return button;}
      static class Builder {
        final AlertDialog d=new AlertDialog(); Builder(CleanExitChecks a){}
        Builder setTitle(String s){d.title=s;return this;} Builder setMessage(String s){d.message=s;return this;}
        Builder setCancelable(boolean v){return this;}
        Builder setNegativeButton(String s, Object o){return this;}
        Builder setPositiveButton(String s, java.util.function.BiConsumer<Object,Integer> o){return this;}
        AlertDialog create(){return d;} AlertDialog show(){return d;}
      }
    }
    AlertDialog exitCleanupDialog;
    static class MediaService { static void stop(CleanExitChecks x){x.stopped=true;} }
    static class Stage {void removeAllViews() {}}
    final Stage stage = new Stage();
    void saveSession(){saved++;} void saveStats(){stats=true;} void clearPageFullscreen(){fsClosed=true;}
    void setFullscreen(boolean b){fullscreen=b;} void closeSession(Tab t){} void mediaGone(Object t){}
    boolean isDestroyed(){return destroyed;} boolean isFinishing(){return finished;}
    void finishAndRemoveTask(){finished=true;} void toast(String s){}
    static void check(boolean ok){if(!ok)throw new AssertionError();}
"""
tail=r"""
    public static void main(String[] args) {
        var off=new CleanExitChecks(); off.exitBrowser(false,false);
        check(off.finished&&off.stopped&&off.saved==1&&off.keys.isEmpty());
        var automatic=new CleanExitChecks(); automatic.exitBrowser(true,false);
        check(!automatic.finished&&automatic.saved==1&&automatic.keys.equals(List.of("history"))&&automatic.fsClosed);
        automatic.exitBrowser(true,true);
        check(automatic.keys.equals(List.of("history")));
        automatic.delayed.run();
        check(!automatic.finished&&automatic.exitCleanupDialog.button.visibility==View.VISIBLE);
        automatic.st.r.done.apply(null);
        check(automatic.finished&&automatic.exitCleanupDialog==null);
        var manual=new CleanExitChecks(); manual.exitBrowser(true,true);
        check(manual.saved==0&&manual.keys.equals(List.of("history","session","session_index")));
        manual.st.r.failed.apply(new Exception());
        check(!manual.finished&&manual.exitCleanupDialog.title.startsWith("Cleanup could not"));
        var thrower=new CleanExitChecks(); thrower.thrown=true; thrower.exitBrowser(true,false);
        check(!thrower.finished&&thrower.exitCleanupDialog.title.startsWith("Cleanup could not"));
        var prefFail=new CleanExitChecks(); prefFail.prefFail=true; prefFail.exitBrowser(true,true);
        prefFail.st.r.done.apply(null);
        check(!prefFail.finished&&prefFail.exitCleanupDialog.title.startsWith("Cleanup could not"));
        var busy=new CleanExitChecks(); busy.pendingWindows.add(new Tab()); busy.exitBrowser(true,false);
        check(!busy.exiting&&!busy.finished&&busy.keys.isEmpty());
        System.out.println("8 clean-exit scenarios passed (Java fakes)");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    p=Path(tmp)/"CleanExitChecks.java"
    p.write_text(head+methods+tail)
    subprocess.run(["java",str(p)],check=True)
