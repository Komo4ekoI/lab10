package it.unibo.mvc;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

/**
 * Application entry point for DrawNumber game.
 */
public final class DrawNumberApp implements DrawNumberViewObserver {
    private static final String CONFIG_FILE_NAME = "config.yml";
    private final DrawNumber model;
    private final List<DrawNumberView> views;

    /**
     * Constructor.
     *
     * @param views
     *            the views to attach
     */
    public DrawNumberApp(final DrawNumberView... views) {
        /*
         * Side-effect proof
         */
        this.views = Arrays.asList(Arrays.copyOf(views, views.length));
        for (final DrawNumberView view: views) {
            view.setObserver(this);
            view.start();
        }
        final Configuration.Builder builder = new Configuration.Builder();
        final InputStream stream = ClassLoader.getSystemResourceAsStream(CONFIG_FILE_NAME);
        if (stream == null) {
           showError("Config file not found, default will be loaded!");
           this.model = new DrawNumberImpl(new Configuration.Builder().build());
           return;
        }
        try (
            BufferedReader reader = new BufferedReader(
                new InputStreamReader(
                    stream, 
                    StandardCharsets.UTF_8
                )
            );
        ) {
            String line = reader.readLine();
            while (line != null) {
                final String[] parts = line.split(":");
                if (parts.length != 2) {
                    showError("Invalid config line: " + line);
                } else {
                    final var key = parts[0].trim();
                    final var value = Integer.parseInt(parts[1].trim());
                    switch (key) {
                        case "minimum" -> builder.withMin(value);
                        case "maximum" -> builder.withMax(value);
                        case "attempts" -> builder.withAttempts(value);
                        default -> showError("Unknown config key: " + key);
                    }
                }
                line = reader.readLine();
            }
        } catch (final IOException | NumberFormatException e) {
            showError(e.getMessage());
        }
        final var config = builder.build();
        if (config.isConsistent()) {
            this.model = new DrawNumberImpl(config);
        } else {
            showError("The configuration isn't consistent. Fields:"
                + "\nMinimum: " + config.getMin()
                + "\nMaximum: " + config.getMax()
                + "\nAttempts: " + config.getAttempts()
                + "\nDefault config will be loaded!"
            );
            this.model = new DrawNumberImpl(new Configuration.Builder().build());
        }
    }

    @Override
    public void newAttempt(final int n) {
        try {
            final DrawResult result = model.attempt(n);
            for (final DrawNumberView view: views) {
                view.result(result);
            }
        } catch (final IllegalArgumentException e) {
            for (final DrawNumberView view: views) {
                view.numberIncorrect();
            }
        }
    }

    @Override
    public void resetGame() {
        this.model.reset();
    }

    private void showError(final String message) {
        for (final var view : views) {
            view.displayError(message);
        }
    }

    @Override
    @SuppressFBWarnings(
        value = "DM_EXIT",
        justification = "Acceptable for exercising purposes."
    )
    public void quit() {
        /*
         * A bit harsh. A good application should configure the graphics to exit by
         * natural termination when closing is hit. To do things more cleanly, attention
         * should be paid to alive threads, as the application would continue to persist
         * until the last thread terminates.
         */
        System.exit(0);
    }

    /**
     * Application entry point.
     *
     * @throws FileNotFoundException if the configuration file cannot be fetched
     */
    public static void main() throws FileNotFoundException {
        new DrawNumberApp(
            new DrawNumberViewImpl(),
            new DrawNumberViewImpl(),
            new DrawNumberViewImpl(),
            new PrintStreamView(System.out),
            new PrintStreamView("out.log")
        );
    }

}
