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
    }

    private static volatile Host host;

    public static void install(Host h) {
        host = h;
    }

    static boolean flexibleOrientation(Game game) {
        Host h = host;
        return h != null && h.flexibleOrientation(game);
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
