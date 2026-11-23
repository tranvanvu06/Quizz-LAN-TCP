package services;

/** No Client wall-clock input. Between synchronization points only System.nanoTime is used. */
public final class ServerClock {
    private volatile long serverMillis,atNanos;
    public synchronized void sync(long millis,long sent,long received){serverMillis=millis+Math.max(0,Math.min(1000,(received-sent)/2_000_000));atNanos=received;}
    public long now(){return serverMillis+Math.max(0,(System.nanoTime()-atNanos)/1_000_000);}
    public long remaining(long deadline){return Math.max(0,(deadline-now()+999)/1000);}
    public static String format(long seconds){seconds=Math.max(0,seconds);return seconds>=3600?String.format("%02d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60):String.format("%02d:%02d",seconds/60,seconds%60);}
}
