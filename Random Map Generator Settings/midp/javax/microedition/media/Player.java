package javax.microedition.media;

public interface Player extends Controllable { void addPlayerListener(PlayerListener l); void close(); int getState(); void prefetch() throws MediaException; void realize() throws MediaException;
 void setLoopCount(int n); long setMediaTime(long t) throws MediaException; void start() throws MediaException; void stop() throws MediaException; }
