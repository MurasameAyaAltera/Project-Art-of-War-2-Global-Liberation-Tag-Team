package javax.microedition.media;

public class Manager { public static Player createPlayer(java.io.InputStream i,String t) throws java.io.IOException, MediaException { return (Player)java.lang.reflect.Proxy.newProxyInstance(Player.class.getClassLoader(),new Class[]{Player.class},(p,m,a)->{Class<?> r=m.getReturnType(); if(r==int.class)return 300; if(r==long.class)return 0L; return null;}); } }
