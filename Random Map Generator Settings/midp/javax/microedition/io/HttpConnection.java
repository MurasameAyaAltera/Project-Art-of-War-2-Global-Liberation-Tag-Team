package javax.microedition.io;

public interface HttpConnection extends ContentConnection { void setRequestMethod(String s) throws java.io.IOException; void setRequestProperty(String a,String b) throws java.io.IOException; }
