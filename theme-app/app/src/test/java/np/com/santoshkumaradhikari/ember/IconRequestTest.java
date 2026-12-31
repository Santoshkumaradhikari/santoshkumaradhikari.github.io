package np.com.santoshkumaradhikari.ember;
import org.junit.Test;
import static org.junit.Assert.*;
public class IconRequestTest{
 @Test public void onlyChosenApps(){
  String[] names={"Private App","Chosen App"},components={"private.app/Main","chosen.app/Main"};
  assertNull(IconRequest.build(names,components,new boolean[]{false,false}));
  String out=IconRequest.build(names,components,new boolean[]{false,true});
  assertTrue(out.contains("Chosen App"));assertTrue(out.contains("chosen.app/Main"));assertFalse(out.contains("Private App"));assertFalse(out.contains("private.app/Main"));
 }
}
