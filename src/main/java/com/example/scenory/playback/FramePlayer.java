package com.example.scenory.playback;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

import com.example.scenory.drawing.Pictures;
import com.example.scenory.model.Frame;
import com.example.scenory.model.Project;

import javafx.animation.AnimationTimer;

/**
 * Plays the animation at the project's speed.
 *
 * Frames are stored compressed, so a background thread unpacks the next few while
 * the current one is on screen. Playing starts at once however long the animation
 * is, and only a handful of full-size pictures are ever in memory.
 */
public class FramePlayer {

    public interface Listener {
        /** Time to show this frame. */
        void showFrame(int index, BufferedImage picture);

        /** The animation reached its end (it never does while looping). */
        void finished();
    }

    private record Ready(int index, BufferedImage picture) { }

    private static final int READY_FRAMES = 4;

    private final Project project;
    private final List<Frame> frames;
    private final Listener listener;
    private final boolean paper;
    private final BlockingQueue<Ready> queue = new ArrayBlockingQueue<>(READY_FRAMES);
    private final Thread unpacker;
    private final AnimationTimer timer;

    private volatile boolean loop;
    private volatile boolean stopped;
    private long nextTime;
    private int lastShown = -1;

    /**
     * Must be created on the JavaFX thread, which is also where the listener is called.
     *
     * @param start the frame to begin with
     */
    public FramePlayer(Project project, List<Frame> frames, int start, boolean loop, Listener listener) {
        this(project, frames, start, loop, true, listener);
    }

    /**
     * @param paper whether the pictures have paper behind the drawing, or are see-through
     */
    public FramePlayer(Project project, List<Frame> frames, int start, boolean loop, boolean paper,
                       Listener listener) {
        this.project = project;
        this.frames = List.copyOf(frames);
        this.loop = loop;
        this.listener = listener;
        this.paper = paper;
        this.unpacker = new Thread(() -> unpack(start), "frame-unpacker");
        this.unpacker.setDaemon(true);
        this.timer = new AnimationTimer() {
            @Override
            public void handle(long now) {
                tick(now);
            }
        };
    }

    public void start() {
        unpacker.start();
        timer.start();
    }

    public void stop() {
        stopped = true;
        timer.stop();
        unpacker.interrupt();
    }

    /** Changes take effect after the few frames that are already unpacked. */
    public void setLoop(boolean loop) {
        this.loop = loop;
    }

    private void tick(long now) {
        if (nextTime == 0) {
            nextTime = now;
        }
        if (now < nextTime) {
            return;
        }
        if (lastShown == frames.size() - 1 && !loop) {
            stop();
            listener.finished();
            return;
        }
        Ready ready = queue.poll();
        if (ready == null) {
            return; // not unpacked yet: keep the current picture a moment longer
        }
        listener.showFrame(ready.index(), ready.picture());
        lastShown = ready.index();

        // The speed is read every time, so changing it takes effect while playing.
        long duration = 1_000_000_000L / project.getFps();
        nextTime += duration;
        if (nextTime < now) {
            nextTime = now; // fell behind: carry on from here instead of rushing to catch up
        }
    }

    private void unpack(int start) {
        int index = start;
        try {
            while (!stopped) {
                // Waits here whenever enough frames are ready.
                queue.put(new Ready(index, render(frames.get(index))));
                index = (index + 1) % frames.size();
            }
        } catch (InterruptedException e) {
            // stop() was called
        }
    }

    private BufferedImage render(Frame frame) {
        BufferedImage picture = new BufferedImage(
                project.getWidth(), project.getHeight(), BufferedImage.TYPE_INT_ARGB_PRE);
        try {
            return Pictures.render(project, frame, picture, paper);
        } catch (IOException e) {
            return picture; // a damaged frame plays as a blank one
        }
    }
}
