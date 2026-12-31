package np.com.santoshkumaradhikari.ask;
import org.junit.Test;
import static org.junit.Assert.*;
import org.json.JSONArray;
import org.json.JSONObject;
public class RepairTest {
 @Test public void savedAnswersStayAfterTheUpdate() throws Exception {
   java.io.File d=java.nio.file.Files.createTempDirectory("ask").toFile();
   String before="[{\"k\":\"who built dharahara\",\"t\":\"Bhimsen Thapa\",\"s\":\"Wikipedia\",\"at\":1},{\"k\":\"5 3 x\",\"t\":\"old\",\"s\":\"w\",\"at\":1}]";
   java.nio.file.Files.write(new java.io.File(d,"answers.json").toPath(),before.getBytes("UTF-8"));
   Memory m=new Memory(d);
   assertEquals("Bhimsen Thapa",m.find("Who built Dharahara?").text);
   assertNull(m.find("Who did not build Dharahara?"));
   assertNull(m.find("5-3 x"));
   m.put("What is 5.5 kg in lb?","12.1","t");
   assertEquals("12.1",m.find("what is  5.5 kg in lb").text);
   assertNull(m.find("What is 5 5 kg in lb?"));assertNull(m.find("What is 55 kg in lb?"));
   assertEquals("Bhimsen Thapa",new Memory(d).find("who built dharahara").text);
 }
 @Test public void noPlaintextOrEmbeddedCredentials(){
   assertTrue(Net.https("https://example.com/v1"));
   assertFalse(Net.https("http://example.com"));
   assertFalse(Net.https("https://key@example.com"));
   assertFalse(Net.https("file:///etc/passwd"));
   assertFalse(Net.https("https:///invalid"));
 }
 @Test public void publisherDigestAndSize() throws Exception {
   String sha="0123456789abcdef".repeat(4);
   JSONArray files=new JSONArray().put(new JSONObject().put("rfilename","model.task").put("lfs",new JSONObject().put("sha256",sha).put("size",1024)));
   assertEquals(sha,ModelFetcher.digestFor(files,"model.task",1024));
   assertNull(ModelFetcher.digestFor(files,"model.task",1025));
   assertNull(ModelFetcher.digestFor(files,"other.task",1024));
   assertFalse(ModelFiles.validDigest("abc"));
   assertTrue(ModelFiles.validSize(1024));assertFalse(ModelFiles.validSize(1));assertFalse(ModelFiles.validSize(Long.MAX_VALUE));
   assertFalse(ModelFiles.validName("../model.task"));assertFalse(ModelFiles.validName("model.exe"));assertTrue(ModelFiles.validName("model.task"));
 }
}
