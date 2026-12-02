package com.limelight;

/**
 * Where the NX Redux app joins a stream: it installs one [Host] at start-up, and [Game] tells it when a stream's window
 * is created, connected and destroyed. The host adds what Moonlight's own screen does not have (the bottom screen's
 * trackpad and key buttons) and sends input into the stream through [Game.getInputSink]. Nothing here runs without a host.
 */
public final class StreamBridge {
    private StreamBridge() {}

    /** What the app does around a stream. All calls are on the main thread. */
    public interface Host {
        /** [game]'s content is inflated and its input is set up; the stream is not connected yet. */
        void onCreate(Game game);

        /** The stream is up: the host takes input now. */
        void onConnected(Game game);

        /** The window is going. */
        void onDestroy(Game game);

        /** Whether [game] may turn with the phone instead of staying landscape (a foldable whose lower half is the bottom screen). */
        boolean flexibleOrientation(Game game);

        /** Whether the app may draw its own on-screen pad over [game] (then the PC is told a controller is there from the start). */
        boolean wantsGamepad(Game game);

        /**
         * Moonlight's connection progress ([message], [title] on the first call, null after) shown in the app's own screen
         * instead of a dialog over it; false: the host does not, Moonlight's dialog opens.
         */
        boolean showProgress(Game game, String title, String message);

        /** The progress is over (connected, or failed: an error follows). */
        void hideProgress(Game game);

        /** An error or notice in the app's own screen; [onDismiss] runs on its OK. False: Moonlight's dialog opens. */
        boolean showMessage(Game game, String title, String message, Runnable onDismiss);
    }

    /** Input into a connected stream: what a trackpad and key buttons send. Main thread; a call with no stream does nothing. */
    public interface Sink {
        boolean isConnected();

        void mouseMove(int dx, int dy);

        /** [id] is MouseButtonPacket.BUTTON_*. */
        void mouseButton(int id, boolean down);

        /** In 1/120 notches; vertical positive is up, horizontal positive is right. */
        void scroll(int vertical, int horizontal);

        /** A Windows virtual-key code. */
        void key(int vk, boolean down);

        void text(String text);

        void toggleKeyboard();

        /**
         * The app's on-screen pad as one controller: [buttons] are ControllerPacket.*_FLAG, the sticks -32768..32767 with up
         * positive, the triggers 0..255.
         */
        void gamepad(int buttons, int leftX, int leftY, int rightX, int rightY, int leftTrigger, int rightTrigger);

        /** A controller's key or stick event that reached another window of the app (the menu's, under the stream): as if it came here. */
        boolean keyEvent(android.view.KeyEvent event);

        boolean motionEvent(android.view.MotionEvent event);
    }

    private static volatile Host host;

    public static void install(Host h) {
        host = h;
    }

    static boolean flexibleOrientation(Game game) {
        Host h = host;
        return h != null && h.flexibleOrientation(game);
    }

    public static boolean progress(Game game, String title, String message) {
        Host h = host;
        return h != null && h.showProgress(game, title, message);
    }

    public static void progressEnd(Game game) {
        Host h = host;
        if (h != null) h.hideProgress(game);
    }

    public static boolean message(Game game, String title, String message, Runnable onDismiss) {
        Host h = host;
        return h != null && h.showMessage(game, title, message, onDismiss);
    }

    static boolean wantsGamepad(Game game) {
        Host h = host;
        return h != null && h.wantsGamepad(game);
    }

    static void created(Game game) {
        Host h = host;
        if (h != null) h.onCreate(game);
    }

    static void connected(Game game) {
        Host h = host;
        if (h != null) h.onConnected(game);
    }

    static void destroyed(Game game) {
        Host h = host;
        if (h != null) h.onDestroy(game);
    }
}
