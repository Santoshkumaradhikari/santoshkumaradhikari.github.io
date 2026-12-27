from pathlib import Path
from hashlib import sha256
p=Path('android/app/src/main/java/np/com/santoshkumaradhikari/print/PrintActivity.java')
assert sha256(p.read_bytes()).hexdigest()=='4d628fcbe08e3b18d4720665424091beddd8a8ba3ce539fa44a268a6d10931d0'
s=p.read_text()
def replace(old,new):
 global s
 assert s.count(old)==1,old
 s=s.replace(old,new)
replace('  web=new WebView(this);layout.addView(web', '''  if(!fullWorkspaceSupported()){
   basicMode=true; showBasicWorkspace(layout); setContentView(layout);layout.requestApplyInsets();loaded=true;
   if(state==null)receive(getIntent());
   if(pendingShare!=null&&!hasPendingIncoming())openPendingShare();
   else if(recoverIncoming!=null){presentIncoming();if(pendingShare!=null){pendingShare=null;notice("A recovery document is pending. Finish it before sharing another PDF.");}}
   return;
  }
  web=new WebView(this);layout.addView(web''')
replace(' private static PrintAttributes.MediaSize customMedia(', ''' private static final int BASIC_PICK=28;
 private boolean basicMode=false;
 private TextView basicStatus,basicFile;
 private Button basicPrint,basicSave;
 private ImageView basicPreview;
 private android.graphics.Bitmap basicBitmap;
 private String basicToken;
 private int basicPages;
 static boolean modernWebViewVersion(String version){
  if(version==null)return false;
  try{return Integer.parseInt(version.split("[.]")[0])>=113;}catch(RuntimeException ex){return false;}
 }
 private boolean fullWorkspaceSupported(){
  try{
   android.content.pm.PackageInfo info=WebViewCompat.getCurrentWebViewPackage(this);
   return info!=null&&modernWebViewVersion(info.versionName)&&WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER);
  }catch(RuntimeException ex){return false;}
 }
 private TextView basicText(String value,int size){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextColor(0xff132d4b);t.setPadding(dp(8),dp(8),dp(8),dp(8));return t;}
 private void showBasicWorkspace(LinearLayout root){
  ScrollView sc=new ScrollView(this);LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(12),dp(8),dp(12),dp(16));sc.addView(box);root.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
  TextView title=basicText("Basic PDF workspace",21);title.setTypeface(Typeface.DEFAULT_BOLD);box.addView(title);
  box.addView(basicText("This WebView is too old or lacks the secure file bridge. Update Android System WebView for the full document studio. Basic mode provides local PDF preview, original-copy saving and Android printing only. Image editing, page layout, OCR and advanced tools are not available here.",15));
  box.addView(button("Open PDF",this::pickBasicPdf));
  basicFile=basicText("No PDF open",18);box.addView(basicFile);
  basicPreview=new ImageView(this);basicPreview.setScaleType(ImageView.ScaleType.FIT_CENTER);basicPreview.setContentDescription("First-page preview");basicPreview.setVisibility(View.GONE);box.addView(basicPreview,new LinearLayout.LayoutParams(-1,dp(190)));
  basicStatus=basicText("Choose an unencrypted PDF. Your original is unchanged.",15);box.addView(basicStatus);
  basicPrint=button("Print PDF",()->basicOutput(false));basicSave=button("Save original copy",()->basicOutput(true));basicPrint.setEnabled(false);basicSave.setEnabled(false);box.addView(basicPrint);box.addView(basicSave);
  box.addView(basicText("Print uses Android's selected print service. An original copy preserves all source PDF content, including any metadata; it is not redacted.",13));
 }
 private void resetBasic(){
  if(!basicMode||basicPreview==null)return;
  basicPreview.setImageDrawable(null);basicPreview.setVisibility(View.GONE);
  if(basicBitmap!=null)basicBitmap.recycle();basicBitmap=null;basicToken=null;basicPages=0;
  basicFile.setText("No PDF open");basicStatus.setText("Choose an unencrypted PDF. Your original is unchanged.");basicPrint.setEnabled(false);basicSave.setEnabled(false);
 }
 private void pickBasicPdf(){
  if(busy||saving!=null||scanInFlight||transfer!=null||hasPendingIncoming()){notice("Finish or recover the pending document first.");return;}
  try{startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/pdf"),BASIC_PICK);}catch(ActivityNotFoundException e){notice("No Android file picker is available.");}
 }
 private void openBasicPdf(RecoveryFiles.Pending input){
  if(busy)return;resetBasic();
  if(!"application/pdf".equals(input.mime())){basicStatus.setText("Only PDFs open in basic mode. Your pending document remains in Recover. Update WebView for other files.");return;}
  basicStatus.setText("Validating PDF locally…");busy=true;
  io.execute(()->{
   int count=0;android.graphics.Bitmap bitmap=null;RecoveryFiles.Pending accepted=null;String error=null;
   try{
    try(PDDocument d=PDDocument.load(input.file(),PdfResources.limited(cache,16L*1024*1024))){
     count=d.getNumberOfPages();if(d.isEncrypted()||!d.getCurrentAccessPermission().canPrint()||count<1||count>PrintRules.MAX_PAGES)throw new IOException("Locked, restricted or unsupported PDF.");
    }
    ParcelFileDescriptor fd=ParcelFileDescriptor.open(input.file(),ParcelFileDescriptor.MODE_READ_ONLY);
    try{
     android.graphics.pdf.PdfRenderer created=new android.graphics.pdf.PdfRenderer(fd);fd=null;
     try(android.graphics.pdf.PdfRenderer renderer=created){
      if(renderer.getPageCount()!=count)throw new IOException("PDF page count could not be verified.");
      try(android.graphics.pdf.PdfRenderer.Page first=renderer.openPage(0)){
       int w=first.getWidth(),h=first.getHeight();if(w<1||h<1)throw new IOException("Invalid page geometry.");
       double scale=Math.min(640.0/w,640.0/h);bitmap=android.graphics.Bitmap.createBitmap(Math.max(1,(int)Math.round(w*scale)),Math.max(1,(int)Math.round(h*scale)),android.graphics.Bitmap.Config.ARGB_8888);
       bitmap.eraseColor(android.graphics.Color.WHITE);first.render(bitmap,null,null,android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
      }
     }
    }finally{if(fd!=null)fd.close();}
    accepted=input.acknowledged()?input:RecoveryFiles.acknowledge(recoveryDir,input);
   }catch(Exception|OutOfMemoryError ex){error="Could not validate and preview this PDF. Your original is unchanged; use Recover to retry or discard the staged copy.";}
   final int pages=count;final android.graphics.Bitmap result=bitmap;final RecoveryFiles.Pending ready=accepted;final String failure=error;
   runOnUiThread(()->{busy=false;
    if(isFinishing()||isDestroyed()||failure!=null||ready==null){if(result!=null)result.recycle();if(!isFinishing()&&!isDestroyed())basicStatus.setText(failure==null?"PDF validation unavailable.":failure);return;}
    recoverIncoming=ready;setIncoming(ready);basicToken=ready.token();basicPages=pages;basicBitmap=result;basicPreview.setImageBitmap(result);basicPreview.setVisibility(View.VISIBLE);
    basicFile.setText(ready.label()+" • "+pages+" pages");basicStatus.setText("Validated PDF · first-page preview. Original unchanged.");basicPrint.setEnabled(manager!=null);basicSave.setEnabled(true);
   });
  });
 }
 private void basicOutput(boolean save){
  if(busy||saving!=null){notice("A file operation is already in progress.");return;}
  if(basicToken==null||recoverIncoming==null||!basicToken.equals(recoverIncoming.token())||!recoverIncoming.file().isFile()){notice("Open and validate a PDF first.");return;}
  if(save&&recoverSave!=null){notice("A previous output is in Recover. Finish that save first.");return;}
  if(!save&&manager==null){notice("Android printing is unavailable.");return;}
  final RecoveryFiles.Pending input=recoverIncoming;final int pages=basicPages;busy=true;basicStatus.setText("Preparing a separate local copy…");
  io.execute(()->{File copy=null;RecoveryFiles.Pending staged=null;String error=null;
   try{long size=input.file().length();if(size<1||size>PrintRules.MAX_BYTES||cache.getUsableSpace()<BatchBounds.RESERVE+size)throw new IOException("Not enough storage or unsupported file size.");
    copy=File.createTempFile("basic-copy-",".pdf",cache);SafeFileCopy.save(input.file(),PdfResources.bounded(new FileOutputStream(copy),PrintRules.MAX_BYTES,cache));
    if(save)staged=RecoveryFiles.stage(recoveryDir,"save",copy,input.label(),"application/pdf","");
   }catch(Exception|OutOfMemoryError ex){if(copy!=null)copy.delete();error="Could not prepare a separate copy. Original unchanged.";}
   final File output=copy;final RecoveryFiles.Pending pending=staged;final String failure=error;
   runOnUiThread(()->{busy=false;
    if(isDestroyed()||isFinishing()){if(pending==null&&output!=null)output.delete();return;}
    if(failure!=null){basicStatus.setText(failure);return;}
    if(pending!=null){recoverSave=pending;try{showSavePicker();basicStatus.setText("Choose where to save the original copy.");}catch(RuntimeException ex){basicStatus.setText("Save picker unavailable. Prepared copy remains in Recover.");}}
    else try{manager.print(input.label(),new PdfPrintAdapter(output,pages,input.label()),new PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setColorMode(PrintAttributes.COLOR_MODE_COLOR).setMinMargins(PrintAttributes.Margins.NO_MARGINS).build());basicStatus.setText("Android print dialog opened. Check paper size and pages.");}catch(RuntimeException ex){if(output!=null)output.delete();basicStatus.setText("Android print dialog unavailable. Original unchanged.");}
   });
  });
 }
 private static PrintAttributes.MediaSize customMedia(''')
replace(' private void diagnostics(){\n', ' private void diagnostics(){\n  if(basicMode){notice("Basic PDF mode: update Android System WebView for full layout and calibration tools. Android printer settings and PDF printing remain available.");return;}\n')
replace('if(mime==null||!mimeAllowed(mime))throw new IOException("Unsupported shared file.");','if(mime==null||!mimeAllowed(mime)||(basicMode&&!"application/pdf".equals(mime)))throw new IOException("Unsupported shared file.");')
replace('  Uri u=result==RESULT_OK&&data!=null?data.getData():null;','''  Uri u=result==RESULT_OK&&data!=null?data.getData():null;
  if(request==BASIC_PICK&&basicMode){if(u!=null&&"content".equals(u.getScheme())){pendingShare=u;openPendingShare();}return;}''')
replace('  setIncoming(recoverIncoming);\n  web.evaluateJavascript(', '  setIncoming(recoverIncoming);\n  if(basicMode){openBasicPdf(recoverIncoming);return;}\n  web.evaluateJavascript(')
replace('if(isFinishing()||isDestroyed())return;Toast.makeText(this,message,Toast.LENGTH_LONG).show();','if(isFinishing()||isDestroyed())return;if(basicMode&&basicStatus!=null)basicStatus.setText(message);Toast.makeText(this,message,Toast.LENGTH_LONG).show();')
replace('recoverIncoming=null;incoming=null;incomingToken=null;}).show());}', 'recoverIncoming=null;incoming=null;incomingToken=null;resetBasic();}).show());}')
replace('recoverIncoming=null;recoverSave=null;incoming=null;incomingToken=null;File[] all=', 'recoverIncoming=null;recoverSave=null;incoming=null;incomingToken=null;resetBasic();File[] all=')
replace('@Override protected void onDestroy(){if(ocrCancel', '@Override protected void onDestroy(){resetBasic();if(ocrCancel')
p.write_text(s)
print('Native WebView fallback patch applied',sha256(p.read_bytes()).hexdigest())

test=Path('android/app/src/test/java/np/com/santoshkumaradhikari/print/ModernWebViewVersionTest.java')
assert not test.exists()
test.write_text("""package np.com.santoshkumaradhikari.print;
import org.junit.Test;
import static org.junit.Assert.*;
public final class ModernWebViewVersionTest {
 @Test public void minimumVerifiedVersion(){
  assertFalse(PrintActivity.modernWebViewVersion("74.0.3729.185"));
  assertFalse(PrintActivity.modernWebViewVersion("112.0.0.0"));
  assertTrue(PrintActivity.modernWebViewVersion("113.0.5672.136"));
  assertTrue(PrintActivity.modernWebViewVersion("162.0.0.1"));
  assertFalse(PrintActivity.modernWebViewVersion(null));
  assertFalse(PrintActivity.modernWebViewVersion("unknown"));
 }
}
""")
