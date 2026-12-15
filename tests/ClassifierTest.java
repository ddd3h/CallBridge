package jp.callbridge.s24;
public final class ClassifierTest {
 static int count;
 static void test(String label,boolean expected,boolean actual){count++;if(expected!=actual)throw new AssertionError(label);}
 public static void main(String[] args){
  test("ordinary message",false,CallClassifier.incoming(false,false,false,false,false,"友人","着信中"));
  test("notification summary",false,CallClassifier.incoming(true,true,true,true,true,"",""));
  test("LINE call with two actions",true,CallClassifier.incoming(true,false,false,true,true,"友人","音声通話"));
  test("call full screen",true,CallClassifier.incoming(true,true,false,false,false,"友人","音声通話"));
  test("full screen call with Japanese text",true,CallClassifier.incoming(false,true,false,false,false,"友人","音声通話"));
  test("missed",false,CallClassifier.incoming(true,false,false,false,false,"友人","不在着信"));
  test("ongoing",false,CallClassifier.incoming(true,true,false,false,false,"友人","通話中"));
  test("generic call notification",false,CallClassifier.incoming(true,false,false,false,false,"友人","音声通話"));
  test("English incoming",true,CallClassifier.incoming(true,false,false,false,false,"Friend","Incoming voice call"));
  test("Japanese answer",true,CallClassifier.answer("応答"));
  test("English decline",true,CallClassifier.decline("Decline"));
  test("hang up is not decline",false,CallClassifier.decline("通話終了"));
  test("missed English",false,CallClassifier.incoming(true,true,false,false,false,"Friend","Missed call"));
  test("explicit incoming",true,CallClassifier.incoming(true,false,false,false,false,"友人","音声通話の着信"));
  System.out.println("Passed "+count+" classifier cases");
 }
}
