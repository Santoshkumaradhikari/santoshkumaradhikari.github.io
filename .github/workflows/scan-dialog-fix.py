from pathlib import Path
from hashlib import sha256
root=Path('app/src/main/java/np/com/santoshkumaradhikari/scan')
p=root/'StudioDialogs.java'; assert sha256(p.read_bytes()).hexdigest()=='617f78c705118058aa0e1aacbf40e0be80f4d8837867f51b8c2209ea50e07061'
s=p.read_text()
def replace(old,new):
 global s
 assert s.count(old)==1,old
 s=s.replace(old,new)
replace('    private final boolean dark;','''    private final boolean dark;
    private final Context owner;
    private final java.util.Map<Integer,DialogInterface.OnClickListener> terminal=new java.util.LinkedHashMap<>();
    private DialogInterface.OnClickListener ordinary;
    private boolean ordinaryList;''')
replace('        super(c,dark?R.style.StudioDialogDark:R.style.StudioDialogLight);','        super(c,dark?R.style.StudioDialogDark:R.style.StudioDialogLight);owner=c;')
replace('    @Override public StudioDialogs setItems(CharSequence[] choices,DialogInterface.OnClickListener listener){','''    @Override public StudioDialogs setPositiveButton(CharSequence t,DialogInterface.OnClickListener l){terminal.put(DialogInterface.BUTTON_POSITIVE,l);super.setPositiveButton(t,null);return this;}
    @Override public StudioDialogs setNegativeButton(CharSequence t,DialogInterface.OnClickListener l){terminal.put(DialogInterface.BUTTON_NEGATIVE,l);super.setNegativeButton(t,null);return this;}
    @Override public StudioDialogs setNeutralButton(CharSequence t,DialogInterface.OnClickListener l){terminal.put(DialogInterface.BUTTON_NEUTRAL,l);super.setNeutralButton(t,null);return this;}
    @Override public StudioDialogs setPositiveButton(int t,DialogInterface.OnClickListener l){return setPositiveButton(getContext().getText(t),l);}
    @Override public StudioDialogs setNegativeButton(int t,DialogInterface.OnClickListener l){return setNegativeButton(getContext().getText(t),l);}
    @Override public StudioDialogs setNeutralButton(int t,DialogInterface.OnClickListener l){return setNeutralButton(getContext().getText(t),l);}
    @Override public StudioDialogs setItems(CharSequence[] choices,DialogInterface.OnClickListener listener){''')
replace("        // Use AlertDialog's own list and click dispatch so order, keyboard support,\n        // automatic dismissal and existing callback semantics are preserved.", "        // Preserve the list and keyboard navigation; close the current window before invoking an action.")
replace('        super.setAdapter(rows,listener);return this;', '        ordinary=listener;ordinaryList=true;super.setAdapter(rows,null);return this;')
replace('''    @Override public AlertDialog create(){
        AlertDialog dialog=super.create();
        dialog.setOnShowListener(ignored->style(dialog));
        return dialog;
    }''','''    @Override public AlertDialog create(){
        final java.util.Map<Integer,DialogInterface.OnClickListener> actions=new java.util.LinkedHashMap<>(terminal);
        final DialogInterface.OnClickListener row=ordinary; final boolean list=ordinaryList;
        AlertDialog dialog=super.create();
        final boolean[] chosen={false};
        dialog.setOnShowListener(ignored->{style(dialog);bindTerminal(dialog,actions,list,row,chosen);});
        return dialog;
    }
    @Override public AlertDialog show(){
        AlertDialog dialog=create();dialog.show();
        // Only bind close-only buttons immediately: callers may replace these
        // with validation or cancellation callbacks after show() returns.
        final boolean[] chosen={false};
        for(java.util.Map.Entry<Integer,DialogInterface.OnClickListener> e:terminal.entrySet()){
            if(e.getValue()!=null)continue;
            Button b=dialog.getButton(e.getKey());if(b!=null)b.setOnClickListener(v->closeOnce(dialog,chosen));
        }
        return dialog;
    }
    private boolean closeOnce(AlertDialog dialog,boolean[] chosen){
        if(chosen[0]||!dialog.isShowing()||dialog.getWindow()==null||!dialog.getWindow().getDecorView().isAttachedToWindow())return false;
        if(owner instanceof android.app.Activity a&&(a.isFinishing()||a.isDestroyed()))return false;
        chosen[0]=true;dialog.dismiss();return true;
    }
    private void bindTerminal(AlertDialog dialog,java.util.Map<Integer,DialogInterface.OnClickListener> actions,boolean list,DialogInterface.OnClickListener row,boolean[] chosen){
        for(java.util.Map.Entry<Integer,DialogInterface.OnClickListener> e:actions.entrySet()){
            final int which=e.getKey(); final DialogInterface.OnClickListener action=e.getValue();
            // Retain callers' custom validation buttons and native close-only buttons.
            if(action==null)continue;
            Button b=dialog.getButton(which);if(b!=null)b.setOnClickListener(v->{if(closeOnce(dialog,chosen))action.onClick(dialog,which);});
        }
        if(list&&dialog.getListView()!=null)dialog.getListView().setOnItemClickListener((a,v,pos,id)->{if(closeOnce(dialog,chosen)&&row!=null)row.onClick(dialog,pos);});
    }''')
p.write_text(s)
p=root/'MainActivity.java'; assert sha256(p.read_bytes()).hexdigest()=='53dfda4e2885543377804557995ef2353f2f8ac7feebe1e0ae5b6eff351cd959'
s=p.read_text()
replace('    private void compose(String kind){compose(kind,null);}', '''    private boolean dismissForAction(AlertDialog dialog,View button){
        if(isFinishing()||isDestroyed()||!dialog.isShowing()||dialog.getWindow()==null||!dialog.getWindow().getDecorView().isAttachedToWindow())return false;
        button.setEnabled(false);dialog.dismiss();return true;
    }
    private void compose(String kind){compose(kind,null);}''')
for a,b in [('dialog.dismiss();create(h,','if(!dismissForAction(dialog,v))return;create(h,'),('dialog.dismiss();using(note?','if(!dismissForAction(dialog,v))return;using(note?'),('flushFormCheckpoint();detachFormCheckpoint();dialog.dismiss();\n            create("Filled interactive form"','flushFormCheckpoint();detachFormCheckpoint();if(!dismissForAction(dialog,v))return;\n            create("Filled interactive form"'),('val.setText("");dialog.dismiss();using(title,','if(!dismissForAction(dialog,v))return;val.setText("");using(title,'),('a.dismiss();using("Signed"','if(!dismissForAction(a,v)){b.recycle();return;}using("Signed"')]:
 replace(a,b)
p.write_text(s)
p=Path('scripts/check-style-studio.py');s=p.read_text()
replace('"super.setAdapter(rows,listener)" in d,','"super.setAdapter(rows,null)" in d and "closeOnce(dialog,chosen)&&row!=null" in d,\n "chosen[0]=true;dialog.dismiss();return true;" in d and "if(action==null)continue;" in d,')
p.write_text(s)
print('Scan dialog lifecycle candidate applied')
