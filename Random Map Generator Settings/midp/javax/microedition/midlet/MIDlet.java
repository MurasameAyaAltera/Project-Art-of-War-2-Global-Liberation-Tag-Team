package javax.microedition.midlet;

public abstract class MIDlet { public MIDlet(){} public String getAppProperty(String k){try(java.io.InputStream s=getClass().getResourceAsStream("/META-INF/MANIFEST.MF")){return new java.util.jar.Manifest(s).getMainAttributes().getValue(k);}catch(Exception e){return null;}} public void notifyDestroyed(){} public boolean platformRequest(String u){return false;}
 protected abstract void startApp(); protected abstract void pauseApp(); protected abstract void destroyApp(boolean b); }
