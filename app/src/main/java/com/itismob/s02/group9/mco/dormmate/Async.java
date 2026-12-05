package com.itismob.s02.group9.mco.dormmate;

import android.os.Handler;
import android.os.Looper;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Tiny helper: run network / disk work off the main thread, then post results back to it. */
public final class Async {

    private static final ExecutorService IO = Executors.newFixedThreadPool(4);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private Async() { }

    /** Runs on a background thread. Use for anything that touches the network. */
    public static void io(Runnable work) {
        IO.execute(work);
    }

    /** Runs on the main (UI) thread. */
    public static void main(Runnable work) {
        if (Looper.myLooper() == Looper.getMainLooper()) work.run();
        else MAIN.post(work);
    }
}
